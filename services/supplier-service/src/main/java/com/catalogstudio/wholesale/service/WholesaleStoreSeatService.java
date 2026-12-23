package com.catalogstudio.wholesale.service;

import com.catalogstudio.common.exception.ApiException;
import com.catalogstudio.supplier.client.UserDirectoryClient;
import com.catalogstudio.supplier.client.UserSnapshot;
import com.catalogstudio.wholesale.dto.AdminStoreSummaryResponse;
import com.catalogstudio.wholesale.dto.StoreMemberResponse;
import com.catalogstudio.wholesale.dto.StoreSeatQuotaResponse;
import com.catalogstudio.wholesale.dto.StoreSeatRequestCreate;
import com.catalogstudio.wholesale.dto.StoreSeatRequestResponse;
import com.catalogstudio.wholesale.entity.WholesaleStore;
import com.catalogstudio.wholesale.entity.WholesaleStoreMember;
import com.catalogstudio.wholesale.entity.WholesaleStoreSeatGrant;
import com.catalogstudio.wholesale.entity.WholesaleStoreSeatRequest;
import com.catalogstudio.wholesale.repository.WholesaleStoreMemberRepository;
import com.catalogstudio.wholesale.repository.WholesaleStoreRepository;
import com.catalogstudio.wholesale.repository.WholesaleStoreSeatGrantRepository;
import com.catalogstudio.wholesale.repository.WholesaleStoreSeatRequestRepository;
import com.catalogstudio.wholesale.security.StorePermission;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Service
@RequiredArgsConstructor
public class WholesaleStoreSeatService {

    public static final int DEFAULT_STAFF_SEATS = 3;
    private static final Set<WholesaleStoreMember.Status> COUNTED =
            EnumSet.of(WholesaleStoreMember.Status.INVITED, WholesaleStoreMember.Status.ACTIVE);
    private static final Set<WholesaleStoreSeatRequest.Status> OPEN = EnumSet.of(
            WholesaleStoreSeatRequest.Status.PENDING,
            WholesaleStoreSeatRequest.Status.CONTACTED,
            WholesaleStoreSeatRequest.Status.PAYMENT_SENT,
            WholesaleStoreSeatRequest.Status.PAID);

    private final StoreWorkspaceService workspaceService;
    private final WholesaleStoreRepository storeRepository;
    private final WholesaleStoreMemberRepository memberRepository;
    private final WholesaleStoreSeatRequestRepository requestRepository;
    private final WholesaleStoreSeatGrantRepository grantRepository;
    private final UserDirectoryClient userDirectoryClient;

    @Transactional
    public StoreSeatQuotaResponse quotaForOwner(Long actorUserId) {
        expireStalePaymentLinks();
        StoreWorkspace workspace = requireOwnerWorkspace(actorUserId, false);
        return quotaOf(workspace.store());
    }

    @Transactional
    public StoreSeatQuotaResponse quotaForOwnerUserId(Long ownerUserId) {
        expireStalePaymentLinks();
        WholesaleStore store = storeRepository.findByOwnerUserId(ownerUserId)
                .orElseThrow(() -> ApiException.notFound("Create your store first"));
        return quotaOf(store);
    }

    @Transactional
    public StoreSeatQuotaResponse grantPaidAddon(Long ownerUserId, int extraSeats, String orderId) {
        if (ownerUserId == null) {
            throw ApiException.badRequest("Store owner is required");
        }
        if (!StringUtils.hasText(orderId)) {
            throw ApiException.badRequest("Payment order id is required");
        }
        if (extraSeats < 1 || extraSeats > 50) {
            throw ApiException.badRequest("Extra seats must be between 1 and 50");
        }
        WholesaleStore store = storeRepository.findByOwnerUserId(ownerUserId)
                .orElseThrow(() -> ApiException.notFound("Store not found"));
        WholesaleStore locked = storeRepository.lockById(store.getId())
                .orElseThrow(() -> ApiException.notFound("Store not found"));
        if (grantRepository.existsByOrderId(orderId.trim())) {
            return quotaOf(locked);
        }
        int nextLimit = locked.getStaffSeatLimit() + extraSeats;
        if (nextLimit > 200) {
            throw ApiException.badRequest("Staff seat limit cannot go above 200.");
        }
        grantRepository.saveAndFlush(WholesaleStoreSeatGrant.builder()
                .orderId(orderId.trim())
                .storeId(locked.getId())
                .extraSeats(extraSeats)
                .build());
        locked.setStaffSeatLimit(nextLimit);
        storeRepository.save(locked);
        return quotaOf(locked);
    }

    @Transactional
    public void assertSeatAvailable(WholesaleStore store) {
        WholesaleStore locked = storeRepository.lockById(store.getId())
                .orElseThrow(() -> ApiException.notFound("Store not found"));
        long used = staffUsed(locked.getId());
        int limit = Math.max(locked.getStaffSeatLimit(), 1);
        if (used >= limit) {
            throw ApiException.conflict(
                    "This store already has " + limit + " staff users. Raise a request from Store team for extra users.");
        }
    }

    @Transactional
    public StoreSeatRequestResponse createRequest(Long actorUserId, StoreSeatRequestCreate body) {
        StoreWorkspace workspace = requireOwnerWorkspace(actorUserId, true);
        WholesaleStore store = storeRepository.lockById(workspace.store().getId())
                .orElseThrow(() -> ApiException.notFound("Store not found"));
        if (staffUsed(store.getId()) < Math.max(store.getStaffSeatLimit(), 1)) {
            throw ApiException.badRequest("This store still has staff seats available. Invite users first.");
        }
        expireStalePaymentLinks();
        requestRepository.findFirstByStoreIdAndStatusInOrderByCreatedAtDesc(store.getId(), OPEN)
                .ifPresent(open -> {
                    throw ApiException.conflict("An extra-seat request is already open for this store.");
                });
        WholesaleStoreSeatRequest request = requestRepository.save(WholesaleStoreSeatRequest.builder()
                .storeId(store.getId())
                .requestedBy(actorUserId)
                .extraSeats(body.extraSeats())
                .note(trimToNull(body.note()))
                .status(WholesaleStoreSeatRequest.Status.PENDING)
                .build());
        return toResponse(request, store);
    }

    @Transactional(readOnly = true)
    public List<StoreSeatRequestResponse> listOwnerRequests(Long actorUserId) {
        expireStalePaymentLinks();
        StoreWorkspace workspace = requireOwnerWorkspace(actorUserId, false);
        WholesaleStore store = workspace.store();
        return requestRepository.findByStoreIdOrderByCreatedAtDesc(store.getId()).stream()
                .map(request -> toResponse(request, store))
                .toList();
    }

    @Transactional(readOnly = true)
    public Page<AdminStoreSummaryResponse> listStores(String q, int page, int size) {
        PageRequest pageable = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 50));
        if (StringUtils.hasText(q) && q.trim().chars().allMatch(Character::isDigit)) {
            var found = storeRepository.findById(Long.parseLong(q.trim()));
            if (found.isPresent()) {
                return new org.springframework.data.domain.PageImpl<>(List.of(toAdminStore(found.get())), pageable, 1);
            }
        }
        return storeRepository.searchAdmin(StringUtils.hasText(q) ? q.trim() : null, pageable).map(this::toAdminStore);
    }

    @Transactional(readOnly = true)
    public AdminStoreSummaryResponse getStore(long storeNumber) {
        WholesaleStore store = storeRepository.findById(storeNumber)
                .orElseThrow(() -> ApiException.notFound("Store not found"));
        return toAdminStore(store);
    }

    @Transactional
    public AdminStoreSummaryResponse updateSeatLimit(long storeNumber, int staffSeatLimit, Long adminUserId) {
        if (staffSeatLimit < 1 || staffSeatLimit > 200) {
            throw ApiException.badRequest("Staff seat limit must be between 1 and 200.");
        }
        WholesaleStore store = storeRepository.lockById(storeNumber)
                .orElseThrow(() -> ApiException.notFound("Store not found"));
        long used = staffUsed(store.getId());
        if (staffSeatLimit < used) {
            throw ApiException.badRequest("Seat limit cannot be lower than the " + used + " staff users already on this store.");
        }
        store.setStaffSeatLimit(staffSeatLimit);
        storeRepository.save(store);
        return toAdminStore(store);
    }

    @Transactional(readOnly = true)
    public Page<StoreSeatRequestResponse> listAdminRequests(String status, int page, int size) {
        expireStalePaymentLinks();
        PageRequest pageable = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 50));
        Page<WholesaleStoreSeatRequest> rows;
        if (StringUtils.hasText(status)) {
            rows = requestRepository.findByStatus(parseStatus(status), pageable);
        } else {
            rows = requestRepository.findAllByOrderByCreatedAtDesc(pageable);
        }
        return rows.map(request -> toResponse(request, storeOf(request)));
    }

    @Transactional(readOnly = true)
    public StoreSeatRequestResponse getRequest(UUID requestId) {
        WholesaleStoreSeatRequest request = requestRepository.findByUuid(requestId)
                .orElseThrow(() -> ApiException.notFound("Seat request not found"));
        return toResponse(request, storeOf(request));
    }

    @Transactional
    public StoreSeatRequestResponse markContacted(UUID requestId, Long adminUserId, String adminNote) {
        WholesaleStoreSeatRequest request = requireOpen(requestId);
        if (request.getStatus() != WholesaleStoreSeatRequest.Status.PAYMENT_SENT
                && request.getStatus() != WholesaleStoreSeatRequest.Status.PAID) {
            request.setStatus(WholesaleStoreSeatRequest.Status.CONTACTED);
        }
        request.setContactedAt(Instant.now());
        request.setReviewedBy(adminUserId);
        if (StringUtils.hasText(adminNote)) {
            request.setAdminNote(adminNote.trim());
        }
        return toResponse(requestRepository.save(request), storeOf(request));
    }

    @Transactional
    public StoreSeatRequestResponse markPaid(UUID requestId, String orderId) {
        WholesaleStoreSeatRequest request = requestRepository.lockByUuid(requestId)
                .orElseThrow(() -> ApiException.notFound("Seat request not found"));
        if (request.getStatus() == WholesaleStoreSeatRequest.Status.FULFILLED
                || request.getStatus() == WholesaleStoreSeatRequest.Status.PAID) {
            return toResponse(request, storeOf(request));
        }
        if (request.getStatus() == WholesaleStoreSeatRequest.Status.REJECTED
                || request.getStatus() == WholesaleStoreSeatRequest.Status.EXPIRED) {
            throw ApiException.conflict("This seat request is closed and cannot be marked paid.");
        }
        request.setStatus(WholesaleStoreSeatRequest.Status.PAID);
        request.setPaidAt(Instant.now());
        if (StringUtils.hasText(orderId)) {
            request.setPaymentOrderId(orderId.trim());
        }
        return toResponse(requestRepository.save(request), storeOf(request));
    }

    @Transactional
    public StoreSeatRequestResponse markPaymentSent(
            UUID requestId, Long adminUserId, BigDecimal amountInr, String orderId, Instant expiresAt
    ) {
        WholesaleStoreSeatRequest request = requireOpen(requestId);
        if (request.getStatus() == WholesaleStoreSeatRequest.Status.PAID) {
            throw ApiException.badRequest("This seat request is already paid.");
        }
        request.setStatus(WholesaleStoreSeatRequest.Status.PAYMENT_SENT);
        request.setAmountInr(amountInr);
        request.setPaymentOrderId(orderId);
        request.setPaymentExpiresAt(expiresAt);
        request.setReviewedBy(adminUserId);
        return toResponse(requestRepository.save(request), storeOf(request));
    }

    @Transactional
    public StoreSeatRequestResponse reject(UUID requestId, Long adminUserId, String adminNote) {
        WholesaleStoreSeatRequest request = requireOpen(requestId);
        if (request.getStatus() == WholesaleStoreSeatRequest.Status.PAID) {
            throw ApiException.badRequest("A paid seat request cannot be rejected.");
        }
        request.setStatus(WholesaleStoreSeatRequest.Status.REJECTED);
        request.setReviewedBy(adminUserId);
        request.setAdminNote(trimToNull(adminNote));
        return toResponse(requestRepository.save(request), storeOf(request));
    }

    @Transactional
    public StoreSeatRequestResponse fulfillPaid(UUID requestId, String orderId) {
        WholesaleStoreSeatRequest request = requestRepository.lockByUuid(requestId)
                .orElseThrow(() -> ApiException.notFound("Seat request not found"));
        if (request.getStatus() == WholesaleStoreSeatRequest.Status.FULFILLED) {
            return toResponse(request, storeOf(request));
        }
        if (request.getStatus() == WholesaleStoreSeatRequest.Status.REJECTED
                || request.getStatus() == WholesaleStoreSeatRequest.Status.EXPIRED) {
            throw ApiException.conflict("This seat request is closed and cannot be fulfilled.");
        }
        if (request.getStatus() != WholesaleStoreSeatRequest.Status.PAID) {
            throw ApiException.badRequest("Apply extra seats only after payment is marked paid.");
        }
        WholesaleStore store = storeRepository.lockById(request.getStoreId())
                .orElseThrow(() -> ApiException.notFound("Store not found"));
        Instant now = Instant.now();
        String grantOrderId = StringUtils.hasText(orderId) ? orderId.trim() : request.getPaymentOrderId();
        if (!StringUtils.hasText(grantOrderId)) {
            throw ApiException.badRequest("Payment order id is required to apply extra seats");
        }
        if (!grantRepository.existsByOrderId(grantOrderId)) {
            int nextLimit = store.getStaffSeatLimit() + request.getExtraSeats();
            if (nextLimit > 200) {
                throw ApiException.badRequest("Staff seat limit cannot go above 200.");
            }
            grantRepository.saveAndFlush(WholesaleStoreSeatGrant.builder()
                    .orderId(grantOrderId)
                    .storeId(store.getId())
                    .extraSeats(request.getExtraSeats())
                    .build());
            store.setStaffSeatLimit(nextLimit);
            storeRepository.save(store);
        }
        request.setStatus(WholesaleStoreSeatRequest.Status.FULFILLED);
        request.setFulfilledAt(now);
        request.setPaymentOrderId(grantOrderId);
        if (request.getPaidAt() == null) {
            request.setPaidAt(now);
        }
        return toResponse(requestRepository.save(request), store);
    }

    @Transactional
    public int expireStalePaymentLinks() {
        Instant now = Instant.now();
        int expired = 0;
        for (WholesaleStoreSeatRequest row : requestRepository.findByStatusAndPaymentExpiresAtBefore(
                WholesaleStoreSeatRequest.Status.PAYMENT_SENT, now)) {
            WholesaleStoreSeatRequest locked = requestRepository.lockByUuid(row.getUuid()).orElse(null);
            if (locked == null
                    || locked.getStatus() != WholesaleStoreSeatRequest.Status.PAYMENT_SENT
                    || locked.getPaymentExpiresAt() == null
                    || !locked.getPaymentExpiresAt().isBefore(now)) {
                continue;
            }
            locked.setStatus(WholesaleStoreSeatRequest.Status.EXPIRED);
            requestRepository.save(locked);
            expired++;
        }
        return expired;
    }

    public long staffUsed(Long storeId) {
        return memberRepository.countByStoreIdAndRoleNotAndStatusIn(
                storeId, WholesaleStoreMember.Role.OWNER, COUNTED);
    }

    private StoreSeatQuotaResponse quotaOf(WholesaleStore store) {
        long used = staffUsed(store.getId());
        int limit = Math.max(store.getStaffSeatLimit(), 1);
        StoreSeatRequestResponse open = requestRepository
                .findFirstByStoreIdAndStatusInOrderByCreatedAtDesc(store.getId(), OPEN)
                .map(request -> toResponse(request, store))
                .orElse(null);
        return new StoreSeatQuotaResponse(
                store.getId(),
                store.getStoreName(),
                store.getEmail(),
                limit,
                used,
                (int) Math.max(limit - used, 0),
                open);
    }

    private AdminStoreSummaryResponse toAdminStore(WholesaleStore store) {
        List<WholesaleStoreMember> members = memberRepository.findByStoreIdOrderByCreatedAtAsc(store.getId());
        Map<Long, UserSnapshot> users = userDirectoryClient.findByIds(
                members.stream().map(WholesaleStoreMember::getUserId).distinct().toList());
        UserSnapshot owner = users.get(store.getOwnerUserId());
        if (owner == null) {
            owner = userDirectoryClient.findById(store.getOwnerUserId()).orElse(null);
        }
        List<StoreMemberResponse> userRows = members.stream()
                .map(member -> {
                    UserSnapshot user = users.get(member.getUserId());
                    return new StoreMemberResponse(
                            member.getUuid(),
                            member.getUserId(),
                            user == null ? null : user.email(),
                            user == null ? null : user.name(),
                            member.getRole().name(),
                            member.getStatus().name(),
                            member.getInvitedAt(),
                            member.getActivatedAt());
                })
                .toList();
        return new AdminStoreSummaryResponse(
                store.getId(),
                store.getUuid(),
                store.getStoreName(),
                store.getEmail(),
                store.getGstin(),
                store.getStatus().name(),
                store.getOwnerUserId(),
                owner == null ? null : owner.email(),
                owner == null ? null : owner.name(),
                store.getStaffSeatLimit(),
                staffUsed(store.getId()),
                userRows);
    }

    private StoreWorkspace requireOwnerWorkspace(Long actorUserId, boolean writable) {
        StoreWorkspace workspace = writable
                ? workspaceService.requireWritable(actorUserId, StorePermission.TEAM_MANAGE)
                : workspaceService.requireVisible(actorUserId, StorePermission.TEAM_MANAGE);
        if (!workspace.owner()) {
            throw ApiException.forbidden("Only the store owner can manage staff seats.");
        }
        return workspace;
    }

    private WholesaleStoreSeatRequest requireOpen(UUID requestId) {
        WholesaleStoreSeatRequest request = requestRepository.lockByUuid(requestId)
                .orElseThrow(() -> ApiException.notFound("Seat request not found"));
        if (!request.isOpen()) {
            throw ApiException.badRequest("This seat request is already closed.");
        }
        return request;
    }

    private WholesaleStore storeOf(WholesaleStoreSeatRequest request) {
        return storeRepository.findById(request.getStoreId())
                .orElseThrow(() -> ApiException.notFound("Store not found"));
    }

    private StoreSeatRequestResponse toResponse(WholesaleStoreSeatRequest request, WholesaleStore store) {
        String ownerEmail = userDirectoryClient.findById(store.getOwnerUserId())
                .map(UserSnapshot::email)
                .orElse(null);
        return new StoreSeatRequestResponse(
                request.getUuid(),
                store.getId(),
                store.getStoreName(),
                store.getEmail(),
                store.getOwnerUserId(),
                ownerEmail,
                request.getExtraSeats(),
                request.getNote(),
                request.getStatus().name(),
                request.getAdminNote(),
                request.getAmountInr(),
                request.getPaymentOrderId(),
                request.getPaymentExpiresAt(),
                request.getContactedAt(),
                request.getPaidAt(),
                request.getFulfilledAt(),
                request.getCreatedAt());
    }

    private static WholesaleStoreSeatRequest.Status parseStatus(String status) {
        try {
            return WholesaleStoreSeatRequest.Status.valueOf(status.trim().toUpperCase());
        } catch (Exception ex) {
            throw ApiException.badRequest("Unknown seat request status");
        }
    }

    private static String trimToNull(String value) {
        if (!StringUtils.hasText(value)) {
            return null;
        }
        return value.trim();
    }
}
