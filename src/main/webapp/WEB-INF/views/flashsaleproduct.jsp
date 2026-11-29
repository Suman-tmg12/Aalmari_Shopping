<%@ page language="java" contentType="text/html; charset=UTF-8" pageEncoding="UTF-8"%>
<%@ taglib uri="http://java.sun.com/jsp/jstl/core" prefix="c" %>
<!DOCTYPE html>
<html lang="en">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1.0">
    <title>⚡ Flash Sale: <c:out value="${product.title}"/> — Aalmari Store</title>
    <link rel="stylesheet" href="https://fonts.googleapis.com/css2?family=Material+Symbols+Outlined:opsz,wght,FILL,GRAD@20..48,100..700,0..1,-50..200" />
    <link rel="stylesheet" href="${pageContext.request.contextPath}/css/flashsaleproduct.css?v=4">
    <!-- Card styles (.ar-card ...) shared with productDetails.jsp -->
    <link rel="stylesheet" href="${pageContext.request.contextPath}/css/produc.css?v=11">
    <jsp:include page="/WEB-INF/components/tabbarlogoimages.jsp" />

    <%-- Mobile overrides for the "More Live Flash Deals" cards. Kept inline so they load AFTER produc.css. --%>
    <style>
        @media (max-width: 768px) {
            /* exactly 2 products per row */
            .ar-page { padding: 0 !important; width: 100% !important; max-width: 100% !important; }
            .ar-grid {
                display: grid !important;
                grid-template-columns: repeat(2, minmax(0, 1fr)) !important;
                gap: 10px !important;
                width: 100% !important;
            }
            .ar-card {
                width: 100% !important; min-width: 0 !important; max-width: 100% !important;
                height: auto !important; min-height: 0 !important; border-radius: 14px !important;
                margin: 0 !important;
            }
            .ar-card-link { display: block !important; width: 100% !important; }
            .ar-card-img { height: 110px !important; min-height: 0 !important; aspect-ratio: auto !important; }
            .ar-card-img img { width: 100% !important; height: 100% !important; object-fit: cover !important; }
            .ar-badge { font-size: 10px !important; padding: 2px 6px !important; top: 6px !important; left: 6px !important; }
            .ar-wish { width: 28px !important; height: 28px !important; top: 6px !important; right: 6px !important; }
            .ar-wish .material-symbols-outlined { font-size: 16px !important; }
            .ar-card-body { padding: 6px 8px 8px !important; gap: 3px !important; min-height: 0 !important; }
            .ar-card-top { font-size: 10px !important; gap: 4px; margin: 0 !important; }
            .ar-p-title {
                font-size: 13px !important; line-height: 1.25 !important; margin: 2px 0 0 !important; min-height: 0 !important;
                display: -webkit-box; -webkit-line-clamp: 2; -webkit-box-orient: vertical; overflow: hidden;
                overflow-wrap: anywhere;
            }
            .ar-price-row { flex-direction: column !important; align-items: stretch !important; gap: 4px !important; margin: 0 !important; }
            /* price + old price on ONE line */
            .ar-price-row > div:first-child { display: flex !important; flex-wrap: wrap; align-items: baseline; gap: 0 6px; }
            .ar-price { font-size: 15px !important; line-height: 1.2 !important; }
            .ar-old { font-size: 11px !important; line-height: 1.2 !important; }
            .ar-view {
                display: block !important; width: 100% !important; text-align: center;
                padding: 6px 8px !important; font-size: 12px !important; line-height: 1.2 !important;
                box-sizing: border-box;
            }
        }

        .go-to-store-btn, .ask-seller-btn {
            width: 100%; height: 48px; border-radius: 8px; display: flex;
            align-items: center; justify-content: center; gap: 8px;
            text-decoration: none; font-size: 15px; font-weight: 700;
            box-sizing: border-box; margin-top: 10px;
        }
        .go-to-store-btn { border: 1px solid #2e2e2e; background: #fff; color: #2e2e2e; }
        .go-to-store-btn:hover { background: #f5f5f5; }
        .ask-seller-btn { border: 0; background: #ff7b00; color: #fff; cursor: pointer; }
        .ask-seller-btn:hover { background: #e66d00; }
        .message-modal { position: fixed; inset: 0; z-index: 1000; display: none;
            align-items: center; justify-content: center; padding: 20px;
            background: rgba(15,23,42,.55); }
        .message-modal.open { display: flex; }
        .message-modal-card { position: relative; width: min(520px,100%); border-radius: 16px;
            background: #fff; padding: 28px; box-shadow: 0 24px 60px rgba(15,23,42,.24);
            max-height: 92vh; overflow-y: auto; box-sizing: border-box; }
        .message-modal-close { position: absolute; top: 12px; right: 14px; border: 0;
            background: none; font-size: 28px; cursor: pointer; color: #64748b; }
        .message-modal-icon { width: 44px; height: 44px; border-radius: 50%;
            display: inline-flex !important; align-items: center; justify-content: center;
            background: #fff2e6; color: #ff7b00; }
        .message-modal-card h2 { margin: 12px 0 6px; }
        .message-modal-card p { color: #64748b; margin: 0 0 18px; }
        .message-modal-card label { display: block; margin: 12px 0 6px; font-weight: 700; color: #334155; }
        .message-modal-card input, .message-modal-card textarea { width: 100%; box-sizing: border-box;
            border: 1px solid #dbe0e7; border-radius: 8px; padding: 12px; font: inherit; }
        .message-modal-card textarea { min-height: 130px; resize: vertical; }
        .message-modal-footer { display: flex; align-items: center; justify-content: space-between;
            gap: 12px; margin-top: 12px; }
        .message-modal-footer span { color: #94a3b8; font-size: 13px; }
        .message-modal-footer button { border: 0; border-radius: 8px; background: #ff7b00;
            color: #fff; padding: 12px 18px; font-weight: 700; cursor: pointer; }
        .message-modal-footer button:disabled { opacity: .65; cursor: not-allowed; }
        .customer-message-thread { display: none; flex-direction: column; gap: 8px;
            max-height: 180px; overflow-y: auto; padding: 8px 0; }
        .customer-message-bubble { max-width: 85%; border-radius: 10px; padding: 10px 12px;
            background: #f1f5f9; }
        .customer-message-bubble.seller-reply { align-self: flex-end; background: #fff2e6; }
        .customer-message-bubble strong { display: block; font-size: 12px; }
        .customer-message-bubble p { margin: 4px 0; color: #334155; white-space: pre-wrap; }
        .customer-message-bubble span { font-size: 11px; color: #94a3b8; }
        .message-error { min-height: 18px; color: #dc2626 !important; font-size: 13px; margin: 8px 0 0 !important; }
        @media (max-width: 768px) { .message-modal { padding: 12px; } .message-modal-card { padding: 20px 16px; } }
    </style>
</head>
<body>
    <jsp:include page="/WEB-INF/components/header.jsp" />

    <c:if test="${product == null}">
        <div class="flash-notfound">
            <h1>Flash deal not found</h1>
            <p>This deal may have ended.</p>
            <p><a href="${pageContext.request.contextPath}/">Return to Home</a></p>
        </div>
    </c:if>

    <c:if test="${product != null}">
    <div class="product-page">

        <!-- Breadcrumb -->
        <nav class="breadcrumb">
            <a href="${pageContext.request.contextPath}/">Home</a>
            <span>/</span>
            <a href="${pageContext.request.contextPath}/flash"><span class="flash-tag">⚡ Flash Sale</span></a>
            <span>/</span>
            <span class="current"><c:out value="${product.title}"/></span>
        </nav>

        <!-- Main Product Section -->
        <div class="product-main">

            <!-- Gallery -->
            <div class="product-gallery">
                <c:if test="${not empty product.galleryImages}">
                    <div class="gallery-thumbs">
                        <c:forEach var="img" items="${product.galleryImages}" varStatus="status">
                            <div class="thumb ${status.first ? 'active' : ''}">
                                <img src="${img}" alt="<c:out value='${product.title}'/>" class="thumb-img">
                            </div>
                        </c:forEach>
                    </div>
                </c:if>
                <div class="gallery-main">
                    <c:if test="${not empty product.mainImage}">
                        <img src="${product.mainImage}" alt="<c:out value='${product.title}'/>" id="mainImage">
                    </c:if>
                    <button type="button" class="wishlist-btn" aria-label="Add to wishlist" data-product-id="${product.productId}">
                        <span class="material-symbols-outlined">favorite</span>
                    </button>
                </div>
            </div>

            <!-- Info -->
            <div class="product-info">
                <div class="flash-banner-alert">
                    <span class="flash-banner-text">
                        <span class="material-symbols-outlined">bolt</span> FLASH SALE LIMITED OFFER
                    </span>
                    <span class="timer-badge">Ends in: <span id="fsTimer" data-end="${product.endTime}">--:--:--</span></span>
                </div>

                <h1 class="product-title"><c:out value="${product.title}"/></h1>

                <div class="product-price">
                    <span class="current-price">${product.currentPrice}</span>
                    <span class="original-price">${product.originalPrice}</span>
                    <span class="discount-badge">${product.discount}</span>
                </div>

                <!-- Stock bar -->
                <div class="stock-container">
                    <div class="stock-label">
                        Only <strong>${product.stockLeft}</strong> left at this price - order soon!
                        <span class="stock-meta">(limit ${product.limitPerCustomer} per customer · ${product.soldText})</span>
                    </div>
                    <div class="stock-bar">
                        <div class="stock-fill" style="width: ${product.percentLeft}%;"></div>
                    </div>
                </div>

                <div class="product-actions">
                    <div class="quantity-wrapper">
                        <label for="qtyInput" class="quantity">Quantity</label>
                        <div class="quantity-selector">
                            <button type="button" class="qty-btn minus" id="qtyMinus" aria-label="Decrease quantity">-</button>
                            <input type="number" value="1" min="1" max="${product.maxQty}" class="qty-input" id="qtyInput">
                            <button type="button" class="qty-btn plus" id="qtyPlus" aria-label="Increase quantity">+</button>
                        </div>
                        <span class="qty-note">Max ${product.maxQty} per order</span>
                    </div>

                    <div class="action-buttons">
                        <button type="button" class="buy-now-btn" data-product-id="${product.productId}" ${isOwner ? 'disabled style="opacity:.5;cursor:not-allowed"' : ''}>Claim Flash Deal</button>
                        <button type="button" class="add-to-cart-btn" data-product-id="${product.productId}" ${isOwner ? 'disabled style="opacity:.5;cursor:not-allowed"' : ''}>
                            <span class="material-symbols-outlined">shopping_bag</span>
                            Add to Cart
                        </button>
                    </div>
                    <c:if test="${isOwner}">
                        <div class="qty-note" style="color:#c2410c;font-weight:700">You cannot purchase a product that you sell.</div>
                    </c:if>
                </div>

                <c:if test="${not isOwner}">
                    <a href="${pageContext.request.contextPath}/store/${product.sellerId}" class="go-to-store-btn">
                        <span class="material-symbols-outlined">storefront</span>
                        Go to Store
                    </a>
                    <button type="button" class="ask-seller-btn" id="openMessageModal">
                        <span class="material-symbols-outlined">chat</span>
                        Ask Seller
                    </button>
                </c:if>
                <c:if test="${isOwner}">
                    <a href="${pageContext.request.contextPath}/store/${product.sellerId}" class="go-to-store-btn">
                        <span class="material-symbols-outlined">storefront</span>
                        Go to Store
                    </a>
                </c:if>
            </div>
        </div>

        <!-- Details -->
        <div class="product-tabs">
            <div class="tab-headers">
                <button type="button" class="tab-btn active">Flash Item Details</button>
            </div>
            <div class="tab-content">
                <div class="tab-panel active">
                    <div class="content-restriction-wrapper">
                        <div class="restricted-content-body" id="restrictedContentBody">
                            <%-- already sanitized on the server (Jsoup), so it is printed as HTML --%>
                            <div class="product-desc">${product.descriptionHtml}</div>

                            <c:if test="${not empty product.specs}">
                                <h4>Specifications</h4>
                                <ul class="specs-list">
                                    <c:forEach var="spec" items="${product.specs}">
                                        <li><strong><c:out value="${spec.key}"/></strong><span><c:out value="${spec.value}"/></span></li>
                                    </c:forEach>
                                </ul>
                            </c:if>

                            <c:if test="${not empty product.mainImage}">
                                <img src="${product.mainImage}" alt="<c:out value='${product.title}'/>" id="detailsMainImage">
                            </c:if>
                        </div>

                        <div class="restriction-overlay-ui" id="restrictionOverlayUi">
                            <button type="button" id="viewMoreBtn" class="view-more-action-btn">View More</button>
                        </div>

                        <div class="view-less-container" id="viewLessContainer">
                            <button type="button" id="viewLessBtn" class="view-less-action-btn">View Less</button>
                        </div>
                    </div>
                </div>
            </div>
        </div>

        <!-- More live flash deals (only live ones, the current deal is skipped) -->
        <c:if test="${not empty relatedFlashDeals}">
            <div class="related-header">
                <span class="related-title">⚡ More Live Flash Deals</span>
                <a href="${pageContext.request.contextPath}/flash" class="related-more">see all</a>
            </div>

            <div class="ar-page">
                <div class="ar-grid" id="flashRelatedGrid">
                    <c:forEach var="d" items="${relatedFlashDeals}">
                        <c:if test="${d.itemId ne param.id}">
                        <article class="ar-card">
                            <button type="button" class="ar-wish" aria-label="Save to wishlist">
                                <span class="material-symbols-outlined ar-ic-sm">favorite</span>
                            </button>
                            <a href="${pageContext.request.contextPath}/flashsaleproduct?id=${d.itemId}" class="ar-card-link">
                                <div class="ar-card-img">
                                    <c:if test="${not empty d.mainImage}">
                                        <img src="${d.mainImage}" alt="<c:out value='${d.title}'/>" loading="lazy">
                                    </c:if>
                                    <span class="ar-badge">${d.discount}</span>
                                </div>
                                <div class="ar-card-body">
                                    <div>
                                        <div class="ar-card-top">
                                            <span class="ar-brand">⚡ Flash</span>
                                        </div>
                                        <h3 class="ar-p-title"><c:out value="${d.title}"/></h3>
                                    </div>
                                    <div class="ar-price-row">
                                        <div>
                                            <div class="ar-price">${d.currentPrice}</div>
                                            <div class="ar-old">${d.originalPrice}</div>
                                        </div>
                                        <%-- Same hook as productDetails.jsp: .js-add-to-cart. Click is handled in the script below (it stops the parent <a> from navigating). --%>
                                        <span class="ar-view js-add-to-cart" role="button" tabindex="0"
                                              data-product-id="${d.productId}">Add to cart</span>
                                    </div>
                                </div>
                            </a>
                        </article>
                        </c:if>
                    </c:forEach>
                </div>
            </div>
            <div class="pagination" id="flashRelatedPagination"></div>
        </c:if>

    </div>
    </c:if>

    <jsp:include page="/WEB-INF/components/footer.jsp" />

    <!-- Seller message modal -->
    <c:if test="${not isOwner}">
    <div class="message-modal" id="sellerMessageModal">
        <div class="message-modal-card">
            <button type="button" class="message-modal-close" id="closeMessageModal" aria-label="Close">&times;</button>
            <span class="message-modal-icon material-symbols-outlined">chat</span>
            <h2>Ask the Seller</h2>
            <p>Send a message about <strong><c:out value="${product.title}"/></strong>.</p>
            <div class="customer-message-thread" id="customerMessageThread"></div>
            <label for="messageSubject">Subject</label>
            <input type="text" id="messageSubject" maxlength="120" value="Question about <c:out value="${product.title}"/>">
            <label for="messageBody">Message</label>
            <textarea id="messageBody" maxlength="2000" placeholder="Ask about availability, delivery, size, or product details..."></textarea>
            <div class="message-modal-footer">
                <span id="messageCharacterCount">0/2000</span>
                <button type="button" id="sendMessageBtn">Send Message</button>
            </div>
            <p class="message-error" id="messageError"></p>
        </div>
    </div>
    </c:if>

    <script>
        // ===== Mobile: keep the page below the fixed header (uses the header's real height) =====
        (function () {
            var page = document.querySelector('.product-page');
            var header = document.querySelector('.top-nav');
            if (!page || !header) return;
            function fitHeader() {
                var pos = getComputedStyle(header).position;
                if (window.innerWidth <= 768 && (pos === 'fixed' || pos === 'absolute')) {
                    page.style.marginTop = (header.offsetHeight + 36) + 'px';
                } else {
                    page.style.marginTop = '';
                }
            }
            fitHeader();
            window.addEventListener('resize', fitHeader);
            window.addEventListener('load', fitHeader);
        })();

        // ===== Gallery =====
        const mainImage = document.getElementById('mainImage');
        const detailsMainImage = document.getElementById('detailsMainImage');
        const thumbs = document.querySelectorAll('.thumb');
        thumbs.forEach(thumb => {
            thumb.addEventListener('click', () => {
                thumbs.forEach(t => t.classList.remove('active'));
                thumb.classList.add('active');
                const imgTag = thumb.querySelector('img');
                if (imgTag) {
                    if (mainImage) mainImage.src = imgTag.src;
                    if (detailsMainImage) detailsMainImage.src = imgTag.src;
                }
            });
        });

        // ===== Quantity (max comes from the server: flash stock left and per-customer limit) =====
        const qtyInput = document.getElementById('qtyInput');
        const qtyMinus = document.getElementById('qtyMinus');
        const qtyPlus  = document.getElementById('qtyPlus');
        if (qtyMinus && qtyPlus && qtyInput) {
            const max = parseInt(qtyInput.max) || 1;
            function clampQty() {
                let v = parseInt(qtyInput.value) || 1;
                qtyInput.value = Math.max(1, Math.min(max, v));
            }
            qtyMinus.addEventListener('click', () => {
                let v = parseInt(qtyInput.value) || 1;
                if (v > 1) qtyInput.value = v - 1;
            });
            qtyPlus.addEventListener('click', () => {
                let v = parseInt(qtyInput.value) || 1;
                if (v < max) qtyInput.value = v + 1;
            });
            qtyInput.addEventListener('change', clampQty);
        }


        // Add to Cart: same flow as productDetails.jsp (addToCart is defined in Cart.js, loaded by header.jsp)
        const PRODUCT_ID = '${product.productId}';

        // Shared helper for both main buttons. Returns a Promise that resolves after addToCart finishes.
        function addFlashItemToCart(btn) {
            const max = parseInt(qtyInput ? qtyInput.max : 1) || 1;
            const qty = Math.max(1, Math.min(max, parseInt(qtyInput ? qtyInput.value : 1) || 1));
            console.log('[flash cart] click', { PRODUCT_ID: PRODUCT_ID, qty: qty });

            if (!PRODUCT_ID || PRODUCT_ID === 'null') {
                console.error('[flash cart] PRODUCT_ID is empty: check product.productId in the controller/DTO');
                alert('This deal has no product id, so it cannot be added to the cart.');
                return Promise.reject(new Error('missing product id'));
            }
            if (typeof addToCart !== 'function') {
                console.error('[flash cart] addToCart is not defined: Cart.js is not loaded on this page (check the path/casing in header.jsp)');
                alert('Cart is not available on this page.');
                return Promise.reject(new Error('addToCart missing'));
            }
            try {
                return Promise.resolve(addToCart(PRODUCT_ID, qty, btn));
            } catch (e) {
                console.error('[flash cart] addToCart threw:', e);
                return Promise.reject(e);
            }
        }

        // Add to Cart
        const addToCartBtn = document.querySelector('.add-to-cart-btn');
        if (addToCartBtn) {
            addToCartBtn.addEventListener('click', function () {
                addFlashItemToCart(addToCartBtn)
                    .then(function (r) { console.log('[flash cart] done', r); })
                    .catch(function (e) { console.error('[flash cart] failed', e); });
            });
        }

        // Claim Flash Deal: same checkout flow as the Buy Now button on productDetail.jsp
        const claimBtn = document.querySelector('.buy-now-btn');
        if (claimBtn) {
            claimBtn.addEventListener('click', async function () {
                if (claimBtn.disabled) return;
                const qty = Math.max(1, Math.min(
                    parseInt(qtyInput ? qtyInput.max : '10', 10) || 10,
                    parseInt(qtyInput ? qtyInput.value : '1', 10) || 1
                ));
                claimBtn.disabled = true;
                claimBtn.textContent = 'Preparing checkout...';
                try {
                    const form = new URLSearchParams();
                    form.append('productId', PRODUCT_ID);
                    form.append('quantity', String(qty));
                    const response = await fetch('${pageContext.request.contextPath}/checkout/buy-now', {
                        method: 'POST',
                        headers: { 'Content-Type': 'application/x-www-form-urlencoded' },
                        body: form.toString()
                    });
                    const data = await response.json().catch(function () { return {}; });
                    if (response.status === 401) {
                        window.location.href = '${pageContext.request.contextPath}/login';
                        return;
                    }
                    if (!response.ok) throw new Error(data.error || 'Could not start checkout.');
                    window.location.href = '${pageContext.request.contextPath}' + data.redirect;
                } catch (error) {
                    alert(error.message);
                    claimBtn.disabled = false;
                    claimBtn.textContent = 'Claim Flash Deal';
                }
            });
        }

        // ===== Countdown; when it hits zero the deal is over, so go back to the list =====
        (function () {
            const el = document.getElementById('fsTimer');
            if (!el) return;
            const end = Number(el.dataset.end);
            const pad = n => String(n).padStart(2, '0');
            function tick() {
                let s = Math.floor((end - Date.now()) / 1000);
                if (s <= 0) {
                    el.textContent = 'Ended';
                    setTimeout(() => { location.href = '${pageContext.request.contextPath}/flash'; }, 1500);
                    return false;
                }
                const d = Math.floor(s / 86400); s %= 86400;
                const h = Math.floor(s / 3600);  s %= 3600;
                const m = Math.floor(s / 60);    s %= 60;
                el.textContent = (d ? d + 'd ' : '') + pad(h) + ':' + pad(m) + ':' + pad(s);
                return true;
            }
            if (tick()) {
                const t = setInterval(() => { if (!tick()) clearInterval(t); }, 1000);
            }
        })();



       // ===== Related deals: Add to cart (stops the parent <a> from navigating) =====
       (function () {
           var grid = document.getElementById('flashRelatedGrid');
           if (!grid) return;

           function handle(e) {
               var el = e.target.closest('.js-add-to-cart');
               if (!el || !grid.contains(el)) return;
               e.preventDefault();
               e.stopPropagation();

               var id = el.getAttribute('data-product-id');
               if (!id || id === 'null' || id === '0') {
                   console.error('[flash cart] related card has no product id');
                   alert('This deal cannot be added to the cart right now.');
                   return;
               }
               if (typeof addToCart !== 'function') {
                   console.error('[flash cart] addToCart is not defined: Cart.js is not loaded on this page');
                   alert('Cart is not available on this page.');
                   return;
               }

               // Do NOT set el.dataset.busy here: addToCart() already uses it to block double clicks.
               addToCart(id, 1, el);
           }

           // capture phase: runs before the <a> navigates and before any other handler
           grid.addEventListener('click', handle, true);
           grid.addEventListener('keydown', function (e) {
               if (e.key === 'Enter' || e.key === ' ') handle(e);
           }, true);
       })();

        // ===== Related deals: server-side pagination =====
        (function () {
            var grid = document.getElementById('flashRelatedGrid');
            var nav  = document.getElementById('flashRelatedPagination');
            if (!grid || !nav) return;

            var current = parseInt('${relatedCurrentPage}', 10) || 1;
            var total = parseInt('${relatedTotalPages}', 10) || 0;
            if (total <= 1) { nav.style.display = 'none'; return; }

            function makeItem(label, page, active, disabled) {
                var el = document.createElement(disabled ? 'span' : 'a');
                el.innerHTML = label;
                if (disabled) el.className = 'disabled';
                else if (active) { el.className = 'active'; el.setAttribute('aria-current', 'page'); }
                else {
                    var u = new URL(window.location.href);
                    u.searchParams.set('page', page);
                    u.searchParams.set('size', '${relatedPageSize}');
                    el.href = u.pathname + u.search;
                }
                return el;
            }

            nav.appendChild(makeItem('&lt; Previous', current - 1, false, current === 1));
            var start = Math.max(1, current - 2), end = Math.min(total, current + 2);
            if (start > 1) nav.appendChild(makeItem('1', 1, current === 1, false));
            if (start > 2) { var dots = document.createElement('span'); dots.className = 'pg-dots'; dots.textContent = '...'; nav.appendChild(dots); }
            for (var p = start; p <= end; p++) nav.appendChild(makeItem(String(p), p, p === current, false));
            if (end < total - 1) { var dots2 = document.createElement('span'); dots2.className = 'pg-dots'; dots2.textContent = '...'; nav.appendChild(dots2); }
            if (end < total) nav.appendChild(makeItem(String(total), total, current === total, false));
            nav.appendChild(makeItem('Next &gt;', current + 1, false, current === total));
        })();

        // ===== VIEW MORE / VIEW LESS =====
        const viewMoreBtn = document.getElementById('viewMoreBtn');
        const viewLessBtn = document.getElementById('viewLessBtn');
        const restrictionOverlay = document.getElementById('restrictionOverlayUi');
        const restrictedBody = document.getElementById('restrictedContentBody');
        const viewLessContainer = document.getElementById('viewLessContainer');

        if (viewMoreBtn && viewLessBtn && restrictionOverlay && restrictedBody && viewLessContainer) {
            const VISIBLE_IMAGE_PX = 260;
            const MIN_COLLAPSED_PX = 300;
            let expanded = false;

            function collapsedHeight() {
                const img = document.getElementById('detailsMainImage');
                if (!img) return 400;
                return Math.max(MIN_COLLAPSED_PX, img.offsetTop + VISIBLE_IMAGE_PX);
            }
            function applyCollapsed() {
                const h = collapsedHeight();
                if (restrictedBody.scrollHeight <= h + 40) {
                    restrictedBody.style.maxHeight = 'none';
                    restrictionOverlay.style.display = 'none';
                    return;
                }
                restrictedBody.style.maxHeight = h + 'px';
                restrictedBody.style.overflow = 'hidden';
                restrictionOverlay.style.display = 'flex';
                viewLessContainer.style.display = 'none';
            }
            viewMoreBtn.addEventListener('click', function () {
                expanded = true;
                restrictionOverlay.style.display = 'none';
                restrictedBody.style.maxHeight = 'none';
                restrictedBody.style.overflow = 'visible';
                viewLessContainer.style.display = 'flex';
            });
            viewLessBtn.addEventListener('click', function () {
                expanded = false;
                applyCollapsed();
                restrictedBody.scrollIntoView({ behavior: 'smooth', block: 'start' });
            });
            const detailImg = document.getElementById('detailsMainImage');
            if (detailImg && !detailImg.complete) {
                detailImg.addEventListener('load', () => { if (!expanded) applyCollapsed(); });
            }
            window.addEventListener('resize', () => { if (!expanded) applyCollapsed(); });
            applyCollapsed();
        }

        // ===== Seller message modal: open/close =====
        const openMessageModal = document.getElementById('openMessageModal');
        const closeMessageModal = document.getElementById('closeMessageModal');
        const sellerMessageModal = document.getElementById('sellerMessageModal');
        if (openMessageModal && closeMessageModal && sellerMessageModal) {
            openMessageModal.addEventListener('click', function () {
                sellerMessageModal.classList.add('open');
            });
            closeMessageModal.addEventListener('click', function () {
                sellerMessageModal.classList.remove('open');
            });
            // Close modal if clicking outside of the card
            sellerMessageModal.addEventListener('click', function (e) {
                if (e.target === sellerMessageModal) {
                    sellerMessageModal.classList.remove('open');
                }
            });
        }

        // ===== Seller message: open, load thread, and send =====
        const messageModal = document.getElementById('sellerMessageModal');
        const messageBody = document.getElementById('messageBody');
        const messageSubject = document.getElementById('messageSubject');
        const messageCharacterCount = document.getElementById('messageCharacterCount');
        const sendMessageBtn = document.getElementById('sendMessageBtn');
        const messageError = document.getElementById('messageError');
        const customerMessageThread = document.getElementById('customerMessageThread');

        function escapeMessageText(value) {
            return String(value == null ? '' : value).replace(/[&<>"']/g, function (c) {
                return ({ '&':'&amp;', '<':'&lt;', '>':'&gt;', '"':'&quot;', "'":"&#39;" })[c];
            });
        }

        function loadCustomerMessages() {
            if (!customerMessageThread) return;
            fetch('${pageContext.request.contextPath}/api/products/' + PRODUCT_ID + '/messages/thread')
                .then(function (response) { if (!response.ok) throw new Error('Unable to load replies'); return response.json(); })
                .then(function (items) {
                    if (!items || items.length === 0) {
                        customerMessageThread.innerHTML = '';
                        customerMessageThread.style.display = 'none';
                        return;
                    }
                    customerMessageThread.style.display = 'flex';
                    customerMessageThread.innerHTML = items.map(function (item) {
                        return '<div class="customer-message-bubble ' + (item.seller ? 'seller-reply' : 'customer-message') + '">' +
                            '<strong>' + escapeMessageText(item.seller ? 'Seller' : 'You') + '</strong>' +
                            '<p>' + escapeMessageText(item.text) + '</p>' +
                            '<span>' + escapeMessageText(item.time) + '</span></div>';
                    }).join('');
                    customerMessageThread.scrollTop = customerMessageThread.scrollHeight;
                }).catch(function () { customerMessageThread.innerHTML = ''; });
        }

        if (openMessageModal && messageModal) {
            openMessageModal.addEventListener('click', function () {
                <c:choose>
                    <c:when test="${empty sessionScope.userId}">
                        window.location.href = '${pageContext.request.contextPath}/login';
                    </c:when>
                    <c:otherwise>
                        messageModal.classList.add('open');
                        loadCustomerMessages();
                        if (messageBody) messageBody.focus();
                    </c:otherwise>
                </c:choose>
            });
        }
        if (closeMessageModal && messageModal) closeMessageModal.addEventListener('click', function () {
            messageModal.classList.remove('open');
            if (messageError) messageError.textContent = '';
        });
        if (messageModal) messageModal.addEventListener('click', function (event) {
            if (event.target === messageModal) {
                messageModal.classList.remove('open');
                if (messageError) messageError.textContent = '';
            }
        });
        if (messageBody && messageCharacterCount) messageBody.addEventListener('input', function () {
            messageCharacterCount.textContent = messageBody.value.length + '/2000';
        });

        if (sendMessageBtn) sendMessageBtn.addEventListener('click', function () {
            var subject = messageSubject ? messageSubject.value.trim() : '';
            var body = messageBody ? messageBody.value.trim() : '';
            if (!body) { messageError.textContent = 'Write a message before sending.'; return; }
            sendMessageBtn.disabled = true;
            sendMessageBtn.textContent = 'Sending...';
            messageError.textContent = '';
            fetch('${pageContext.request.contextPath}/api/products/' + PRODUCT_ID + '/messages', {
                method: 'POST', headers: { 'Content-Type': 'application/json' },
                body: JSON.stringify({ subject: subject, body: body })
            }).then(function (response) {
                return response.json().catch(function () { return {}; }).then(function (data) {
                    if (!response.ok) throw new Error(data.error || 'Unable to send message.');
                    return data;
                });
            }).then(function (data) {
                messageBody.value = '';
                if (messageCharacterCount) messageCharacterCount.textContent = '0/2000';
                loadCustomerMessages();
                messageError.textContent = data.message || 'Your message was sent to the seller.';
            }).catch(function (error) {
                messageError.textContent = error.message;
            }).finally(function () {
                sendMessageBtn.disabled = false;
                sendMessageBtn.textContent = 'Send Message';
            });
        });
    </script>
</body>
</html>