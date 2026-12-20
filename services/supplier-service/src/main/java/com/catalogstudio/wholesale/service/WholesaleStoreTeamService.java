package com.catalogstudio.wholesale.service;

import com.catalogstudio.common.exception.ApiException;
import com.catalogstudio.supplier.client.StoreStaffInviteClient;
import com.catalogstudio.supplier.client.UserDirectoryClient;
import com.catalogstudio.supplier.client.UserSnapshot;
import com.catalogstudio.wholesale.dto.StoreMemberInviteRequest;
import com.catalogstudio.wholesale.dto.StoreMemberResponse;
import com.catalogstudio.wholesale.entity.WholesaleStore;
import com.catalogstudio.wholesale.entity.WholesaleStoreMember;
import com.catalogstudio.wholesale.repository.WholesaleStoreMemberRepository;
import com.catalogstudio.wholesale.security.StorePermission;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Service
@RequiredArgsConstructor
public class WholesaleStoreTeamService {

    private final StoreWorkspaceService workspaceService;
    private final WholesaleStoreMemberRepository memberRepository;
    private final StoreStaffInviteClient inviteClient;
    private final UserDirectoryClient userDirectoryClient;
    private final WholesaleStoreSeatService seatService;

    @Transactional(readOnly = true)
    public List<StoreMemberResponse> list(Long actorUserId) {
        StoreWorkspace workspace = workspaceService.requireVisible(actorUserId, StorePermission.TEAM_MANAGE);
        List<WholesaleStoreMember> members = memberRepository.findByStoreIdOrderByCreatedAtAsc(workspace.store().getId());
        Map<Long, UserSnapshot> users = userDirectoryClient.findByIds(
                members.stream().map(WholesaleStoreMember::getUserId).distinct().toList());
        return members.stream().map(m -> toResponse(m, users.get(m.getUserId()))).toList();
    }

    @Transactional
    public StoreMemberResponse invite(Long actorUserId, StoreMemberInviteRequest request) {
        StoreWorkspace workspace = workspaceService.requireWritable(actorUserId, StorePermission.TEAM_MANAGE);
        WholesaleStore store = workspace.store();
        WholesaleStoreMember.Role role = parseRole(request.role());
        if (role == WholesaleStoreMember.Role.OWNER) {
            throw ApiException.badRequest("Cannot invite another owner. Transfer ownership is not supported.");
        }
        String email = request.email().trim().toLowerCase(Locale.ROOT);
        seatService.assertSeatAvailable(store);
        UserSnapshot actor = userDirectoryClient.findById(actorUserId).orElse(null);
        StoreStaffInviteClient.InviteResult invited = inviteClient.invite(
                email,
                store.getStoreName(),
                role.name(),
                actor == null ? null : actor.name());

        if (invited.userId().equals(store.getOwnerUserId())) {
            throw ApiException.badRequest("The store owner is already a member.");
        }

        WholesaleStoreMember existing = memberRepository.findByStoreIdAndUserId(store.getId(), invited.userId())
                .orElse(null);
        if (existing != null) {
            if (existing.getStatus() != WholesaleStoreMember.Status.DISABLED) {
                throw ApiException.conflict("This user is already on the store team.");
            }
            seatService.assertSeatAvailable(store);
            existing.setRole(role);
            existing.setStatus(WholesaleStoreMember.Status.INVITED);
            existing.setInvitedBy(actorUserId);
            existing.setInvitedAt(Instant.now());
            existing.setDisabledAt(null);
            existing.setActivatedAt(null);
            existing = memberRepository.save(existing);
            return toResponse(existing, new UserSnapshot(
                    invited.userId(), invited.name(), invited.email(), null, "TEAM_MEMBER", true));
        }

        seatService.assertSeatAvailable(store);
        WholesaleStoreMember member = memberRepository.save(WholesaleStoreMember.builder()
                .storeId(store.getId())
                .userId(invited.userId())
                .role(role)
                .status(WholesaleStoreMember.Status.INVITED)
                .invitedBy(actorUserId)
                .build());
        return toResponse(member, new UserSnapshot(
                invited.userId(), invited.name(), invited.email(), null, "TEAM_MEMBER", true));
    }

    @Transactional
    public StoreMemberResponse updateRole(Long actorUserId, UUID memberId, String role) {
        StoreWorkspace workspace = workspaceService.requireWritable(actorUserId, StorePermission.TEAM_MANAGE);
        WholesaleStoreMember member = memberRepository.findByUuid(memberId)
                .filter(m -> m.getStoreId().equals(workspace.store().getId()))
                .orElseThrow(() -> ApiException.notFound("Team member not found"));
        if (member.getRole() == WholesaleStoreMember.Role.OWNER
                || member.getUserId().equals(workspace.store().getOwnerUserId())) {
            throw ApiException.forbidden("Cannot change the store owner role.");
        }
        WholesaleStoreMember.Role next = parseRole(role);
        if (next == WholesaleStoreMember.Role.OWNER) {
            throw ApiException.badRequest("Cannot promote a member to OWNER.");
        }
        member.setRole(next);
        if (member.getStatus() == WholesaleStoreMember.Status.DISABLED) {
            member.setStatus(WholesaleStoreMember.Status.INVITED);
            member.setDisabledAt(null);
        }
        member = memberRepository.save(member);
        return toResponse(member, userDirectoryClient.findById(member.getUserId()).orElse(null));
    }

    @Transactional
    public void remove(Long actorUserId, UUID memberId) {
        StoreWorkspace workspace = workspaceService.requireWritable(actorUserId, StorePermission.TEAM_MANAGE);
        WholesaleStoreMember member = memberRepository.findByUuid(memberId)
                .filter(m -> m.getStoreId().equals(workspace.store().getId()))
                .orElseThrow(() -> ApiException.notFound("Team member not found"));
        if (member.getRole() == WholesaleStoreMember.Role.OWNER
                || member.getUserId().equals(workspace.store().getOwnerUserId())) {
            throw ApiException.forbidden("Cannot remove the store owner.");
        }
        if (member.getUserId().equals(actorUserId)) {
            throw ApiException.badRequest("You cannot remove yourself. Ask another owner/manager.");
        }
        member.setStatus(WholesaleStoreMember.Status.DISABLED);
        member.setDisabledAt(Instant.now());
        memberRepository.save(member);
    }

    /** Marks invited membership ACTIVE after the staff user successfully signs in. */
    @Transactional
    public void activateOnLogin(Long userId) {
        for (WholesaleStoreMember member : memberRepository.findUsableByUserId(userId)) {
            if (member.getStatus() == WholesaleStoreMember.Status.INVITED) {
                member.setStatus(WholesaleStoreMember.Status.ACTIVE);
                member.setActivatedAt(Instant.now());
                memberRepository.save(member);
            }
        }
    }

    private WholesaleStoreMember.Role parseRole(String role) {
        if (!StringUtils.hasText(role)) {
            throw ApiException.badRequest("Role is required");
        }
        try {
            return WholesaleStoreMember.Role.valueOf(role.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            throw ApiException.badRequest("Role must be MANAGER, BILLING, or INVENTORY");
        }
    }

    private StoreMemberResponse toResponse(WholesaleStoreMember member, UserSnapshot user) {
        return new StoreMemberResponse(
                member.getUuid(),
                member.getUserId(),
                user == null ? null : user.email(),
                user == null ? null : user.name(),
                member.getRole().name(),
                member.getStatus().name(),
                member.getInvitedAt(),
                member.getActivatedAt());
    }
}
