package com.example.aalmari.service;

import com.example.aalmari.dto.CartView;
import com.example.aalmari.dto.CheckoutForm;
import com.example.aalmari.dto.OrderCard;
import com.example.aalmari.dto.OrderLineCard;
import com.example.aalmari.model.Address;
import com.example.aalmari.model.Order;
import com.example.aalmari.model.OrderItem;
import com.example.aalmari.model.PayoutSettlement;
import com.example.aalmari.model.SellerProduct;
import com.example.aalmari.model.User;
import com.example.aalmari.repository.AddressRepository;
import com.example.aalmari.repository.CartItemRepository;
import com.example.aalmari.repository.OrderItemRepository;
import com.example.aalmari.repository.OrderRepository;
import com.example.aalmari.repository.SellerProductRepository;
import com.example.aalmari.repository.UserRepository;
import com.example.aalmari.repository.PayoutSettlementRepository;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import com.example.aalmari.dto.SellerFinance;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.temporal.ChronoUnit;
import java.util.Comparator;
import java.util.HashSet;
import java.util.Set;

@Service
public class OrderService {

    private static final String S3_BUCKET_URL = "https://sellerimages123.s3.ap-southeast-2.amazonaws.com/";
    private static final String PLACEHOLDER_IMG = "/placeholder.jpg";
    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.ENGLISH);
    /** Platform commission taken from every delivered line. */
    public static final double COMMISSION_RATE = 0.10;

    /** Label, pill colour and filter group for one stored status. */
    private record StatusInfo(String label, String pillClass, String group) {}

    /** One product line of an order, as the seller sees it (serialized to JSON). */
    public static class SellerLineRow {
        public String name;
        public String img;
        public int qty;
        public long unit;
        public long line;
    }

    /** One order as the seller sees it: only this seller's lines (serialized to JSON). */
    public static class SellerOrderRow {
        public String ref;
        public String date;
        public String cust;
        public String phone;
        public String address;
        public String note;
        public String payment;
        public String status;                    // pending, confirmed, shipped, delivered, cancelled
        public long total;                       // sum of this seller's lines only
        public List<SellerLineRow> items = new ArrayList<>();
    }

    private final OrderRepository orderRepository;
    private final OrderItemRepository orderItemRepository;
    private final CartService cartService;
    private final CartItemRepository cartItemRepository;
    private final SellerProductRepository productRepository;
    private final UserRepository userRepository;
    private final FlashSaleService flashSaleService;
    private final AddressRepository addressRepository;
    private final PayoutSettlementRepository payoutSettlementRepository;
    private final CustomerNotificationService notificationService;
    private final NotificationService adminNotifications;
    private final JdbcTemplate jdbcTemplate;
    private final ObjectMapper mapper = new ObjectMapper();

    public OrderService(OrderRepository orderRepository,
                        OrderItemRepository orderItemRepository,
                        CartService cartService,
                        CartItemRepository cartItemRepository,
                        SellerProductRepository productRepository,
                        UserRepository userRepository,
                        FlashSaleService flashSaleService,
                        AddressRepository addressRepository,
                        PayoutSettlementRepository payoutSettlementRepository,
                        CustomerNotificationService notificationService,
                        NotificationService adminNotifications,
                        JdbcTemplate jdbcTemplate) {
        this.orderRepository = orderRepository;
        this.orderItemRepository = orderItemRepository;
        this.cartService = cartService;
        this.cartItemRepository = cartItemRepository;
        this.productRepository = productRepository;
        this.userRepository = userRepository;
        this.flashSaleService = flashSaleService;
        this.addressRepository = addressRepository;
        this.payoutSettlementRepository = payoutSettlementRepository;
        this.notificationService = notificationService;
        this.adminNotifications = adminNotifications;
        this.jdbcTemplate = jdbcTemplate;
    }

    /** Name and phone to pre-fill the checkout address form (keys: fullName, phone). */
    @Transactional(readOnly = true)
    public Map<String, String> checkoutPrefill(Long userId) {
        Map<String, String> m = new HashMap<>();
        userRepository.findById(userId).ifPresent(u -> {
            m.put("fullName", (nz(u.getFirstName()) + " " + nz(u.getLastName())).trim());
            String digits = nz(u.getPhone()).replaceAll("\\D", "");
            m.put("phone", digits.length() > 10 ? digits.substring(digits.length() - 10) : digits);
        });
        return m;
    }

    /**
     * Cash on delivery: claims flash units, takes stock, creates the order and empties the cart,
     * all in one transaction. Any exception rolls back everything.
     */
    @Transactional
    public Order placeCodOrder(Long userId, CheckoutForm f) {
        CartView cart = cartService.view(userId);
        if (cart.getItems().isEmpty()) {
            throw new IllegalStateException("Your cart is empty.");
        }
        Order order = placeCodCartView(userId, f, cart);
        cartItemRepository.deleteAll(cartItemRepository.findByUser_IdOrderByIdDesc(userId));
        return order;
    }

    @Transactional
    public Order placeCodBuyNow(Long userId, Long productId, int quantity, CheckoutForm f) {
        CartView cart = cartService.buyNowView(userId, productId, quantity);
        if (cart.getItems().isEmpty()) {
            throw new IllegalStateException("The selected product is unavailable.");
        }
        return placeCodCartView(userId, f, cart);
    }

    private Order placeCodCartView(Long userId, CheckoutForm f, CartView cart) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new IllegalStateException("Please log in again."));

        if (f.getAddressId() == null) {
            throw new IllegalStateException("Please choose a delivery address.");
        }
        Address addr = addressRepository.findByIdAndUser_Id(f.getAddressId(), userId)
                .orElseThrow(() -> new IllegalStateException("Please choose a delivery address."));

        Order order = new Order();
        order.setUser(user);
        order.setStatus("PLACED");
        order.setPaymentMethod(f.getPaymentMethod());
        order.setPaymentStatus("COD".equals(f.getPaymentMethod()) ? "UNPAID" : "PENDING_VERIFICATION");
        if ("ESEWA".equals(f.getPaymentMethod())) {
            order.setPaymentReference(f.getEsewaTransactionId());
        }
        order.setSubtotal(cart.getSubtotal());
        order.setDiscountAmount(cart.getDiscountAmount());
        order.setDeliveryFee(cart.getDeliveryFee());
        order.setTotal(cart.getTotal());

        order.setReceiverName(addr.getReceiverName());
        order.setReceiverPhone(addr.getPhone());
        order.setProvince(addr.getProvince());
        order.setCity(addr.getCity());
        order.setAddress(addr.getStreet());
        order.setLandmark(blankToNull(addr.getLandmark()));
        order.setNote(blankToNull(f.getOrderNote()));

        for (CartView.Line line : cart.getItems()) {
            SellerProduct p = productRepository.findPublicActiveById(line.getProductId())
                    .orElseThrow(() -> new IllegalStateException(
                            line.getName() + " is no longer available."));

            rejectOwnProduct(userId, p);


            int stock = p.getStock() == null ? 0 : p.getStock();
            if (stock < line.getQuantity()) {
                throw new IllegalStateException(stock == 0
                        ? line.getName() + " is out of stock."
                        : "Only " + stock + " of " + line.getName() + " left in stock.");
            }

            long unitPrice = line.getUnitPrice();
            Optional<Integer> flashPrice =
                    flashSaleService.claim(userId, line.getProductId(), line.getQuantity());
            if (flashPrice.isPresent() && flashPrice.get() != unitPrice) {
                throw new IllegalStateException(
                        "The price of " + line.getName() + " has changed. Please try again.");
            }

            p.setStock(stock - line.getQuantity());
            p.setSold((p.getSold() == null ? 0 : p.getSold()) + line.getQuantity());
            productRepository.save(p);

            OrderItem item = new OrderItem();
            item.setProductId(line.getProductId());
            item.setSeller(p.getSeller());
            item.setStatus("PENDING");
            item.setName(line.getName());
            item.setImageUrl(line.getImageUrl());
            item.setUnitPrice(unitPrice);
            item.setOriginalPrice(line.getOriginalPrice());
            item.setQuantity(line.getQuantity());
            item.setLineTotal(unitPrice * line.getQuantity());
            order.addItem(item);
        }

        orderRepository.save(order);
        order.setOrderNumber(String.format("AAL-%06d", order.getId()));
        orderRepository.save(order);
        notificationService.createForOrder(order, "Order placed",
                "Your order " + order.getOrderNumber() + " has been placed. We’ll keep you updated as it moves through fulfillment.");
        if ("COD".equals(order.getPaymentMethod())) {
            notificationService.createSellerOrderNotifications(order);
        }
        return order;
    }

    /** Returns the order only if it belongs to this user, with its items loaded. */
    @Transactional(readOnly = true)
    public Order findByIdAndUser(Long orderId, Long userId) {
        Order o = orderRepository.findByIdAndUser_Id(orderId, userId).orElse(null);
        if (o != null) {
            o.getItems().size(); // load the lazy list while the session is open
        }
        return o;
    }

    /** The user's orders, newest first, ready for the My Profile page. */
    @Transactional(readOnly = true)
    public List<OrderCard> listForUser(Long userId) {
        List<OrderCard> out = new ArrayList<>();
        for (Order o : orderRepository.findByUser_IdOrderByIdDesc(userId)) {
            out.add(toCard(o));
        }
        return out;
    }

    /** The user's orders, paged, newest first, ready for the My Profile page. */
    @Transactional(readOnly = true)
    public Page<OrderCard> listForUser(Long userId, Pageable pageable) {
        return orderRepository.findByUser_Id(userId, pageable)
                .map(o -> toCard(o));
    }

    @Transactional(readOnly = true)
    public Page<OrderCard> listForUser(Long userId, String status, Pageable pageable) {
        String normalized = status == null ? "all" : status.trim().toLowerCase(java.util.Locale.ROOT);
        if (!java.util.Set.of("all", "processing", "shipped", "delivered", "cancelled").contains(normalized)) {
            normalized = "all";
        }
        return orderRepository.findByUserAndStatus(userId, normalized, pageable).map(o -> toCard(o));
    }

    /* ====================================================================== */
    /*  Seller dashboard: orders that contain this seller's products          */
    /* ====================================================================== */

    /**
     * JSON read by SellerDashboard.js (#orderData). Newest order first. Each order lists
     * only the lines that belong to this seller, and its total covers only those lines.
     * The status is the status of this seller's lines.
     */
    @Transactional(readOnly = true)
    public String sellerOrdersJson(Long sellerId) {
        Map<Long, SellerOrderRow> byOrder = new LinkedHashMap<>();

        for (OrderItem i : orderItemRepository.findForSeller(sellerId)) {
            Order o = i.getOrder();
            SellerOrderRow row = byOrder.get(o.getId());

            if (row == null) {
                row = new SellerOrderRow();
                row.ref = o.getOrderNumber() != null ? o.getOrderNumber() : "AAL-" + o.getId();
                row.date = o.getCreatedAt().format(DATE_FMT);
                row.cust = nz(o.getReceiverName());
                row.phone = nz(o.getReceiverPhone());

                String addr = nz(o.getAddress()) + ", " + nz(o.getCity()) + ", " + nz(o.getProvince());
                if (!nz(o.getLandmark()).isEmpty()) {
                    addr += " (near " + o.getLandmark() + ")";
                }
                row.address = addr;
                row.note = nz(o.getNote());
                row.payment = paymentLabel(o.getPaymentMethod());
                row.status = i.getStatus().toLowerCase();   // pending, confirmed, shipped, delivered, cancelled
                byOrder.put(o.getId(), row);
            }

            SellerLineRow l = new SellerLineRow();
            l.name = i.getName();
            l.img = imageSrc(i.getImageUrl());
            l.qty = i.getQuantity();
            l.unit = i.getUnitPrice();
            l.line = i.getLineTotal();
            row.items.add(l);
            row.total += i.getLineTotal();
        }

        try {
            return mapper.writeValueAsString(byOrder.values());
        } catch (JsonProcessingException e) {
            return "[]";
        }
    }

    /**
     * The seller moves all of their lines in one order.
     * action: confirm, ship, deliver, cancel.
     */
    @Transactional
    public void updateSellerOrderStatus(Long sellerId, String ref, String action) {
        List<OrderItem> items = orderItemRepository.findForSellerByRef(ref, sellerId);
        if (items.isEmpty()) {
            throw new SecurityException("Order not found.");
        }
        String current = items.get(0).getStatus();

        String target = switch (action == null ? "" : action) {
            case "confirm" -> "CONFIRMED";
            case "ship"    -> "SHIPPED";
            case "deliver" -> "DELIVERED";
            case "cancel"  -> "CANCELLED";
            default -> throw new IllegalArgumentException("Unknown action.");
        };

        boolean allowed = switch (target) {
            case "CONFIRMED" -> current.equals("PENDING");
            case "SHIPPED"   -> current.equals("CONFIRMED");
            case "DELIVERED" -> current.equals("SHIPPED");
            case "CANCELLED" -> current.equals("PENDING") || current.equals("CONFIRMED");
            default -> false;
        };
        if (!allowed) {
            throw new IllegalArgumentException("This order is " + current.toLowerCase()
                    + " and cannot be changed that way.");
        }

        for (OrderItem i : items) {
            i.setStatus(target);
            if (target.equals("DELIVERED")) {
                i.setDeliveredAt(LocalDateTime.now());
            }
            if (target.equals("CANCELLED")) {
                // put the stock back (flash-sale units stay claimed)
                productRepository.findById(i.getProductId()).ifPresent(p -> {
                    p.setStock((p.getStock() == null ? 0 : p.getStock()) + i.getQuantity());
                    p.setSold(Math.max(0, (p.getSold() == null ? 0 : p.getSold()) - i.getQuantity()));
                    productRepository.save(p);
                });
            }
        }

        Order order = items.get(0).getOrder();
        String previousPaymentStatus = order.getPaymentStatus();
        rollUpOrderStatus(order);
        String orderNumber = order.getOrderNumber() != null
                ? order.getOrderNumber() : "AAL-" + order.getId();
        String statusLabel = target.charAt(0) + target.substring(1).toLowerCase(Locale.ENGLISH);
        notificationService.createForOrder(order, "Order " + statusLabel,
                "The seller updated items in order " + orderNumber + " to " + statusLabel.toLowerCase(Locale.ENGLISH) + ".");
        if (!previousPaymentStatus.equals(order.getPaymentStatus())
                && "PAID".equals(order.getPaymentStatus())
                && "COD".equals(order.getPaymentMethod())) {
            notificationService.createForOrder(order, "Cash payment received",
                    "Cash on delivery payment for order " + orderNumber + " was collected when it was delivered.");
        }
        if (target.equals("DELIVERED")) {
            long deliveredGross = items.stream().mapToLong(OrderItem::getLineTotal).sum();
            adminNotifications.emit(
                    1L, "ADMIN", sellerId, "PAYOUT", "PAYOUT_EARNINGS_PENDING", "ORDER", order.getId(),
                    "PAYOUT:delivery:" + sellerId, "PAYOUT:delivery:" + sellerId + ":" + order.getId(),
                    "Delivered order added to pending payout",
                    "Seller #" + sellerId + " delivered order " + orderNumber + ". NPR "
                            + String.format(Locale.ENGLISH, "%,d", deliveredGross)
                            + " gross earnings were added to the current monthly payout batch. "
                            + "The batch remains pending until its scheduled payout date.",
                    null, null, 0);
        }
    }

    /** Revenue, orders, product earnings and payouts for the last 6 months (delivered lines only). */
    @Transactional(readOnly = true)
    public SellerFinance sellerFinance(Long sellerId) {
        LocalDate today = LocalDate.now();
        double commissionRate = currentCommissionRate();
        SellerFinance f = SellerFinance.blank(today, commissionRate);

        YearMonth cur = YearMonth.from(today);
        YearMonth first = cur.minusMonths(SellerFinance.MONTHS - 1);

        List<Set<Long>> orderIds = new ArrayList<>();
        for (int k = 0; k < SellerFinance.MONTHS; k++) orderIds.add(new HashSet<>());
        Map<Long, SellerFinance.Earn> byProduct = new LinkedHashMap<>();

        for (OrderItem i : orderItemRepository.findDeliveredForSeller(sellerId)) {
            LocalDateTime when = i.getDeliveredAt() != null ? i.getDeliveredAt() : i.getOrder().getCreatedAt();
            YearMonth ym = YearMonth.from(when);
            if (ym.isBefore(first) || ym.isAfter(cur)) continue;

            int idx = (int) ChronoUnit.MONTHS.between(first, ym);
            f.gross[idx] += i.getLineTotal();
            orderIds.get(idx).add(i.getOrder().getId());

            SellerFinance.Earn e = byProduct.computeIfAbsent(i.getProductId(), pid -> {
                SellerFinance.Earn x = new SellerFinance.Earn();
                x.name = i.getName();
                return x;
            });
            e.amount += i.getLineTotal();
        }

        for (int k = 0; k < SellerFinance.MONTHS; k++) f.orders[k] = orderIds.get(k).size();

        String currentPeriodCode = String.format("%d-%02d", cur.getYear(), cur.getMonthValue());
        List<PayoutSettlement> currentSettlements =
                payoutSettlementRepository.findAllBySellerIdAndPeriodOrderByIdAsc(sellerId, currentPeriodCode);
        long currentPaidGross = paidGross(currentSettlements);
        f.currentPeriodPendingGross = Math.max(0, f.gross[SellerFinance.MONTHS - 1] - currentPaidGross);
        f.currentPeriodPendingCommission = Math.round(f.currentPeriodPendingGross * commissionRate);
        f.currentPeriodPendingNet = f.currentPeriodPendingGross - f.currentPeriodPendingCommission;
        f.currentPeriodStatus = f.currentPeriodPendingGross > 0
                ? "PENDING" : currentPaidGross > 0 ? "PAID" : "PENDING";
        f.currentPeriodReference = f.currentPeriodStatus.equals("PAID")
                ? latestPaidReference(currentSettlements) : "";

        // product-wise earnings, net of commission, best first
        for (SellerFinance.Earn e : byProduct.values()) {
            e.amount = e.amount - Math.round(e.amount * commissionRate);
            f.earnings.add(e);
        }
        f.earnings.sort(Comparator.comparingLong((SellerFinance.Earn e) -> e.amount).reversed());
        if (f.earnings.size() > 6) f.earnings = new ArrayList<>(f.earnings.subList(0, 6));

        // Show each actual settlement and any remaining balance as a pending monthly batch.
        for (int k = SellerFinance.MONTHS - 2; k >= 0; k--) {
            if (f.gross[k] <= 0) continue;
            YearMonth ym = cur.minusMonths(SellerFinance.MONTHS - 1 - k);
            LocalDate payDay = SellerFinance.payoutDate(ym);
            String periodCode = String.format("%d-%02d", ym.getYear(), ym.getMonthValue());
            List<PayoutSettlement> settlements =
                    payoutSettlementRepository.findAllBySellerIdAndPeriodOrderByIdAsc(sellerId, periodCode);
            long periodPaidGross = paidGross(settlements);

            long pendingGross = Math.max(0, f.gross[k] - periodPaidGross);
            if (pendingGross > 0) {
                SellerFinance.Payout pending = new SellerFinance.Payout();
                pending.period = SellerFinance.periodLabel(ym);
                pending.ref = "Pending batch";
                pending.date = payDay.format(java.time.format.DateTimeFormatter.ofPattern("MMM d", Locale.ENGLISH));
                pending.net = pendingGross - Math.round(pendingGross * commissionRate);
                pending.paid = false;
                f.payouts.add(pending);
            }

            for (int index = settlements.size() - 1; index >= 0; index--) {
                PayoutSettlement settlement = settlements.get(index);
                if (!"PAID".equalsIgnoreCase(settlement.getStatus())) continue;

                SellerFinance.Payout paid = new SellerFinance.Payout();
                paid.period = SellerFinance.periodLabel(ym);
                paid.ref = settlement.getReference() == null || settlement.getReference().isBlank()
                        ? "Paid" : settlement.getReference();
                paid.date = settlement.getSettledAt() == null
                        ? payDay.format(java.time.format.DateTimeFormatter.ofPattern("MMM d", Locale.ENGLISH))
                        : settlement.getSettledAt().format(java.time.format.DateTimeFormatter.ofPattern("MMM d", Locale.ENGLISH));
                paid.net = settlement.getNetAmount() == null ? 0 : settlement.getNetAmount();
                paid.paid = true;
                f.payouts.add(paid);
            }
        }
        if (f.payouts.size() > 5) {
            f.payouts = new ArrayList<>(f.payouts.subList(0, 5));
        }
        return f;
    }

    private double currentCommissionRate() {
        List<Double> configuredRates = jdbcTemplate.queryForList(
                "SELECT commission_percent FROM commission_settings WHERE setting_key = ?",
                Double.class, "platform");
        return configuredRates.isEmpty() ? COMMISSION_RATE : configuredRates.get(0) / 100.0;
    }

    private static long paidGross(List<PayoutSettlement> settlements) {
        return settlements.stream()
                .filter(settlement -> "PAID".equalsIgnoreCase(settlement.getStatus()))
                .map(PayoutSettlement::getGrossAmount)
                .filter(java.util.Objects::nonNull)
                .mapToLong(Long::longValue)
                .sum();
    }

    private static String latestPaidReference(List<PayoutSettlement> settlements) {
        for (int index = settlements.size() - 1; index >= 0; index--) {
            PayoutSettlement settlement = settlements.get(index);
            if ("PAID".equalsIgnoreCase(settlement.getStatus())
                    && settlement.getReference() != null && !settlement.getReference().isBlank()) {
                return settlement.getReference();
            }
        }
        return "";
    }

    /** Customer-facing order status, worked out from all items (every seller). */
    private void rollUpOrderStatus(Order o) {
        int active = 0, delivered = 0;
        boolean anyShipped = false;

        for (OrderItem i : o.getItems()) {
            String s = i.getStatus();
            if (s.equals("CANCELLED")) continue;
            active++;
            if (s.equals("DELIVERED")) delivered++;
            if (s.equals("SHIPPED") || s.equals("DELIVERED")) anyShipped = true;
        }

        if (active == 0) {
            o.setStatus("CANCELLED");
        } else if (delivered == active) {
            o.setStatus("DELIVERED");
            if ("COD".equals(o.getPaymentMethod())) {
                o.setPaymentStatus("PAID");   // cash was collected on delivery
            }
        } else if (anyShipped) {
            o.setStatus("SHIPPED");
        } else {
            o.setStatus("PLACED");
        }
    }

    /* ====================================================================== */
    /*  Helpers for the customer's My Orders page                             */
    /* ====================================================================== */

    private OrderCard toCard(Order o) {
        StatusInfo st = statusInfo(o.getStatus());

        List<OrderLineCard> lines = new ArrayList<>();
        for (OrderItem i : o.getItems()) {
            lines.add(new OrderLineCard(
                    i.getName(),
                    imageSrc(i.getImageUrl()),
                    i.getQuantity(),
                    rs(i.getUnitPrice()),
                    rs(i.getLineTotal())));
        }

        String shipping = nz(o.getReceiverName()) + ", " + nz(o.getAddress()) + ", " + nz(o.getCity());
        if (!nz(o.getProvince()).isEmpty()) {
            shipping += ", " + o.getProvince();
        }

        String number = o.getOrderNumber() != null ? o.getOrderNumber() : "AAL-" + o.getId();

        return new OrderCard(
                number,
                st.label(),
                st.pillClass(),
                st.group(),
                o.getCreatedAt().format(DATE_FMT),
                rs(o.getTotal()),
                paymentLabel(o.getPaymentMethod()),
                shipping,
                lines.size(),
                lines);
    }

    /** PLACED shows as Processing; PENDING_PAYMENT as Awaiting payment, under the Processing tab. */
    private static StatusInfo statusInfo(String status) {
        if (status == null) return new StatusInfo("Processing", "pill-amber", "processing");
        return switch (status) {
            case "PENDING_PAYMENT" -> new StatusInfo("Awaiting payment", "pill-amber", "processing");
            case "SHIPPED"         -> new StatusInfo("Shipped", "pill-sky", "shipped");
            case "DELIVERED"       -> new StatusInfo("Delivered", "pill-green", "delivered");
            case "CANCELLED"       -> new StatusInfo("Cancelled", "pill-rose", "cancelled");
            default                -> new StatusInfo("Processing", "pill-amber", "processing");
        };
    }

    private static String paymentLabel(String method) {
        if (method == null) return "";
        return switch (method) {
            case "COD"    -> "Cash on delivery";
            case "ESEWA"  -> "eSewa";
            case "KHALTI" -> "Khalti";
            case "CARD"   -> "Card";
            default       -> method;
        };
    }

    /** Whole rupees, e.g. "Rs. 1,250". */
    private static String rs(long amount) {
        return String.format(Locale.US, "Rs. %,d", amount);
    }

    /** Cart stores either a full URL or a bare S3 key. */
    private static String imageSrc(String path) {
        if (path == null || path.isEmpty()) return PLACEHOLDER_IMG;
        return path.startsWith("http") ? path : S3_BUCKET_URL + path;
    }

    private static String nz(String s) { return s == null ? "" : s; }

    private static String blankToNull(String s) {
        return (s == null || s.trim().isEmpty()) ? null : s.trim();
    }

    private void rejectOwnProduct(Long userId, SellerProduct product) {
        if (product.getSeller() != null
                && product.getSeller().getId() != null
                && product.getSeller().getId().equals(userId)) {
            throw new IllegalStateException("You cannot purchase a product that you sell.");
        }
    }
}