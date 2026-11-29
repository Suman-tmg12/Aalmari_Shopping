package com.example.aalmari.controller;

import com.example.aalmari.model.SellerDocumentation;
import com.example.aalmari.model.ProductApprovalStatus;
import com.example.aalmari.model.SellerProduct;
import com.example.aalmari.model.User;
import com.example.aalmari.repository.UserRepository;
import com.example.aalmari.repository.SellerDocumentationRepository;
import com.example.aalmari.repository.SellerProductRepository;
import com.example.aalmari.repository.ProductReviewRepository;
import com.example.aalmari.repository.StoreFollowRepository;
import com.example.aalmari.repository.StoreMessageRepository;
import com.example.aalmari.service.FlashSaleService;
import com.example.aalmari.service.impl.S3Service;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpSession;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import com.example.aalmari.service.OrderService;
import com.example.aalmari.service.NotificationService;
import com.example.aalmari.service.CryptoService;
import com.example.aalmari.util.MaskUtil;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Controller
public class SellerController {

    private final S3Service s3Service;
    private final SellerDocumentationRepository sellerDocumentationRepository;
    private final SellerProductRepository sellerProductRepository;
    private final UserRepository userRepository;
    private final FlashSaleService flashSaleService;
    private final OrderService orderService;
    private final ProductReviewRepository productReviewRepository;
    private final StoreFollowRepository storeFollowRepository;
    private final StoreMessageRepository storeMessageRepository;
    private final CryptoService cryptoService;
    private final NotificationService notificationService;

    public SellerController(S3Service s3Service,
                            SellerDocumentationRepository sellerDocumentationRepository,
                            SellerProductRepository sellerProductRepository,
                            UserRepository userRepository,
                            FlashSaleService flashSaleService,
                            OrderService orderService,
                            ProductReviewRepository productReviewRepository,
                            StoreFollowRepository storeFollowRepository,
                            StoreMessageRepository storeMessageRepository,
                            CryptoService cryptoService,
                            NotificationService notificationService) {
        this.s3Service = s3Service;
        this.sellerDocumentationRepository = sellerDocumentationRepository;
        this.sellerProductRepository = sellerProductRepository;
        this.userRepository = userRepository;
        this.flashSaleService = flashSaleService;
        this.orderService = orderService;
        this.productReviewRepository = productReviewRepository;
        this.storeFollowRepository = storeFollowRepository;
        this.storeMessageRepository = storeMessageRepository;
        this.cryptoService = cryptoService;
        this.notificationService = notificationService;
    }

    // S3 Bucket URL - Replace with your actual bucket URL
    private static final String S3_BUCKET_URL = "https://sellerimages123.s3.ap-southeast-2.amazonaws.com/";
    private static final Logger logger = LoggerFactory.getLogger(SellerController.class);

    @GetMapping("/seller")
    public String sellerController(HttpSession session,
                                  @RequestParam(value = "reapply", defaultValue = "false") boolean reapply) {
        Object userIdAttr = session.getAttribute("userId");
        if (userIdAttr == null) {
            return "redirect:/login";
        }
        Long userId = Long.valueOf(userIdAttr.toString());

        Optional<SellerDocumentation> existing = sellerDocumentationRepository.findByUserId(userId);
        if (existing.isPresent()) {
            String status = existing.get().getStatus();

            // Rejected sellers must see the rejection first. Only the Re-apply action
            // explicitly allows them to open the application form again.
            if (!"rejected".equalsIgnoreCase(status) || !reapply) {
                return "redirect:/SellerDashboard";
            }
        }
        return "SellerPage/seller";
    }

    @PostMapping("/SellerDashboard")
    public String handleSellerSubmit(
            HttpSession session,
            @RequestParam(value = "storeBanner", required = false) MultipartFile storeBanner,
            @RequestParam("storeLogo") MultipartFile storeLogo,
            @RequestParam("storeName") String storeName,
            @RequestParam(value = "storeTagline", required = false) String storeTagline,
            @RequestParam("primaryCategory") String primaryCategory,
            @RequestParam("businessEmail") String businessEmail,
            @RequestParam("phoneNumber") String phoneNumber,
            @RequestParam("businessRegNo") String businessRegistrationNumber,
            @RequestParam(value = "taxId", required = false) String taxId,
            @RequestParam("docGovId") MultipartFile docGovId,
            @RequestParam("docBizCert") MultipartFile docBizCert,
            @RequestParam("docAddressProof") MultipartFile docAddressProof,
            @RequestParam("accountHolder") String accountHolder,
            @RequestParam("bankName") String bankName,
            @RequestParam("accountIban") String accountIban,
            @RequestParam(value = "agreeTerms", required = false) String agreeTerms
    ) {
        Object userIdAttr = session.getAttribute("userId");
        if (userIdAttr == null) {
            return "redirect:/login";
        }
        Long userId = Long.valueOf(userIdAttr.toString());

        if (storeLogo.isEmpty() || docGovId.isEmpty() || docBizCert.isEmpty() || docAddressProof.isEmpty()) {
            return "redirect:/seller?error=missing_required_files";
        }
        if (!"yes".equals(agreeTerms)) {
            return "redirect:/seller?error=terms_not_accepted";
        }

        SellerDocumentation doc = sellerDocumentationRepository.findByUserId(userId)
                .orElse(new SellerDocumentation());
        doc.setUserId(userId);

        if (storeBanner != null && !storeBanner.isEmpty()) {
            doc.setStoreBannerPath(s3Service.upload(storeBanner, userId, "banner"));
        }

        String logoPath = s3Service.upload(storeLogo, userId, "logo");
        doc.setStoreLogoPath(logoPath);

        doc.setStoreName(storeName.trim());
        doc.setStoreTagline(storeTagline);
        doc.setPrimaryCategory(primaryCategory);

        doc.setBusinessEmail(businessEmail.trim());
        doc.setPhoneNumber(phoneNumber.trim());
        doc.setBusinessRegistrationNumber(businessRegistrationNumber.trim());
        doc.setTaxId(taxId);

        doc.setDocGovIdPath(s3Service.upload(docGovId, userId, "docs/gov-id"));
        doc.setDocBizCertPath(s3Service.upload(docBizCert, userId, "docs/biz-cert"));
        doc.setDocAddressProofPath(s3Service.upload(docAddressProof, userId, "docs/address-proof"));

        doc.setAccountHolder(accountHolder.trim().toUpperCase(java.util.Locale.ROOT));
        doc.setBankName(bankName.trim());
        String normalizedAccount = normalizeAccountOrIban(accountIban);
        if (normalizedAccount == null) {
            return "redirect:/seller?error=invalid_account_number";
        }
        doc.setAccountIban(cryptoService.encrypt(normalizedAccount));
        doc.setAccountIbanMasked(MaskUtil.maskAccountNumber(normalizedAccount));
        doc.setAgreeTerms(true);
        doc.setStatus("pending");
        doc.setRejectionReason(null);

        SellerDocumentation saved = sellerDocumentationRepository.save(doc);

        notificationService.emit(
                1L, "ADMIN", userId, "KYC", "SELLER_KYC_SUBMITTED", "SELLER_KYC", saved.getId(),
                "KYC:submitted:" + saved.getId(), "KYC:submitted:" + saved.getId(),
                "New seller KYC submitted",
                "Seller " + storeName.trim() + " submitted a KYC application for review.",
                "http://localhost:8000/", null, 60);

        return "redirect:/SellerDashboard";
    }

    @GetMapping("/SellerDashboard")
    public String showSellerDashboard(HttpSession session, Model model,
                                      @RequestParam(value = "page", defaultValue = "1") int page,
                                      @RequestParam(value = "size", defaultValue = "10") int size,
                                      @RequestParam(value = "q", defaultValue = "") String q,
                                      @RequestParam(value = "filter", defaultValue = "all") String filter,
                                      @RequestParam(value = "sort", required = false) String sort) {
        Object userIdAttr = session.getAttribute("userId");
        if (userIdAttr == null) {
            return "redirect:/login";
        }
        Long userId = Long.valueOf(userIdAttr.toString());

        SellerDocumentation doc = sellerDocumentationRepository.findByUserId(userId).orElse(null);
        if (doc == null) {
            return "redirect:/seller";
        }

        // --- Construct full S3 URLs from relative paths ---
        String storeLogoUrl = "";
        String storeBannerUrl = "";

        if (doc.getStoreLogoPath() != null && !doc.getStoreLogoPath().isEmpty()) {
            if (doc.getStoreLogoPath().startsWith("http")) {
                storeLogoUrl = doc.getStoreLogoPath();
            } else {
                storeLogoUrl = S3_BUCKET_URL + doc.getStoreLogoPath();
            }
        }

        if (doc.getStoreBannerPath() != null && !doc.getStoreBannerPath().isEmpty()) {
            if (doc.getStoreBannerPath().startsWith("http")) {
                storeBannerUrl = doc.getStoreBannerPath();
            } else {
                storeBannerUrl = S3_BUCKET_URL + doc.getStoreBannerPath();
            }
        }

        model.addAttribute("storeLogo", storeLogoUrl);
        model.addAttribute("storeBanner", storeBannerUrl);
        model.addAttribute("sellerId", userId);
        model.addAttribute("storeName", doc.getStoreName());
        model.addAttribute("storeTagline", doc.getStoreTagline());
        model.addAttribute("status", doc.getStatus());
        model.addAttribute("rejectionReason", doc.getRejectionReason());
        model.addAttribute("accountHolder", doc.getAccountHolder());
        model.addAttribute("bankName", doc.getBankName());
        model.addAttribute("accountIbanMasked", doc.getAccountIbanMasked());

        // --- Seller products: one server-side page, with search, filters and sorting ---
        int requestedPage = Math.max(1, page);
        int pageSize = Math.max(5, Math.min(50, size));
        String search = q == null ? "" : q.trim().toLowerCase(java.util.Locale.ROOT);
        if (search.length() > 100) search = search.substring(0, 100);
        String statusFilter = switch (filter == null ? "all" : filter.toLowerCase(java.util.Locale.ROOT)) {
            case "active", "inactive", "low", "out" -> filter.toLowerCase(java.util.Locale.ROOT);
            default -> "all";
        };

        Sort sortSpec;
        if ("name".equalsIgnoreCase(sort)) {
            sortSpec = Sort.by(Sort.Order.asc("name"), Sort.Order.desc("id"));
        } else if ("price-asc".equalsIgnoreCase(sort)) {
            sortSpec = Sort.by(Sort.Order.asc("price"), Sort.Order.desc("id"));
        } else if ("price-desc".equalsIgnoreCase(sort)) {
            sortSpec = Sort.by(Sort.Order.desc("price"), Sort.Order.desc("id"));
        } else if ("stock".equalsIgnoreCase(sort)) {
            sortSpec = Sort.by(Sort.Order.asc("stock"), Sort.Order.desc("id"));
        } else if ("sold".equalsIgnoreCase(sort)) {
            sortSpec = Sort.by(Sort.Order.desc("sold"), Sort.Order.desc("id"));
        } else {
            sortSpec = Sort.by(Sort.Order.desc("id"));
        }

        Page<SellerProduct> productsPage = sellerProductRepository.pageBySellerFiltered(
                userId, search, statusFilter,
                PageRequest.of(requestedPage - 1, pageSize, sortSpec));
        int totalPages = productsPage.getTotalPages();
        int currentPage = totalPages == 0 ? 1 : Math.min(requestedPage, totalPages);
        if (currentPage != requestedPage && totalPages > 0) {
            productsPage = sellerProductRepository.pageBySellerFiltered(
                    userId, search, statusFilter,
                    PageRequest.of(currentPage - 1, pageSize, sortSpec));
        }

        List<SellerProduct> myProducts = new ArrayList<>(productsPage.getContent());
        for (SellerProduct p : myProducts) {
            if (p.getInfoImageUrl() != null && !p.getInfoImageUrl().isEmpty()
                    && !p.getInfoImageUrl().startsWith("http")) {
                p.setInfoImageUrl(S3_BUCKET_URL + p.getInfoImageUrl());
            }
            if (p.getImageUrlsJson() != null && !p.getImageUrlsJson().isEmpty()) {
                try {
                    ObjectMapper mapper = new ObjectMapper();
                    List<String> urls = mapper.readValue(p.getImageUrlsJson(), List.class);
                    List<String> fullUrls = new ArrayList<>();
                    for (String url : urls) {
                        fullUrls.add(url != null && url.startsWith("http") ? url : S3_BUCKET_URL + url);
                    }
                    p.setImageUrlsJson(mapper.writeValueAsString(fullUrls));
                } catch (Exception e) {
                    logger.warn("Could not convert product image URLs", e);
                }
            }
        }

        model.addAttribute("products", myProducts);
        model.addAttribute("currentPage", currentPage);
        model.addAttribute("totalPages", productsPage.getTotalPages());
        model.addAttribute("totalItems", productsPage.getTotalElements());
        model.addAttribute("pageSize", pageSize);
        model.addAttribute("productQuery", q == null ? "" : q);
        model.addAttribute("productFilter", statusFilter);
        model.addAttribute("productSort", sort == null ? "newest" : sort);

        // --- Flash sales for the Flash Sale tab (JSON read by SellerDashboard.js) ---
        model.addAttribute("flashSalesJson", flashSaleService.sellerJson(userId));
        model.addAttribute("sellerOrdersJson", orderService.sellerOrdersJson(userId));
        model.addAttribute("finance", orderService.sellerFinance(userId));
        model.addAttribute("storeReviews", productReviewRepository.findForSellerNewest(userId));
        model.addAttribute("storeRating", productReviewRepository.averageForSeller(userId));
        model.addAttribute("storeReviewCount", productReviewRepository.countForSeller(userId));
        model.addAttribute("followerCount", storeFollowRepository.countBySeller_Id(userId));
        model.addAttribute("unreadMessagesCount", storeMessageRepository.countBySeller_IdAndUnreadForSellerTrue(userId));

        return "SellerPage/SellerDashboard";
    }

    @PostMapping("/api/products/create")
    public ResponseEntity<?> createProduct(
            @RequestParam("name") String name,
            @RequestParam("category") String category,
            @RequestParam("subCategory") String subCategory,
            @RequestParam("price") String priceStr,
            @RequestParam("stock") String stockStr,
            @RequestParam("discount") String discountStr,
            @RequestParam("description") String description,
            @RequestParam("attributes") String attributesJson,
            @RequestParam(value = "infoImage", required = false) MultipartFile infoImage,
            @RequestParam(value = "productImages", required = false) List<MultipartFile> productImages,
            HttpSession session
    ) {
        try {
            Object userIdAttr = session.getAttribute("userId");
            if (userIdAttr == null) {
                return ResponseEntity.status(401).body("Unauthorized");
            }
            Long userId = Long.valueOf(userIdAttr.toString());

            User seller = userRepository.findById(userId)
                    .orElseThrow(() -> new RuntimeException("User not found with ID: " + userId));

            if (infoImage == null || infoImage.isEmpty()) {
                return ResponseEntity.badRequest().body("Info image is required");
            }

            // Upload info image to S3
            String infoImageUrl = s3Service.uploadProductImage(infoImage, "info-" + name, userId);

            // Upload product images to S3
            List<String> uploadedImageUrls = new ArrayList<>();
            if (productImages != null && !productImages.isEmpty()) {
                for (MultipartFile file : productImages) {
                    if (!file.isEmpty()) {
                        String url = s3Service.uploadProductImage(file, "product-" + name, userId);
                        uploadedImageUrls.add(url);
                    }
                }
            }

            SellerProduct product = new SellerProduct();
            product.setName(name);
            product.setCategory(category);
            product.setSubCategory(subCategory);
            product.setPrice(Integer.parseInt(priceStr));
            product.setStock(Integer.parseInt(stockStr));
            product.setDiscount(Integer.parseInt(discountStr));
            product.setDescription(description);
            product.setAttributesJson(attributesJson);
            product.setInfoImageUrl(infoImageUrl);

            ObjectMapper mapper = new ObjectMapper();
            product.setImageUrlsJson(mapper.writeValueAsString(uploadedImageUrls));

            product.setActive(true);
            product.setSold(0);
            product.setSku("SP" + System.currentTimeMillis());

            product.setSeller(seller);

            sellerProductRepository.save(product);

            return ResponseEntity.ok("Product created successfully.");

        } catch (Exception e) {
            e.printStackTrace();
            return ResponseEntity.status(500).body("Error: " + e.getMessage());
        }
    }

    // --- Update Product Endpoint ---
    @PostMapping("/api/products/update")
    public ResponseEntity<?> updateProduct(
            @RequestParam("id") Long productId,
            @RequestParam("name") String name,
            @RequestParam("category") String category,
            @RequestParam("subCategory") String subCategory,
            @RequestParam("price") String priceStr,
            @RequestParam("stock") String stockStr,
            @RequestParam("discount") String discountStr,
            @RequestParam("description") String description,
            @RequestParam("attributes") String attributesJson,
            // receive the "Listed as active" checkbox from the edit form
            @RequestParam(value = "active", required = false) String activeStr,
            @RequestParam(value = "infoImage", required = false) MultipartFile infoImage,
            @RequestParam(value = "productImages", required = false) List<MultipartFile> productImages,
            @RequestParam(value = "deleteImages", required = false) List<String> deleteImages,
            HttpSession session
    ) {
        try {
            Object userIdAttr = session.getAttribute("userId");
            if (userIdAttr == null) {
                return ResponseEntity.status(401).body("Unauthorized");
            }
            Long userId = Long.valueOf(userIdAttr.toString());

            User seller = userRepository.findById(userId)
                    .orElseThrow(() -> new RuntimeException("User not found with ID: " + userId));

            SellerProduct product = sellerProductRepository.findById(productId)
                    .orElseThrow(() -> new RuntimeException("Product not found"));

            // Security check: Ensure user owns this product
            if (product.getSeller() != null && !product.getSeller().getId().equals(userId)) {
                return ResponseEntity.status(403).body("Unauthorized access to product");
            }

            // Update fields
            product.setName(name);
            product.setCategory(category);
            product.setSubCategory(subCategory);
            product.setPrice(Integer.parseInt(priceStr));
            product.setStock(Integer.parseInt(stockStr));
            product.setDiscount(Integer.parseInt(discountStr));
            product.setDescription(description);
            product.setAttributesJson(attributesJson);
            product.setApprovalStatus(ProductApprovalStatus.PENDING);

            // persist the "Listed as active" checkbox to the database
            if (activeStr != null) {
                product.setActive(Boolean.parseBoolean(activeStr));
            }

            // Handle info image update
            if (infoImage != null && !infoImage.isEmpty()) {
                // Delete old info image from S3 if it exists
                if (product.getInfoImageUrl() != null && !product.getInfoImageUrl().isEmpty()) {
                    String oldPath = product.getInfoImageUrl().replace(S3_BUCKET_URL, "");
                    s3Service.deleteFile(oldPath);
                }
                // Upload new info image
                String newInfoImageUrl = s3Service.uploadProductImage(infoImage, "info-" + name, userId);
                product.setInfoImageUrl(newInfoImageUrl);
            }

            // Handle product images update
            if (productImages != null && !productImages.isEmpty()) {
                // Get existing images
                List<String> existingImageUrls = new ArrayList<>();
                if (product.getImageUrlsJson() != null && !product.getImageUrlsJson().isEmpty()) {
                    try {
                        ObjectMapper mapper = new ObjectMapper();
                        existingImageUrls = mapper.readValue(product.getImageUrlsJson(), List.class);
                    } catch (Exception e) {
                        e.printStackTrace();
                    }
                }

                // Remove deleted images
                if (deleteImages != null && !deleteImages.isEmpty()) {
                    existingImageUrls.removeAll(deleteImages);
                    // Delete from S3
                    for (String url : deleteImages) {
                        String path = url.replace(S3_BUCKET_URL, "");
                        s3Service.deleteFile(path);
                    }
                }

                // Upload new images
                for (MultipartFile file : productImages) {
                    if (!file.isEmpty()) {
                        String url = s3Service.uploadProductImage(file, "product-" + name, userId);
                        existingImageUrls.add(url);
                    }
                }

                // Save updated image list
                ObjectMapper mapper = new ObjectMapper();
                product.setImageUrlsJson(mapper.writeValueAsString(existingImageUrls));
            }

            sellerProductRepository.save(product);

            return ResponseEntity.ok("Product updated successfully.");

        } catch (Exception e) {
            e.printStackTrace();
            return ResponseEntity.status(500).body("Error: " + e.getMessage());
        }
    }

    // --- Toggle Active/Inactive (pill button in the products table) ---
    @PostMapping("/api/products/toggleActive")
    public ResponseEntity<?> toggleActive(
            @RequestParam("id") Long productId,
            @RequestParam("active") boolean active,
            HttpSession session
    ) {
        try {
            Object userIdAttr = session.getAttribute("userId");
            if (userIdAttr == null) {
                return ResponseEntity.status(401).body("Unauthorized");
            }
            Long userId = Long.valueOf(userIdAttr.toString());

            SellerProduct product = sellerProductRepository.findById(productId)
                    .orElseThrow(() -> new RuntimeException("Product not found"));

            // Security check: Ensure user owns this product
            if (product.getSeller() != null && !product.getSeller().getId().equals(userId)) {
                return ResponseEntity.status(403).body("Unauthorized access to product");
            }

            product.setActive(active);
            sellerProductRepository.save(product);

            return ResponseEntity.ok("ok");

        } catch (Exception e) {
            e.printStackTrace();
            return ResponseEntity.status(500).body("Error: " + e.getMessage());
        }
    }

    // --- Delete Product Endpoint ---
    @PostMapping("/api/products/delete")
    public ResponseEntity<?> deleteProduct(
            @RequestParam("id") Long productId,
            HttpSession session
    ) {
        try {
            Object userIdAttr = session.getAttribute("userId");
            if (userIdAttr == null) {
                return ResponseEntity.status(401).body("Unauthorized");
            }
            Long userId = Long.valueOf(userIdAttr.toString());

            User seller = userRepository.findById(userId)
                    .orElseThrow(() -> new RuntimeException("User not found with ID: " + userId));

            SellerProduct product = sellerProductRepository.findById(productId)
                    .orElseThrow(() -> new RuntimeException("Product not found"));

            // Security check: Ensure user owns this product
            if (product.getSeller() != null && !product.getSeller().getId().equals(userId)) {
                return ResponseEntity.status(403).body("Unauthorized access to product");
            }

            // Blocks if the product is in a live/scheduled flash sale, otherwise removes old flash history
            flashSaleService.detachProduct(productId);

            // Delete images from S3
            if (product.getInfoImageUrl() != null && !product.getInfoImageUrl().isEmpty()) {
                String path = product.getInfoImageUrl().replace(S3_BUCKET_URL, "");
                s3Service.deleteFile(path);
            }

            if (product.getImageUrlsJson() != null && !product.getImageUrlsJson().isEmpty()) {
                try {
                    ObjectMapper mapper = new ObjectMapper();
                    List<String> urls = mapper.readValue(product.getImageUrlsJson(), List.class);
                    for (String url : urls) {
                        String path = url.replace(S3_BUCKET_URL, "");
                        s3Service.deleteFile(path);
                    }
                } catch (Exception e) {
                    e.printStackTrace();
                }
            }

            // Delete product from database
            sellerProductRepository.delete(product);

            return ResponseEntity.ok("Product deleted successfully.");

        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(e.getMessage());
        } catch (Exception e) {
            e.printStackTrace();
            return ResponseEntity.status(500).body("Error: " + e.getMessage());
        }
    }

    @GetMapping("/api/seller/orders")
    public ResponseEntity<?> listSellerOrders(HttpSession session) {
        Object userIdAttr = session.getAttribute("userId");
        if (userIdAttr == null) {
            return ResponseEntity.status(401).body("Unauthorized");
        }
        Long userId = Long.valueOf(userIdAttr.toString());
        return ResponseEntity.ok()
                .header("Content-Type", "application/json")
                .body(orderService.sellerOrdersJson(userId));
    }

    @PostMapping("/api/orders/status")
    public ResponseEntity<?> updateOrderStatus(@RequestParam("ref") String ref,
                                               @RequestParam("action") String action,
                                               HttpSession session) {
        Object userIdAttr = session.getAttribute("userId");
        if (userIdAttr == null) {
            return ResponseEntity.status(401).body("Unauthorized");
        }
        Long userId = Long.valueOf(userIdAttr.toString());
        try {
            orderService.updateSellerOrderStatus(userId, ref, action);
            return ResponseEntity.ok("ok");
        } catch (SecurityException e) {
            return ResponseEntity.status(403).body(e.getMessage());
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(e.getMessage());
        } catch (Exception e) {
            e.printStackTrace();
            return ResponseEntity.status(500).body("Error: " + e.getMessage());
        }
    }

    // --- Seller Bank Info (masked) Update Endpoint ---
    @PostMapping("/api/seller/bank/update")
    public ResponseEntity<?> updateSellerBankInfo(
            @RequestParam("accountHolder") String accountHolder,
            @RequestParam("bankName") String bankName,
            @RequestParam(value = "accountIban", defaultValue = "") String accountIban,
            HttpSession session
    ) {
        try {
            Object userIdAttr = session.getAttribute("userId");
            if (userIdAttr == null) {
                return ResponseEntity.status(401).body("Unauthorized");
            }
            Long userId = Long.valueOf(userIdAttr.toString());

            SellerDocumentation doc = sellerDocumentationRepository.findByUserId(userId)
                    .orElseThrow(() -> new RuntimeException("Seller documentation not found"));

            // Update bank info fields
            doc.setAccountHolder(accountHolder.trim().toUpperCase(java.util.Locale.ROOT));
            doc.setBankName(bankName.trim());
            if (!accountIban.isEmpty()) {
                String normalizedAccount = normalizeAccountOrIban(accountIban);
                if (normalizedAccount == null) {
                    return ResponseEntity.badRequest().body("Invalid account number or IBAN format");
                }
                doc.setAccountIban(cryptoService.encrypt(normalizedAccount));
                doc.setAccountIbanMasked(MaskUtil.maskAccountNumber(normalizedAccount));
            }
            doc.setUpdatedAt(LocalDateTime.now()); // Update the timestamp

            sellerDocumentationRepository.save(doc);

            return ResponseEntity.ok("Bank information updated successfully.");

        } catch (Exception e) {
            e.printStackTrace();
            return ResponseEntity.status(500).body("Error: " + e.getMessage());
        }
    }

    // --- Admin Endpoint to Reveal Seller's Bank Info (for support) ---
    @GetMapping("/api/admin/seller/bank/reveal")
    public ResponseEntity<?> revealSellerBankInfo(
            @RequestParam("sellerId") Long sellerId,
            HttpSession session
    ) {
        Object adminIdAttr = session.getAttribute("userId");
        Object isAdminAttr = session.getAttribute("isAdmin");
        boolean isAdmin = Boolean.TRUE.equals(isAdminAttr);
        if (adminIdAttr == null || !isAdmin) {
            return ResponseEntity.status(403).body("Forbidden");
        }

        SellerDocumentation doc = sellerDocumentationRepository.findByUserId(sellerId).orElse(null);
        if (doc == null) {
            return ResponseEntity.status(404).body("Seller documentation not found");
        }

        try {
            String fullAccount = cryptoService.decrypt(doc.getAccountIban());
            logger.info("Admin bank-detail reveal: adminId={}, sellerId={}, timestamp={}", adminIdAttr, sellerId, LocalDateTime.now());

            Map<String, String> response = new LinkedHashMap<>();
            response.put("accountIban", fullAccount);
            return ResponseEntity.ok(response);
        } catch (IllegalStateException e) {
            return ResponseEntity.status(400).body("Account number is unavailable");
        }
    }

    private String normalizeAccountOrIban(String value) {
        if (value == null) return null;
        String normalized = value.replaceAll("[\\s-]", "").toUpperCase(java.util.Locale.ROOT);

        if (!normalized.matches("^[A-Z]{2}")) {

            return normalized.matches("\\d{8,20}") ? normalized : null;
        }

        if (!normalized.matches("[A-Z]{2}[0-9]{2}[A-Z0-9]{11,30}")) return null;

        String rearranged = normalized.substring(4) + normalized.substring(0, 4);
        StringBuilder numeric = new StringBuilder();
        for (char c : rearranged.toCharArray()) {
            numeric.append(Character.isDigit(c) ? c : (c - 'A' + 10));
        }

        int remainder = 0;
        for (char c : numeric.toString().toCharArray()) {
            remainder = (remainder * 10 + (c - '0')) % 97;
        }
        return remainder == 1 ? normalized : null;
    }
}