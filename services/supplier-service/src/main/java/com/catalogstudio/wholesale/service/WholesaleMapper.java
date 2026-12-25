package com.catalogstudio.wholesale.service;

import com.catalogstudio.supplier.client.UserDirectoryClient;
import com.catalogstudio.supplier.client.UserSnapshot;
import com.catalogstudio.wholesale.dto.CategoryResponse;
import com.catalogstudio.wholesale.dto.ColorSwatch;
import com.catalogstudio.wholesale.dto.BankDetailsDto;
import com.catalogstudio.wholesale.dto.OrderLogisticsDto;
import com.catalogstudio.wholesale.dto.OrderResponse;
import com.catalogstudio.wholesale.dto.OrderTimelineItem;
import com.catalogstudio.wholesale.dto.ProductCardResponse;
import com.catalogstudio.wholesale.dto.ProductDetailResponse;
import com.catalogstudio.wholesale.dto.ProductImageResponse;
import com.catalogstudio.wholesale.dto.StoreResponse;
import com.catalogstudio.wholesale.dto.VariantCell;
import com.catalogstudio.wholesale.entity.WholesaleCategory;
import com.catalogstudio.wholesale.entity.WholesaleOrder;
import com.catalogstudio.wholesale.entity.WholesaleOrderItem;
import com.catalogstudio.wholesale.entity.WholesaleOrderStatusHistory;
import com.catalogstudio.wholesale.entity.WholesaleProduct;
import com.catalogstudio.wholesale.entity.WholesaleProductImage;
import com.catalogstudio.wholesale.entity.WholesaleStore;
import com.catalogstudio.wholesale.entity.WholesaleStoreCategory;
import com.catalogstudio.wholesale.entity.WholesaleVariant;
import com.catalogstudio.wholesale.repository.WholesaleCategoryRepository;
import com.catalogstudio.wholesale.repository.WholesaleOrderItemRepository;
import com.catalogstudio.wholesale.repository.WholesaleOrderStatusHistoryRepository;
import com.catalogstudio.wholesale.repository.WholesaleProductImageRepository;
import com.catalogstudio.wholesale.repository.WholesaleProductRepository;
import com.catalogstudio.wholesale.repository.WholesaleStoreCategoryRepository;
import com.catalogstudio.wholesale.repository.WholesaleStoreRepository;
import com.catalogstudio.wholesale.repository.WholesaleVariantRepository;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

/**
 * Entity -> DTO mapping with batched lookups (open-in-view is off; no lazy associations are used).
 * Call from inside a service transaction.
 */
@Component
@RequiredArgsConstructor
public class WholesaleMapper {

    private final WholesaleCategoryRepository categoryRepository;
    private final WholesaleStoreRepository storeRepository;
    private final WholesaleProductRepository productRepository;
    private final WholesaleStoreCategoryRepository storeCategoryRepository;
    private final WholesaleProductImageRepository imageRepository;
    private final WholesaleVariantRepository variantRepository;
    private final WholesaleOrderItemRepository orderItemRepository;
    private final WholesaleOrderStatusHistoryRepository orderStatusHistoryRepository;
    private final UserDirectoryClient userDirectoryClient;

    public CategoryResponse category(WholesaleCategory category) {
        return new CategoryResponse(category.getUuid(), category.getName(), category.getSlug(), category.getProductCount());
    }

    // --- stores ---------------------------------------------------------------------------

    public StoreResponse store(WholesaleStore store, boolean ownerView) {
        return stores(List.of(store), ownerView).get(0);
    }

    public List<StoreResponse> stores(List<WholesaleStore> stores, boolean ownerView) {
        if (stores.isEmpty()) {
            return List.of();
        }
        List<Long> storeIds = stores.stream().map(WholesaleStore::getId).toList();
        Map<Long, List<Long>> categoryIdsByStore = new HashMap<>();
        Set<Long> allCategoryIds = new LinkedHashSet<>();
        for (WholesaleStoreCategory link : storeCategoryRepository.findByStoreIdIn(storeIds)) {
            categoryIdsByStore.computeIfAbsent(link.getStoreId(), k -> new ArrayList<>()).add(link.getCategoryId());
            allCategoryIds.add(link.getCategoryId());
        }
        Map<Long, WholesaleCategory> categories = categoryRepository.findAllById(allCategoryIds).stream()
                .collect(Collectors.toMap(WholesaleCategory::getId, c -> c));
        List<StoreResponse> result = new ArrayList<>(stores.size());
        for (WholesaleStore store : stores) {
            List<CategoryResponse> storeCategories = categoryIdsByStore.getOrDefault(store.getId(), List.of()).stream()
                    .map(categories::get)
                    .filter(java.util.Objects::nonNull)
                    .sorted(Comparator.comparingInt(WholesaleCategory::getSortOrder))
                    .map(this::category)
                    .toList();
            result.add(toStoreResponse(store, storeCategories, ownerView, null));
        }
        return result;
    }

    public StoreResponse store(WholesaleStore store, boolean ownerView, StoreWorkspace workspace) {
        List<CategoryResponse> storeCategories = stores(List.of(store), ownerView).get(0).categories();
        return toStoreResponse(store, storeCategories, ownerView, workspace);
    }

    private StoreResponse toStoreResponse(
            WholesaleStore store,
            List<CategoryResponse> storeCategories,
            boolean ownerView,
            StoreWorkspace workspace) {
        return new StoreResponse(
                store.getUuid(),
                store.getStoreName(),
                store.getSlug(),
                store.getDescription(),
                store.getCity(),
                store.getState(),
                ownerView ? store.getAddressLine() : null,
                ownerView ? store.getPincode() : null,
                ownerView ? store.getPan() : null,
                store.getStatus().name(),
                store.getProductCount(),
                storeCategories,
                ownerView ? store.getGstin() : null,
                ownerView ? store.getGstLegalName() : null,
                ownerView ? store.getGstVerificationStatus() : null,
                ownerView ? store.getGstVerifiedAt() : null,
                store.getPhone(),
                ownerView ? store.getEmail() : null,
                store.getGstPercent(),
                ownerView ? store.getBankAccountName() : null,
                ownerView ? store.getBankAccountNumber() : null,
                ownerView ? store.getBankName() : null,
                ownerView ? store.getBankIfsc() : null,
                ownerView ? store.getBankBranch() : null,
                ownerView ? store.getInvoiceTerms() : null,
                store.getReturnPolicyTitle(),
                store.getReturnPolicyDescription(),
                store.getExchangePolicyTitle(),
                store.getExchangePolicyDescription(),
                ownerView ? store.getDeletionRequestedAt() : null,
                ownerView ? store.getDeletionVisibleUntil() : null,
                ownerView ? store.getPurgeAfter() : null,
                workspace == null ? null : workspace.readOnly(),
                workspace == null ? null : workspace.canRevokeDeletion(),
                workspace == null ? null : workspace.hidden(),
                workspace == null ? null : workspace.role().name(),
                workspace == null
                        ? null
                        : workspace.permissions().stream().map(Enum::name).sorted().toList());
    }

    // --- products -------------------------------------------------------------------------

    public List<ProductCardResponse> productCards(List<WholesaleProduct> products) {
        if (products.isEmpty()) {
            return List.of();
        }
        List<Long> productIds = products.stream().map(WholesaleProduct::getId).toList();
        Map<Long, WholesaleStore> stores = storeRepository
                .findByIdIn(products.stream().map(WholesaleProduct::getStoreId).collect(Collectors.toSet()))
                .stream().collect(Collectors.toMap(WholesaleStore::getId, s -> s));
        Map<Long, WholesaleCategory> categories = categoryRepository
                .findAllById(products.stream().map(WholesaleProduct::getCategoryId).collect(Collectors.toSet()))
                .stream().collect(Collectors.toMap(WholesaleCategory::getId, c -> c));
        Map<Long, List<ColorSwatch>> colors = new HashMap<>();
        for (Object[] row : variantRepository.findColorsByProductIds(productIds)) {
            Long productId = (Long) row[0];
            colors.computeIfAbsent(productId, k -> new ArrayList<>())
                    .add(new ColorSwatch((String) row[1], (String) row[2]));
        }
        List<ProductCardResponse> result = new ArrayList<>(products.size());
        for (WholesaleProduct product : products) {
            WholesaleStore store = stores.get(product.getStoreId());
            WholesaleCategory category = categories.get(product.getCategoryId());
            List<ColorSwatch> productColors = colors.getOrDefault(product.getId(), List.of()).stream()
                    .sorted(Comparator.comparing(ColorSwatch::label, String.CASE_INSENSITIVE_ORDER))
                    .toList();
            result.add(new ProductCardResponse(
                    product.getUuid(),
                    product.getSlug(),
                    product.getTitle(),
                    product.getProductCode(),
                    product.getStatus().name(),
                    product.getPrimaryImageUrl(),
                    product.getMinPrice(),
                    product.getMaxPrice(),
                    product.getMrp(),
                    productColors,
                    product.getTotalStock(),
                    product.getBookedCount(),
                    category == null ? null : category.getName(),
                    category == null ? null : category.getSlug(),
                    store == null ? null : store.getUuid(),
                    store == null ? null : store.getStoreName(),
                    store == null ? null : store.getSlug()));
        }
        return result;
    }

    public ProductDetailResponse productDetail(WholesaleProduct product, boolean ownerView) {
        WholesaleStore store = storeRepository.findById(product.getStoreId()).orElseThrow();
        WholesaleCategory category = categoryRepository.findById(product.getCategoryId()).orElseThrow();
        List<WholesaleProductImage> images = imageRepository.findByProductIdOrderBySortOrderAscIdAsc(product.getId());
        List<WholesaleVariant> variants = variantRepository.findByProductIdOrderByColorLabelAscSizeLabelAsc(product.getId());
        if (!ownerView) {
            variants = variants.stream().filter(v -> v.getStatus() == WholesaleVariant.Status.ACTIVE).toList();
        }

        Map<String, ColorSwatch> colors = new LinkedHashMap<>();
        Set<String> sizes = new LinkedHashSet<>();
        Map<String, Map<String, Integer>> matrix = new LinkedHashMap<>();
        List<VariantCell> cells = new ArrayList<>(variants.size());
        for (WholesaleVariant v : variants) {
            colors.putIfAbsent(v.getColorLabel().toLowerCase(), new ColorSwatch(v.getColorLabel(), v.getColorHex()));
            sizes.add(v.getSizeLabel());
            matrix.computeIfAbsent(v.getColorLabel(), k -> new LinkedHashMap<>()).put(v.getSizeLabel(), v.available());
            cells.add(variantCell(v, ownerView));
        }
        List<String> orderedSizes = sortSizes(sizes);
        // Keep matrix rows in size order so tables render consistently.
        Map<String, Map<String, Integer>> orderedMatrix = new LinkedHashMap<>();
        matrix.forEach((color, bySize) -> {
            Map<String, Integer> row = new LinkedHashMap<>();
            for (String size : orderedSizes) {
                if (bySize.containsKey(size)) {
                    row.put(size, bySize.get(size));
                }
            }
            orderedMatrix.put(color, row);
        });

        return new ProductDetailResponse(
                product.getUuid(),
                product.getSlug(),
                product.getTitle(),
                product.getProductCode(),
                product.getStatus().name(),
                product.getDescription(),
                product.getDetailsText(),
                product.getMrp(),
                product.getMinPrice(),
                product.getMaxPrice(),
                product.getTotalStock(),
                product.getBookedCount(),
                category(category),
                new ProductDetailResponse.StoreSummary(
                        store.getUuid(),
                        store.getStoreName(),
                        store.getSlug(),
                        store.getCity(),
                        store.getState(),
                        store.getPhone(),
                        store.getEmail(),
                        store.getReturnPolicyTitle(),
                        store.getReturnPolicyDescription(),
                        store.getExchangePolicyTitle(),
                        store.getExchangePolicyDescription()),
                images.stream()
                        .map(i -> new ProductImageResponse(i.getUuid(), i.getPublicUrl(), i.getColorLabel(), i.getSortOrder()))
                        .toList(),
                new ArrayList<>(colors.values()),
                orderedSizes,
                orderedMatrix,
                cells);
    }

    public VariantCell variantCell(WholesaleVariant v, boolean ownerView) {
        return new VariantCell(
                v.getUuid(),
                v.getSku(),
                v.getColorLabel(),
                v.getSizeLabel(),
                v.getColorHex(),
                v.getPrice(),
                v.getMrp(),
                v.available(),
                ownerView ? v.getOnHand() : null,
                ownerView ? v.getReserved() : null,
                v.getStatus().name());
    }

    private static final List<String> SIZE_ORDER = List.of(
            "XXS", "XS", "S", "M", "L", "XL", "XXL", "2XL", "XXXL", "3XL", "4XL", "5XL", "FREE", "FREE SIZE");

    static List<String> sortSizes(Collection<String> sizes) {
        return sizes.stream().sorted((a, b) -> {
            int ia = SIZE_ORDER.indexOf(a.trim().toUpperCase());
            int ib = SIZE_ORDER.indexOf(b.trim().toUpperCase());
            if (ia >= 0 && ib >= 0) {
                return Integer.compare(ia, ib);
            }
            Double na = numeric(a);
            Double nb = numeric(b);
            if (na != null && nb != null) {
                return Double.compare(na, nb);
            }
            if (ia >= 0) {
                return -1;
            }
            if (ib >= 0) {
                return 1;
            }
            return a.compareToIgnoreCase(b);
        }).toList();
    }

    private static Double numeric(String value) {
        try {
            return Double.parseDouble(value.trim());
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    // --- orders ---------------------------------------------------------------------------

    /** @param buyerView true for the buyer (contact revealed after accept); false for the store owner. */
    public List<OrderResponse> orders(List<WholesaleOrder> orders, boolean buyerView) {
        if (orders.isEmpty()) {
            return List.of();
        }
        List<Long> orderIds = orders.stream().map(WholesaleOrder::getId).toList();
        Map<Long, List<WholesaleOrderItem>> itemsByOrder = new HashMap<>();
        List<WholesaleOrderItem> allItems = orderItemRepository.findByOrderIdInOrderByIdAsc(orderIds);
        if (buyerView) {
            for (WholesaleOrder order : orders) {
                com.catalogstudio.wholesale.crypto.BillAmountCrypto.openForBuyer(order);
            }
            for (WholesaleOrderItem item : allItems) {
                com.catalogstudio.wholesale.crypto.BillAmountCrypto.openForBuyer(item);
            }
        }
        for (WholesaleOrderItem item : allItems) {
            itemsByOrder.computeIfAbsent(item.getOrderId(), k -> new ArrayList<>()).add(item);
        }
        Map<Long, java.util.UUID> variantUuids = variantRepository
                .findAllById(allItems.stream().map(WholesaleOrderItem::getVariantId).collect(Collectors.toSet()))
                .stream().collect(Collectors.toMap(WholesaleVariant::getId, WholesaleVariant::getUuid));
        Map<Long, java.util.UUID> productUuids = productRepository
                .findAllById(allItems.stream().map(WholesaleOrderItem::getProductId).collect(Collectors.toSet()))
                .stream().collect(Collectors.toMap(WholesaleProduct::getId, WholesaleProduct::getUuid));
        Map<Long, WholesaleStore> stores = storeRepository
                .findByIdIn(orders.stream().map(WholesaleOrder::getStoreId).collect(Collectors.toSet()))
                .stream().collect(Collectors.toMap(WholesaleStore::getId, s -> s));
        Map<Long, UserSnapshot> buyers = new HashMap<>();
        if (!buyerView) {
            Set<Long> buyerIds = orders.stream()
                    .map(WholesaleOrder::getBuyerUserId)
                    .filter(java.util.Objects::nonNull)
                    .collect(Collectors.toSet());
            if (!buyerIds.isEmpty()) {
                buyers.putAll(userDirectoryClient.findByIds(buyerIds));
            }
        }

        Map<Long, List<OrderTimelineItem>> timelines = new HashMap<>();
        for (WholesaleOrderStatusHistory entry : orderStatusHistoryRepository.findByOrderIdInOrderByCreatedAtAsc(orderIds)) {
            timelines.computeIfAbsent(entry.getOrderId(), k -> new ArrayList<>()).add(new OrderTimelineItem(
                    entry.getUuid(),
                    entry.getFromStatus(),
                    entry.getToStatus(),
                    entry.getActorRole(),
                    entry.getNote(),
                    entry.getCreatedAt()));
        }

        List<OrderResponse> result = new ArrayList<>(orders.size());
        for (WholesaleOrder order : orders) {
            WholesaleStore store = stores.get(order.getStoreId());
            List<OrderResponse.Item> items = itemsByOrder.getOrDefault(order.getId(), List.of()).stream()
                    .map(i -> new OrderResponse.Item(
                            i.getUuid(),
                            variantUuids.get(i.getVariantId()),
                            productUuids.get(i.getProductId()),
                            i.getProductTitle(),
                            i.getColorLabel(),
                            i.getSizeLabel(),
                            i.getSku(),
                            i.getHsnSac(),
                            i.getUnitPrice(),
                            i.getAcceptedUnitPrice(),
                            i.getQuantity(),
                            i.getLineTotal()))
                    .toList();
            OrderResponse.SupplierContact contact = null;
            if (buyerView && store != null) {
                contact = new OrderResponse.SupplierContact(store.getPhone(), store.getEmail());
            }
            OrderResponse.BuyerInfo buyer = null;
            if (!buyerView) {
                if (order.getSource() == WholesaleOrder.Source.MANUAL || order.getBuyerUserId() == null) {
                    buyer = new OrderResponse.BuyerInfo(
                            order.getBuyerName(),
                            order.getBuyerEmail(),
                            order.getBuyerMobile(),
                            order.getBuyerGstin(),
                            order.getBuyerAddress());
                } else {
                    UserSnapshot user = buyers.get(order.getBuyerUserId());
                    if (user != null) {
                        String mobile = StringUtils.hasText(order.getBuyerMobile())
                                ? order.getBuyerMobile()
                                : user.mobile();
                        String name = StringUtils.hasText(order.getBuyerName())
                                ? order.getBuyerName()
                                : user.name();
                        String email = StringUtils.hasText(order.getBuyerEmail())
                                ? order.getBuyerEmail()
                                : user.email();
                        buyer = new OrderResponse.BuyerInfo(
                                name, email, mobile, order.getBuyerGstin(), order.getBuyerAddress());
                    }
                }
            }
            result.add(new OrderResponse(
                    order.getUuid(),
                    order.getOrderNumber(),
                    order.getStatus().name(),
                    order.getSource() == null ? WholesaleOrder.Source.ONLINE.name() : order.getSource().name(),
                    order.getBuyerNote(),
                    order.getSupplierNote(),
                    order.getSubtotal(),
                    nz(order.getDiscountAmount()),
                    order.getTaxableAmount() != null ? order.getTaxableAmount() : nz(order.getSubtotal()),
                    nz(order.getCgstAmount()),
                    nz(order.getSgstAmount()),
                    order.getGstPercent(),
                    order.getGrandTotal() != null ? order.getGrandTotal() : nz(order.getSubtotal()),
                    order.getCouponCode(),
                    order.getBuyerName(),
                    order.getBuyerEmail(),
                    order.getBuyerMobile(),
                    order.getBuyerGstin(),
                    order.getBuyerAddress(),
                    order.getAcceptedTotal(),
                    order.getCurrency(),
                    order.getPlacedAt(),
                    order.getAcceptedAt(),
                    order.getRejectedAt(),
                    order.getEstimatedDispatchAt(),
                    order.getPaymentConfirmationNote(),
                    order.getPaymentReceiptUrl(),
                    order.getPaymentSubmittedAt(),
                    logistics(order.getCourierName(), order.getCourierTrackingNumber(),
                            order.getCourierTrackingUrl(), order.getDispatchedAt()),
                    order.getReturnType(),
                    order.getReturnReason(),
                    logistics(order.getReturnCourierName(), order.getReturnTrackingNumber(),
                            order.getReturnTrackingUrl(), order.getReturnShippedAt()),
                    order.getProductCheckResult(),
                    order.getProductCheckNote(),
                    order.getProductCheckedAt(),
                    order.getRefundInitiatedAt(),
                    order.getRefundedAt(),
                    order.getRefundNote(),
                    refundBank(order, buyerView),
                    logistics(order.getExchangeCourierName(), order.getExchangeTrackingNumber(),
                            order.getExchangeTrackingUrl(), order.getExchangeDispatchedAt()),
                    com.catalogstudio.wholesale.crypto.BillAmountCrypto.pdfUrl(order, buyerView),
                    store == null ? null : store.getUuid(),
                    store == null ? null : store.getStoreName(),
                    items,
                    contact,
                    buyerView ? supplierBank(order, store) : null,
                    buyer,
                    timelines.getOrDefault(order.getId(), List.of())));
        }
        return result;
    }

    /** Statuses in which the buyer's refund bank details are relevant (return / cancel / exchange flow). */
    private static final Set<WholesaleOrder.Status> RETURN_FLOW = Set.of(
            WholesaleOrder.Status.RETURN_REQUESTED,
            WholesaleOrder.Status.RETURN_IN_TRANSIT,
            WholesaleOrder.Status.RETURN_RECEIVED,
            WholesaleOrder.Status.PRODUCT_CHECKING,
            WholesaleOrder.Status.REFUND_INITIATED,
            WholesaleOrder.Status.REFUNDED,
            WholesaleOrder.Status.EXCHANGE_REQUESTED,
            WholesaleOrder.Status.EXCHANGE_IN_TRANSIT,
            WholesaleOrder.Status.EXCHANGE_RECEIVED,
            WholesaleOrder.Status.EXCHANGE_CHECKING,
            WholesaleOrder.Status.EXCHANGE_ACCEPTED,
            WholesaleOrder.Status.EXCHANGE_READY_TO_SHIP,
            WholesaleOrder.Status.EXCHANGE_DISPATCHED);

    private static OrderLogisticsDto logistics(String courier, String tracking, String url, java.time.Instant at) {
        if (!StringUtils.hasText(courier) && !StringUtils.hasText(tracking)
                && !StringUtils.hasText(url) && at == null) {
            return null;
        }
        return new OrderLogisticsDto(courier, tracking, url, at);
    }

    /** Supplier bank for offline payment: buyer view only, once the order was accepted; account number masked. */
    private static BankDetailsDto supplierBank(WholesaleOrder order, WholesaleStore store) {
        if (store == null || !StringUtils.hasText(store.getBankAccountNumber())) {
            return null;
        }
        WholesaleOrder.Status status = order.getStatus();
        if (status == WholesaleOrder.Status.PLACED || status == WholesaleOrder.Status.REJECTED) {
            return null;
        }
        if (status == WholesaleOrder.Status.CANCELLED && order.getAcceptedAt() == null) {
            return null;
        }
        return new BankDetailsDto(
                store.getBankAccountName(),
                WholesaleOtpService.maskAccount(store.getBankAccountNumber()),
                store.getBankName(),
                store.getBankIfsc(),
                store.getBankBranch(),
                true);
    }

    /** Buyer refund bank: full details for the supplier, masked for the buyer, only inside the return flow. */
    private static BankDetailsDto refundBank(WholesaleOrder order, boolean buyerView) {
        if (!StringUtils.hasText(order.getReturnType())
                || !StringUtils.hasText(order.getBuyerRefundBankAccountNumber())
                || !RETURN_FLOW.contains(order.getStatus())) {
            return null;
        }
        return new BankDetailsDto(
                order.getBuyerRefundBankAccountName(),
                buyerView
                        ? WholesaleOtpService.maskAccount(order.getBuyerRefundBankAccountNumber())
                        : order.getBuyerRefundBankAccountNumber(),
                order.getBuyerRefundBankName(),
                order.getBuyerRefundBankIfsc(),
                order.getBuyerRefundBankBranch(),
                buyerView);
    }

    private static java.math.BigDecimal nz(java.math.BigDecimal value) {
        return value == null ? java.math.BigDecimal.ZERO : value;
    }
}
