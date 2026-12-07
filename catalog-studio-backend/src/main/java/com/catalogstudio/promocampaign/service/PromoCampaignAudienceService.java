package com.catalogstudio.promocampaign.service;

import com.catalogstudio.common.exception.ApiException;
import com.catalogstudio.promocampaign.dto.AudiencePreviewRequest;
import com.catalogstudio.promocampaign.dto.AudiencePreviewResponse;
import com.catalogstudio.promocampaign.entity.PromoCampaignEnums.AudienceBand;
import com.catalogstudio.promocampaign.entity.PromoCampaignEnums.Channel;
import com.catalogstudio.promocampaign.entity.PromoCampaignRequest;
import com.catalogstudio.promocampaign.repository.PromoCampaignAudienceRepository;
import com.catalogstudio.promocampaign.repository.PromoCampaignAudienceRepository.Query;
import com.catalogstudio.security.SecurityUtils;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Set;
import java.util.Spliterators;
import java.util.stream.Stream;
import java.util.stream.StreamSupport;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class PromoCampaignAudienceService {

    private static final int MAX_PAGE_SIZE = 5_000;

    private final PromoCampaignAudienceRepository audienceRepository;

    @Transactional(readOnly = true)
    public AudiencePreviewResponse preview(AudiencePreviewRequest request) {
        List<Channel> channels = PromoCampaignQuoteService.parseChannels(request.channels());
        AudienceBand band = AudienceBand.fromCode(request.audienceBand());
        Query query = query(
                request.accountTypes(),
                request.registeredFrom(),
                request.registeredTo(),
                request.registrationSort(),
                request.states(),
                request.cities(),
                request.countries(),
                request.interestIds(),
                request.interestMatchMode(),
                channels,
                SecurityUtils.currentUserId());

        long eligible = audienceRepository.count(query);
        long cap = resolveCap(band, request.recipientLimit(), eligible);
        long uniqueCount = Math.min(eligible, cap);
        long requested = cap == Long.MAX_VALUE ? eligible : cap;
        long workspaceUsers = audienceRepository.countActiveWorkspaceUsers();
        Map<String, Long> exclusions = new LinkedHashMap<>();
        exclusions.put("filteredOut", Math.max(0, workspaceUsers - eligible));
        exclusions.put("recipientCap", Math.max(0, eligible - uniqueCount));

        return new AudiencePreviewResponse(
                requested,
                eligible,
                uniqueCount,
                exclusions,
                audienceRepository.countByInterest(query),
                request);
    }

    /**
     * Lazily resolves bounded pages. Missing consent rows are intentionally
     * treated as allowed for the current rollout; explicit OPTED_OUT rows are
     * always excluded for every selected channel.
     */
    public Stream<Long> resolveUserIds(
            PromoCampaignRequest request,
            Long excludeRequesterId,
            List<Channel> channels,
            int pageSize
    ) {
        Query query = query(
                csv(request.getAccountTypesCsv()),
                request.getRegisteredFrom(),
                request.getRegisteredTo(),
                request.getRegistrationSort(),
                csv(request.getStatesCsv()),
                csv(request.getCitiesCsv()),
                csv(request.getCountriesCsv()),
                longCsv(request.getInterestIdsCsv()),
                request.getInterestMatchMode(),
                channels == null ? List.of() : channels,
                excludeRequesterId);
        AudienceBand band = AudienceBand.fromCode(request.getAudienceBand());
        long cap = resolveCap(band, request.getRecipientLimit(), Long.MAX_VALUE);
        int boundedPageSize = Math.max(1, Math.min(pageSize, MAX_PAGE_SIZE));
        Iterator<Long> iterator = new PagedUserIdIterator(query, cap, boundedPageSize);
        return StreamSupport.stream(
                Spliterators.spliteratorUnknownSize(iterator, 0), false);
    }

    private Query query(
            List<String> accountTypes,
            java.time.Instant registeredFrom,
            java.time.Instant registeredTo,
            String registrationSort,
            List<String> states,
            List<String> cities,
            List<String> countries,
            List<Long> interestIds,
            String interestMatchMode,
            List<Channel> channels,
            Long excludeUserId
    ) {
        if (registeredFrom != null && registeredTo != null && registeredTo.isBefore(registeredFrom)) {
            throw ApiException.badRequest("registeredTo must not be before registeredFrom");
        }
        String sort = normalizedEnum(
                registrationSort, "NEWEST_FIRST", Set.of("NEWEST_FIRST", "OLDEST_FIRST"), "registrationSort");
        String matchMode = normalizedEnum(
                interestMatchMode, "OR", Set.of("OR", "AND"), "interestMatchMode");
        return new Query(
                roles(accountTypes),
                registeredFrom,
                registeredTo,
                sort,
                states == null ? List.of() : states,
                cities == null ? List.of() : cities,
                countries == null ? List.of() : countries,
                interestIds == null ? List.of() : interestIds,
                matchMode,
                channels.stream().map(Enum::name).toList(),
                excludeUserId);
    }

    private static List<String> roles(List<String> accountTypes) {
        if (accountTypes == null || accountTypes.isEmpty()) {
            return List.of("USER", "SELLER", "TEAM_MEMBER");
        }
        Set<String> roles = new LinkedHashSet<>();
        for (String raw : accountTypes) {
            String type = raw == null ? "" : raw.trim().toUpperCase(Locale.ROOT);
            switch (type) {
                case "", "ALL" -> {
                    roles.add("USER");
                    roles.add("SELLER");
                    roles.add("TEAM_MEMBER");
                }
                case "CUSTOMERS", "RETAILERS", "USER" -> roles.add("USER");
                case "SELLERS", "SUPPLIERS", "WHOLESALERS", "SELLER" -> roles.add("SELLER");
                case "TEAM_MEMBER" -> roles.add("TEAM_MEMBER");
                default -> throw ApiException.badRequest("Unknown account type: " + raw);
            }
        }
        return roles.isEmpty() ? List.of("USER", "SELLER", "TEAM_MEMBER") : List.copyOf(roles);
    }

    private static long resolveCap(AudienceBand band, Integer recipientLimit, long eligible) {
        if (recipientLimit != null && recipientLimit < 1) {
            throw ApiException.badRequest("recipientLimit must be positive");
        }
        long bandCap = switch (band) {
            case CUSTOM -> {
                if (recipientLimit == null) {
                    throw ApiException.badRequest("recipientLimit is required for CUSTOM audience");
                }
                yield recipientLimit;
            }
            case MAX -> Long.MAX_VALUE;
            default -> band.size();
        };
        return recipientLimit == null ? bandCap : Math.min(bandCap, recipientLimit.longValue());
    }

    private static String normalizedEnum(
            String raw, String fallback, Set<String> allowed, String field
    ) {
        String value = raw == null || raw.isBlank() ? fallback : raw.trim().toUpperCase(Locale.ROOT);
        if (!allowed.contains(value)) {
            throw ApiException.badRequest(field + " must be one of " + allowed);
        }
        return value;
    }

    private static List<String> csv(String raw) {
        if (raw == null || raw.isBlank()) {
            return List.of();
        }
        List<String> values = new ArrayList<>();
        for (String value : raw.split(",")) {
            if (!value.isBlank()) {
                values.add(value.trim());
            }
        }
        return values;
    }

    private static List<Long> longCsv(String raw) {
        List<Long> values = new ArrayList<>();
        for (String value : csv(raw)) {
            try {
                values.add(Long.valueOf(value));
            } catch (NumberFormatException ex) {
                throw ApiException.badRequest("Invalid interest id: " + value);
            }
        }
        return values;
    }

    private final class PagedUserIdIterator implements Iterator<Long> {
        private final Query query;
        private final long cap;
        private final int pageSize;
        private List<Long> page = List.of();
        private int index;
        private long offset;
        private long emitted;
        private boolean exhausted;

        private PagedUserIdIterator(Query query, long cap, int pageSize) {
            this.query = query;
            this.cap = cap;
            this.pageSize = pageSize;
        }

        @Override
        public boolean hasNext() {
            loadPage();
            return !exhausted && emitted < cap;
        }

        @Override
        public Long next() {
            if (!hasNext()) {
                throw new NoSuchElementException();
            }
            emitted++;
            return page.get(index++);
        }

        private void loadPage() {
            if (exhausted || emitted >= cap || index < page.size()) {
                return;
            }
            int limit = (int) Math.min(pageSize, cap - emitted);
            page = audienceRepository.findUserIds(query, offset, limit);
            index = 0;
            offset += page.size();
            exhausted = page.isEmpty();
        }
    }
}
