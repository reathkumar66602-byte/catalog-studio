package com.catalogstudio.wholesale.service;

import com.catalogstudio.common.exception.ApiException;
import com.catalogstudio.supplier.client.PlatformCouponClient;
import com.catalogstudio.supplier.client.PlatformCouponClient.RewardCouponDiscount;
import com.catalogstudio.wholesale.dto.AdminStoreCouponResponse;
import com.catalogstudio.wholesale.dto.CouponCreateRequest;
import com.catalogstudio.wholesale.dto.CouponResponse;
import com.catalogstudio.wholesale.dto.CouponUpdateRequest;
import com.catalogstudio.wholesale.dto.PublicStoreDiscountResponse;
import com.catalogstudio.wholesale.entity.WholesaleCoupon;
import com.catalogstudio.wholesale.entity.WholesaleCouponRedemption;
import com.catalogstudio.wholesale.entity.WholesaleStore;
import com.catalogstudio.wholesale.repository.WholesaleCouponRedemptionRepository;
import com.catalogstudio.wholesale.repository.WholesaleCouponRepository;
import com.catalogstudio.wholesale.repository.WholesaleStoreRepository;
import com.catalogstudio.wholesale.security.StorePermission;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Service
@RequiredArgsConstructor
public class WholesaleCouponService {

    public static final String STATUS_PENDING = "PENDING_APPROVAL";
    public static final String STATUS_APPROVED = "APPROVED";
    public static final String STATUS_REJECTED = "REJECTED";

    private static final RoundingMode MONEY = RoundingMode.HALF_UP;

    private final WholesaleAccessService accessService;
    private final StoreWorkspaceService workspaceService;
    private final WholesaleStoreRepository storeRepository;
    private final WholesaleCouponRepository couponRepository;
    private final WholesaleCouponRedemptionRepository redemptionRepository;
    private final PlatformCouponClient platformCouponClient;

    // --- supplier CRUD --------------------------------------------------------------------

    @Transactional(readOnly = true)
    public List<CouponResponse> list(Long supplierUserId) {
        WholesaleStore store = requireOwnStore(supplierUserId);
        return couponRepository.findByStoreIdOrderByCreatedAtDesc(store.getId()).stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional
    public CouponResponse create(Long supplierUserId, CouponCreateRequest request) {
        WholesaleStore store = requireWritableOwnStore(supplierUserId);
        String code = normalizeCode(request.code());
        if (couponRepository.existsByStoreIdAndCodeIgnoreCase(store.getId(), code)) {
            throw ApiException.conflict("A coupon with this code already exists");
        }
        String type = normalizeType(request.discountType());
        validateDiscount(type, request.discountValue(), request.maxDiscount());
        validateWindow(request.startsAt(), request.endsAt());

        WholesaleCoupon coupon = WholesaleCoupon.builder()
                .storeId(store.getId())
                .code(code)
                .discountType(type)
                .discountValue(money(request.discountValue()))
                .minOrder(request.minOrder() == null ? BigDecimal.ZERO.setScale(2, MONEY) : money(request.minOrder()))
                .maxDiscount(request.maxDiscount() == null ? null : money(request.maxDiscount()))
                .startsAt(request.startsAt())
                .endsAt(request.endsAt())
                .usageLimit(request.usageLimit())
                .active(request.active() == null || request.active())
                .oneTimePerBuyer(true)
                .approvalStatus(STATUS_PENDING)
                .build();
        try {
            coupon = couponRepository.saveAndFlush(coupon);
        } catch (DataIntegrityViolationException ex) {
            throw ApiException.conflict("A coupon with this code already exists");
        }
        return toResponse(coupon);
    }

    @Transactional
    public CouponResponse update(Long supplierUserId, UUID couponId, CouponUpdateRequest request) {
        WholesaleStore store = requireWritableOwnStore(supplierUserId);
        WholesaleCoupon coupon = couponRepository.findByStoreIdAndUuid(store.getId(), couponId)
                .orElseThrow(() -> ApiException.notFound("Coupon not found"));

        boolean coreOfferChanged = false;
        if (StringUtils.hasText(request.code())) {
            String code = normalizeCode(request.code());
            Long couponPk = coupon.getId();
            couponRepository.findByStoreIdAndCodeIgnoreCase(store.getId(), code)
                    .filter(existing -> !existing.getId().equals(couponPk))
                    .ifPresent(existing -> {
                        throw ApiException.conflict("A coupon with this code already exists");
                    });
            if (!code.equalsIgnoreCase(coupon.getCode())) {
                coreOfferChanged = true;
            }
            coupon.setCode(code);
        }
        if (StringUtils.hasText(request.discountType())) {
            String nextType = normalizeType(request.discountType());
            if (!nextType.equalsIgnoreCase(coupon.getDiscountType())) {
                coreOfferChanged = true;
            }
            coupon.setDiscountType(nextType);
        }
        if (request.discountValue() != null) {
            BigDecimal nextVal = money(request.discountValue());
            if (coupon.getDiscountValue() == null || nextVal.compareTo(coupon.getDiscountValue()) != 0) {
                coreOfferChanged = true;
            }
            coupon.setDiscountValue(nextVal);
        }
        if (request.minOrder() != null) {
            coupon.setMinOrder(money(request.minOrder()));
        }
        if (request.maxDiscount() != null) {
            coupon.setMaxDiscount(money(request.maxDiscount()));
        }
        if (request.startsAt() != null) {
            coupon.setStartsAt(request.startsAt());
        }
        if (request.endsAt() != null) {
            coupon.setEndsAt(request.endsAt());
        }
        if (request.usageLimit() != null) {
            coupon.setUsageLimit(request.usageLimit());
        }
        if (request.active() != null) {
            coupon.setActive(request.active());
        }
        if (coreOfferChanged) {
            coupon.setApprovalStatus(STATUS_PENDING);
            coupon.setRejectionReason(null);
            coupon.setReviewedAt(null);
            coupon.setReviewedByUserId(null);
        }
        validateDiscount(coupon.getDiscountType(), coupon.getDiscountValue(), coupon.getMaxDiscount());
        validateWindow(coupon.getStartsAt(), coupon.getEndsAt());
        try {
            coupon = couponRepository.saveAndFlush(coupon);
        } catch (DataIntegrityViolationException ex) {
            throw ApiException.conflict("A coupon with this code already exists");
        }
        return toResponse(coupon);
    }

    @Transactional
    public void delete(Long supplierUserId, UUID couponId) {
        WholesaleStore store = requireWritableOwnStore(supplierUserId);
        WholesaleCoupon coupon = couponRepository.findByStoreIdAndUuid(store.getId(), couponId)
                .orElseThrow(() -> ApiException.notFound("Coupon not found"));
        deleteOrDeactivate(coupon);
    }

    // --- admin approval workflow ----------------------------------------------------------

    @Transactional(readOnly = true)
    public List<AdminStoreCouponResponse> listForAdmin(String status) {
        List<WholesaleCoupon> coupons = StringUtils.hasText(status)
                ? couponRepository.findByApprovalStatusOrderByCreatedAtDesc(status.trim().toUpperCase(Locale.ROOT))
                : couponRepository.findAllByOrderByCreatedAtDesc();
        Map<Long, WholesaleStore> stores = loadStores(coupons);
        return coupons.stream().map(c -> toAdminResponse(c, stores.get(c.getStoreId()))).toList();
    }

    @Transactional
    public AdminStoreCouponResponse approve(UUID couponId, Long adminUserId) {
        WholesaleCoupon coupon = couponRepository.findByUuid(couponId)
                .orElseThrow(() -> ApiException.notFound("Coupon not found"));
        coupon.setApprovalStatus(STATUS_APPROVED);
        coupon.setActive(true);
        coupon.setRejectionReason(null);
        coupon.setReviewedByUserId(adminUserId);
        coupon.setReviewedAt(Instant.now());
        coupon = couponRepository.saveAndFlush(coupon);
        WholesaleStore store = storeRepository.findById(coupon.getStoreId()).orElse(null);
        return toAdminResponse(coupon, store);
    }

    @Transactional
    public AdminStoreCouponResponse reject(UUID couponId, Long adminUserId, String reason) {
        WholesaleCoupon coupon = couponRepository.findByUuid(couponId)
                .orElseThrow(() -> ApiException.notFound("Coupon not found"));
        coupon.setApprovalStatus(STATUS_REJECTED);
        coupon.setActive(false);
        coupon.setRejectionReason(StringUtils.hasText(reason) ? reason.trim() : "Rejected by admin");
        coupon.setReviewedByUserId(adminUserId);
        coupon.setReviewedAt(Instant.now());
        coupon = couponRepository.saveAndFlush(coupon);
        WholesaleStore store = storeRepository.findById(coupon.getStoreId()).orElse(null);
        return toAdminResponse(coupon, store);
    }

    @Transactional
    public void adminDelete(UUID couponId) {
        WholesaleCoupon coupon = couponRepository.findByUuid(couponId)
                .orElseThrow(() -> ApiException.notFound("Coupon not found"));
        deleteOrDeactivate(coupon);
    }

    // --- public & store active discounts --------------------------------------------------

    @Transactional(readOnly = true)
    public List<PublicStoreDiscountResponse> listPublicRunningDiscounts(Long storeIdOrNull) {
        List<WholesaleCoupon> approved = storeIdOrNull != null
                ? couponRepository.findByStoreIdAndApprovalStatusAndActiveTrueOrderByCreatedAtDesc(
                        storeIdOrNull, STATUS_APPROVED)
                : couponRepository.findByApprovalStatusAndActiveTrueOrderByCreatedAtDesc(STATUS_APPROVED);
        Instant now = Instant.now();
        List<WholesaleCoupon> live = approved.stream()
                .filter(c -> isCurrentlyLive(c, now))
                .toList();
        Map<Long, WholesaleStore> stores = loadStores(live);
        return live.stream()
                .filter(c -> stores.containsKey(c.getStoreId()))
                .map(c -> {
                    WholesaleStore store = stores.get(c.getStoreId());
                    return new PublicStoreDiscountResponse(
                            c.getUuid(),
                            store.getUuid(),
                            store.getStoreName(),
                            store.getSlug(),
                            c.getCode(),
                            c.getDiscountType(),
                            c.getDiscountValue(),
                            c.getMinOrder(),
                            c.getMaxDiscount(),
                            c.isOneTimePerBuyer(),
                            c.getEndsAt()
                    );
                })
                .toList();
    }

    // --- apply / redeem (supports Approved Supplier Store Coupons + Platform 1-time Referral Coupons) ---

    @Transactional
    public AppliedCoupon apply(Long storeId, Long buyerUserId, String rawCode, BigDecimal subtotal, boolean lock) {
        if (!StringUtils.hasText(rawCode)) {
            return AppliedCoupon.none();
        }
        if (!platformCouponClient.fetchConfig().checkoutCouponsEnabled()) {
            throw ApiException.badRequest("Coupons are currently disabled");
        }
        String code = normalizeCode(rawCode);
        WholesaleCoupon coupon = (lock
                ? couponRepository.lockByStoreIdAndCode(storeId, code)
                : couponRepository.findByStoreIdAndCodeIgnoreCase(storeId, code))
                .orElse(null);

        if (coupon != null) {
            assertUsable(coupon, buyerUserId, subtotal);
            BigDecimal discount = calculateDiscount(coupon, subtotal);
            if (discount.signum() <= 0) {
                throw ApiException.badRequest("This coupon does not apply to the current order");
            }
            return AppliedCoupon.store(coupon, coupon.getCode(), discount);
        }

        // Fall back to user's 1-time platform referral reward coupon
        RewardCouponDiscount reward = platformCouponClient.previewRewardCoupon(buyerUserId, code, subtotal, null);
        BigDecimal discount = money(reward.discountAmount());
        if (discount.signum() <= 0) {
            throw ApiException.badRequest("This coupon does not apply to the current order");
        }
        return AppliedCoupon.platformReward(reward.code(), discount);
    }

    @Transactional
    public void redeem(AppliedCoupon applied, Long buyerUserId, Long orderId, String orderNumber, BigDecimal subtotal) {
        if (applied == null || !applied.present()) {
            return;
        }
        if (applied.platformReward()) {
            RewardCouponDiscount redeemed = platformCouponClient.redeemRewardCoupon(
                    buyerUserId, applied.code(), subtotal, orderNumber);
            redemptionRepository.saveAndFlush(WholesaleCouponRedemption.builder()
                    .orderId(orderId)
                    .couponId(null)
                    .buyerUserId(buyerUserId)
                    .couponSource("PLATFORM_REFERRAL")
                    .couponCode(redeemed.code())
                    .discountAmount(money(redeemed.discountAmount()))
                    .build());
            return;
        }
        WholesaleCoupon coupon = applied.coupon();
        coupon.setUsedCount(coupon.getUsedCount() + 1);
        couponRepository.saveAndFlush(coupon);
        redemptionRepository.saveAndFlush(WholesaleCouponRedemption.builder()
                .orderId(orderId)
                .couponId(coupon.getId())
                .buyerUserId(buyerUserId)
                .couponSource("SUPPLIER_STORE")
                .couponCode(coupon.getCode())
                .discountAmount(money(applied.discountAmount()))
                .build());
    }

    public BigDecimal calculateDiscount(WholesaleCoupon coupon, BigDecimal subtotal) {
        BigDecimal base = money(subtotal);
        BigDecimal discount;
        if ("FIXED".equals(coupon.getDiscountType())) {
            discount = money(coupon.getDiscountValue());
        } else {
            discount = base.multiply(money(coupon.getDiscountValue()))
                    .divide(BigDecimal.valueOf(100), 2, MONEY);
        }
        if (coupon.getMaxDiscount() != null) {
            discount = discount.min(money(coupon.getMaxDiscount()));
        }
        return discount.min(base).max(BigDecimal.ZERO.setScale(2, MONEY));
    }

    private void assertUsable(WholesaleCoupon coupon, Long buyerUserId, BigDecimal subtotal) {
        if (!STATUS_APPROVED.equalsIgnoreCase(coupon.getApprovalStatus())) {
            throw ApiException.badRequest("This coupon is pending admin approval and cannot be used yet");
        }
        if (!coupon.isActive()) {
            throw ApiException.badRequest("This coupon is no longer active");
        }
        Instant now = Instant.now();
        if (coupon.getStartsAt() != null && now.isBefore(coupon.getStartsAt())) {
            throw ApiException.badRequest("This coupon is not active yet");
        }
        if (coupon.getEndsAt() != null && now.isAfter(coupon.getEndsAt())) {
            throw ApiException.badRequest("This coupon has expired");
        }
        if (coupon.getUsageLimit() != null && coupon.getUsedCount() >= coupon.getUsageLimit()) {
            throw ApiException.badRequest("This coupon has reached its usage limit");
        }
        if (coupon.isOneTimePerBuyer() && buyerUserId != null
                && redemptionRepository.existsByCouponIdAndBuyerUserId(coupon.getId(), buyerUserId)) {
            throw ApiException.badRequest("You have already used this coupon once");
        }
        BigDecimal minOrder = coupon.getMinOrder() == null ? BigDecimal.ZERO : coupon.getMinOrder();
        if (money(subtotal).compareTo(money(minOrder)) < 0) {
            throw ApiException.badRequest("Order must be at least ₹" + money(minOrder) + " to use this coupon");
        }
    }

    private boolean isCurrentlyLive(WholesaleCoupon c, Instant now) {
        if (!c.isActive() || !STATUS_APPROVED.equalsIgnoreCase(c.getApprovalStatus())) {
            return false;
        }
        if (c.getStartsAt() != null && now.isBefore(c.getStartsAt())) {
            return false;
        }
        if (c.getEndsAt() != null && now.isAfter(c.getEndsAt())) {
            return false;
        }
        return c.getUsageLimit() == null || c.getUsedCount() < c.getUsageLimit();
    }

    private void deleteOrDeactivate(WholesaleCoupon coupon) {
        if (coupon.getUsedCount() == 0 && !redemptionRepository.existsByCouponId(coupon.getId())) {
            couponRepository.delete(coupon);
        } else {
            coupon.setActive(false);
            couponRepository.save(coupon);
        }
    }

    private Map<Long, WholesaleStore> loadStores(List<WholesaleCoupon> coupons) {
        List<Long> storeIds = coupons.stream().map(WholesaleCoupon::getStoreId).distinct().toList();
        return storeRepository.findAllById(storeIds).stream()
                .collect(Collectors.toMap(WholesaleStore::getId, Function.identity()));
    }

    private WholesaleStore requireOwnStore(Long userId) {
        return workspaceService.requireVisibleStore(userId, StorePermission.COUPON_MANAGE);
    }

    private WholesaleStore requireWritableOwnStore(Long userId) {
        return workspaceService.requireWritableStore(userId, StorePermission.COUPON_MANAGE);
    }

    private CouponResponse toResponse(WholesaleCoupon coupon) {
        return new CouponResponse(
                coupon.getUuid(),
                coupon.getCode(),
                coupon.getDiscountType(),
                coupon.getDiscountValue(),
                coupon.getMinOrder(),
                coupon.getMaxDiscount(),
                coupon.getStartsAt(),
                coupon.getEndsAt(),
                coupon.getUsageLimit(),
                coupon.getUsedCount(),
                coupon.isActive(),
                coupon.isOneTimePerBuyer(),
                coupon.getApprovalStatus(),
                coupon.getRejectionReason(),
                coupon.getReviewedAt(),
                coupon.getCreatedAt(),
                coupon.getUpdatedAt());
    }

    private AdminStoreCouponResponse toAdminResponse(WholesaleCoupon coupon, WholesaleStore store) {
        return new AdminStoreCouponResponse(
                coupon.getUuid(),
                store == null ? null : store.getUuid(),
                store == null ? "Unknown Store" : store.getStoreName(),
                store == null ? null : store.getSlug(),
                coupon.getCode(),
                coupon.getDiscountType(),
                coupon.getDiscountValue(),
                coupon.getMinOrder(),
                coupon.getMaxDiscount(),
                coupon.getUsageLimit(),
                coupon.getUsedCount(),
                coupon.isActive(),
                coupon.isOneTimePerBuyer(),
                coupon.getApprovalStatus(),
                coupon.getRejectionReason(),
                coupon.getReviewedAt(),
                coupon.getStartsAt(),
                coupon.getEndsAt(),
                coupon.getCreatedAt());
    }

    private static String normalizeCode(String code) {
        if (!StringUtils.hasText(code)) {
            throw ApiException.badRequest("Coupon code is required");
        }
        return code.trim().toUpperCase(Locale.ROOT);
    }

    private static String normalizeType(String type) {
        String value = type == null ? "" : type.trim().toUpperCase(Locale.ROOT);
        if (!"PERCENT".equals(value) && !"FIXED".equals(value)) {
            throw ApiException.badRequest("Discount type must be PERCENT or FIXED");
        }
        return value;
    }

    private static void validateDiscount(String type, BigDecimal value, BigDecimal maxDiscount) {
        if (value == null || value.signum() <= 0) {
            throw ApiException.badRequest("Discount value must be greater than 0");
        }
        if ("PERCENT".equals(type) && value.compareTo(BigDecimal.valueOf(100)) > 0) {
            throw ApiException.badRequest("Percent discount cannot exceed 100");
        }
        if (maxDiscount != null && maxDiscount.signum() < 0) {
            throw ApiException.badRequest("Max discount cannot be negative");
        }
    }

    private static void validateWindow(Instant startsAt, Instant endsAt) {
        if (startsAt != null && endsAt != null && endsAt.isBefore(startsAt)) {
            throw ApiException.badRequest("Coupon end date must be after the start date");
        }
    }

    private static BigDecimal money(BigDecimal value) {
        if (value == null) {
            return BigDecimal.ZERO.setScale(2, MONEY);
        }
        return value.setScale(2, MONEY);
    }

    public record AppliedCoupon(
            WholesaleCoupon coupon,
            String code,
            BigDecimal discountAmount,
            boolean platformReward
    ) {
        public static AppliedCoupon none() {
            return new AppliedCoupon(null, null, BigDecimal.ZERO.setScale(2, MONEY), false);
        }

        public static AppliedCoupon store(WholesaleCoupon coupon, String code, BigDecimal discountAmount) {
            return new AppliedCoupon(coupon, code, discountAmount, false);
        }

        public static AppliedCoupon platformReward(String code, BigDecimal discountAmount) {
            return new AppliedCoupon(null, code, discountAmount, true);
        }

        public boolean present() {
            return coupon != null || platformReward;
        }
    }
}
