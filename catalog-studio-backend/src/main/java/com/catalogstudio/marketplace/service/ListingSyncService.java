package com.catalogstudio.marketplace.service;

import com.catalogstudio.common.exception.ApiException;
import com.catalogstudio.inventory.entity.InventoryLevel;
import com.catalogstudio.inventory.entity.ProductVariant;
import com.catalogstudio.inventory.repository.InventoryLevelRepository;
import com.catalogstudio.inventory.repository.ProductVariantRepository;
import com.catalogstudio.marketplace.client.AmazonSpApiClient;
import com.catalogstudio.marketplace.client.AmazonSpApiClient.ListingWriteRequest;
import com.catalogstudio.marketplace.client.AmazonSpApiClient.ListingWriteResult;
import com.catalogstudio.marketplace.client.FlipkartSellerApiClient;
import com.catalogstudio.marketplace.client.MyntraApiClient;
import com.catalogstudio.marketplace.entity.MarketplaceConnection;
import com.catalogstudio.marketplace.entity.MarketplaceListing;
import com.catalogstudio.marketplace.meesho.MeeshoPanelClient;
import com.catalogstudio.marketplace.meesho.MeeshoPanelSession;
import com.catalogstudio.marketplace.meesho.MeeshoStockUpdate;
import com.catalogstudio.marketplace.oms.OmsChannel;
import com.catalogstudio.marketplace.repository.MarketplaceConnectionRepository;
import com.catalogstudio.marketplace.repository.MarketplaceListingRepository;
import com.catalogstudio.product.entity.Product;
import com.catalogstudio.security.SecurityUtils;
import com.catalogstudio.user.repository.UserRepository;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

/** Create/update/delete marketplace listings from CS variants + push price/stock. */
@Service
@RequiredArgsConstructor
public class ListingSyncService {

    private final MarketplaceListingRepository listingRepository;
    private final MarketplaceConnectionRepository connectionRepository;
    private final ProductVariantRepository variantRepository;
    private final InventoryLevelRepository levelRepository;
    private final FlipkartSellerApiClient flipkartSellerApiClient;
    private final AmazonSpApiClient amazonSpApiClient;
    private final MyntraApiClient myntraApiClient;
    private final AmazonCredentialService amazonCredentialService;
    private final MeeshoPanelClient meeshoPanelClient;
    private final MeeshoCredentialService meeshoCredentialService;
    private final OmsAutoActionService autoActionService;
    private final UserRepository userRepository;

    @Transactional(readOnly = true)
    public List<Map<String, Object>> list() {
        return listingRepository.findAllForUser(SecurityUtils.currentUserId()).stream()
                .map(this::toMap)
                .toList();
    }

    @Transactional
    public Map<String, Object> syncVariantToChannel(UUID variantUuid, String channel, BigDecimal price) {
        return syncVariantToChannel(variantUuid, channel, price, null);
    }

    @Transactional
    public Map<String, Object> syncVariantToChannel(
            UUID variantUuid, String channel, BigDecimal price, String amazonProductType) {
        Long userId = SecurityUtils.currentUserId();
        OmsChannel ch = OmsChannel.valueOf(channel.trim().toUpperCase());
        if (ch == OmsChannel.MYNTRA && !myntraApiClient.isLiveForUser(userId)) {
            throw ApiException.badRequest(
                    "Myntra OMS is not live yet. Save Merchant ID + Secret Key under Marketplaces → Myntra and enable MYNTRA_OMS_ENABLED=true.");
        }
        ProductVariant variant = variantRepository.findByUuidAndUserId(variantUuid, userId)
                .orElseThrow(() -> ApiException.notFound("Variant not found"));

        MarketplaceConnection connection = connectionRepository.findByUserIdAndMarketplace(userId, ch.name())
                .orElseGet(() -> {
                    if (ch == OmsChannel.MEESHO) {
                        return meeshoCredentialService.ensureConnection(userId, userRepository);
                    }
                    if (ch == OmsChannel.AMAZON) {
                        return amazonCredentialService.requireConnection(userId, userRepository);
                    }
                    throw ApiException.badRequest("Connect/sync " + ch.name() + " OMS first");
                });

        InventoryLevel level = levelRepository.findByVariantId(variant.getId()).orElse(null);
        int stock = level == null ? 0 : Math.max(0, level.getOnHand() - level.getReserved());
        BigDecimal listingPrice = price != null ? price : variant.getPrice();
        Product product = variant.getProduct();
        String title = firstNonBlank(
                product == null ? null : product.getName(),
                variant.getSku());

        MarketplaceListing listing = listingRepository.findByVariantIdAndConnectionId(variant.getId(), connection.getId())
                .orElseGet(() -> MarketplaceListing.builder()
                        .variant(variant)
                        .connection(connection)
                        .build());
        listing.setExternalSku(variant.getSku());
        if (!StringUtils.hasText(listing.getExternalListingId())) {
            listing.setExternalListingId(variant.getSku());
        }
        listing.setOfferTitle(title);
        listing.setPrice(listingPrice);
        listing.setStockMirror(stock);
        listing.setStatus(stock <= 0 ? "PAUSED" : "LIVE");
        listing.setLastSyncedAt(Instant.now());
        listing.setLastError(null);

        try {
            if (ch == OmsChannel.AMAZON) {
                String productType = firstNonBlank(
                        amazonProductType,
                        product == null ? null : product.getProductType(),
                        "PRODUCT");
                Double priceVal = listingPrice == null ? null : listingPrice.doubleValue();
                ListingWriteResult upsert = amazonSpApiClient.upsertListing(
                        userId,
                        new ListingWriteRequest(
                                variant.getSku(),
                                title,
                                productType,
                                "new_new",
                                priceVal,
                                stock,
                                variant.getBarcode()));
                if (!upsert.ok()) {
                    // Existing ASINs often accept stock/price PATCH even when full PUT needs richer attrs.
                    ListingWriteResult patch = amazonSpApiClient.patchStockAndPrice(
                            amazonCredentialService.resolve(userId),
                            variant.getSku(),
                            stock,
                            priceVal);
                    if (!patch.ok()) {
                        listing.setStatus("ERROR");
                        listing.setLastError("Amazon upsert failed: " + upsert.message()
                                + " | patch: " + patch.message());
                    } else {
                        listing.setLastPushedStock(stock);
                        if (listingPrice != null) {
                            listing.setLastPushedPrice(listingPrice);
                        }
                        listing.setLastError("Upsert partial — stock/price patched. Full create needs Amazon product type + identifiers: "
                                + upsert.message());
                    }
                } else {
                    listing.setLastPushedStock(stock);
                    if (listingPrice != null) {
                        listing.setLastPushedPrice(listingPrice);
                    }
                }
            } else {
                List<MeeshoStockUpdate> updates = List.of(new MeeshoStockUpdate(variant.getSku(), stock));
                int pushed = switch (ch) {
                    case FLIPKART -> flipkartSellerApiClient.pushStock(updates);
                    case MEESHO -> {
                        MeeshoPanelSession session = meeshoCredentialService.requireSession(userId);
                        yield meeshoPanelClient.pushStock(session, updates);
                    }
                    case MYNTRA -> myntraApiClient.pushStock(userId, updates);
                    case AMAZON -> 0;
                };
                if (listingPrice != null) {
                    Map<String, Double> prices = Map.of(variant.getSku(), listingPrice.doubleValue());
                    autoActionService.syncPrices(userId, ch.name(), prices);
                    listing.setLastPushedPrice(listingPrice);
                }
                listing.setLastPushedStock(stock);
                if (pushed == 0) {
                    listing.setLastError("Stock push returned 0 — check channel credentials / listing SKU");
                    listing.setStatus("ERROR");
                }
            }
        } catch (Exception ex) {
            listing.setStatus("ERROR");
            listing.setLastError(ex.getMessage());
        }
        listingRepository.save(listing);
        return toMap(listing);
    }

    @Transactional
    public Map<String, Object> deleteListing(UUID listingUuid) {
        Long userId = SecurityUtils.currentUserId();
        MarketplaceListing listing = listingRepository.findByUuidAndVariant_Product_User_Id(listingUuid, userId)
                .orElseThrow(() -> ApiException.notFound("Listing not found"));
        String marketplace = listing.getConnection().getMarketplace();
        String sku = StringUtils.hasText(listing.getExternalSku())
                ? listing.getExternalSku()
                : listing.getVariant().getSku();

        if ("AMAZON".equalsIgnoreCase(marketplace)) {
            ListingWriteResult deleted = amazonSpApiClient.deleteListing(userId, sku);
            if (!deleted.ok()) {
                throw ApiException.badRequest("Amazon delete failed: " + deleted.message());
            }
        } else if ("MYNTRA".equalsIgnoreCase(marketplace)) {
            throw ApiException.badRequest("Myntra delete is not available until partner API credentials are live.");
        } else if ("MEESHO".equalsIgnoreCase(marketplace)) {
            // Meesho has no public delist API here — push qty 0 so the offer stops selling.
            try {
                MeeshoPanelSession session = meeshoCredentialService.requireSession(userId);
                meeshoPanelClient.pushStock(session, List.of(new MeeshoStockUpdate(sku, 0)));
                listing.setLastError(null);
            } catch (Exception ex) {
                listing.setLastError("Stopped locally; Meesho stock 0 push failed: " + ex.getMessage());
            }
        } else if ("FLIPKART".equalsIgnoreCase(marketplace)) {
            try {
                flipkartSellerApiClient.pushStock(List.of(new MeeshoStockUpdate(sku, 0)));
                listing.setLastError(null);
            } catch (Exception ex) {
                listing.setLastError("Stopped locally; Flipkart stock 0 push failed: " + ex.getMessage());
            }
        }
        listing.setStatus("DELETED");
        listing.setStockMirror(0);
        listing.setLastPushedStock(0);
        listing.setLastSyncedAt(Instant.now());
        listingRepository.save(listing);
        return toMap(listing);
    }

    private Map<String, Object> toMap(MarketplaceListing listing) {
        Map<String, Object> map = new HashMap<>();
        map.put("id", listing.getUuid());
        map.put("sku", listing.getExternalSku());
        map.put("externalListingId", listing.getExternalListingId());
        map.put("offerTitle", listing.getOfferTitle());
        map.put("marketplace", listing.getConnection().getMarketplace());
        map.put("price", listing.getPrice());
        map.put("stockMirror", listing.getStockMirror());
        map.put("lastPushedStock", listing.getLastPushedStock());
        map.put("status", listing.getStatus());
        map.put("lastSyncedAt", listing.getLastSyncedAt());
        map.put("lastError", listing.getLastError());
        return map;
    }

    private static String firstNonBlank(String... values) {
        if (values == null) {
            return null;
        }
        for (String value : values) {
            if (StringUtils.hasText(value)) {
                return value.trim();
            }
        }
        return null;
    }
}
