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
import java.time.Instant;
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
    private static final Set<String> SORT_MODES = Set.of(
            "NEWEST_FIRST", "OLDEST_FIRST", "ALL", "ASCENDING", "DESCENDING", "MID_FROM_DATE");

    private final PromoCampaignAudienceRepository audienceRepository;

    @Transactional(readOnly = true)
    public AudiencePreviewResponse preview(AudiencePreviewRequest request) {
        List<Channel> channels = PromoCampaignQuoteService.parseChannels(request.channels());
        AudienceBand band = AudienceBand.fromCode(request.audienceBand());
        Query preferredQuery = query(
                request.accountTypes(),
                request.registeredFrom(),
                request.registeredTo(),
                request.registrationSort(),
                request.midJoinDate(),
                request.states(),
                request.cities(),
                request.countries(),
                request.interestIds(),
                request.interestMatchMode(),
                channels,
                SecurityUtils.currentUserId());

        long preferredEligible = audienceRepository.count(preferredQuery);
        long cap = resolveCap(band, request.recipientLimit(), preferredEligible);
        long preferredMatched = Math.min(preferredEligible, cap);
        long shortfall = Math.max(0, (cap == Long.MAX_VALUE ? preferredEligible : cap) - preferredMatched);

        long randomFill = 0;
        if (shortfall > 0 && hasDatePreference(preferredQuery)) {
            Query fillQuery = preferredQuery.withoutDateWindow();
            long fillPool = audienceRepository.count(fillQuery);
            // Approximate: pool includes preferred users; usable top-up <= max(0, fillPool - preferredEligible)
            long usable = Math.max(0, fillPool - preferredEligible);
            randomFill = Math.min(shortfall, usable);
        } else if (shortfall > 0 && !hasDatePreference(preferredQuery)) {
            // No date window: preferred already covers the broader pool; nothing left to top up.
            randomFill = 0;
        }

        long uniqueCount = preferredMatched + randomFill;
        long requested = cap == Long.MAX_VALUE ? preferredEligible : cap;
        long workspaceUsers = audienceRepository.countActiveWorkspaceUsers();
        Map<String, Long> exclusions = new LinkedHashMap<>();
        exclusions.put("filteredOut", Math.max(0, workspaceUsers - preferredEligible));
        exclusions.put("recipientCap", Math.max(0, preferredEligible - preferredMatched));
        exclusions.put("randomFill", randomFill);

        String note;
        if (randomFill > 0) {
            note = "Matched " + preferredMatched + " from your date/order filters; "
                    + randomFill + " more will be filled randomly to reach " + uniqueCount + ". "
                    + "Each channel sends only when that contact exists (e.g. email without mobile still gets email).";
        } else if (preferredMatched < requested && requested != Long.MAX_VALUE) {
            note = "Only " + preferredMatched + " people match your filters (requested "
                    + requested + "). Campaign will send to everyone matched. "
                    + "Email / WhatsApp / SMS each send only when that contact is on file.";
        } else {
            note = "Audience ready: " + uniqueCount + " people will be targeted. "
                    + "Each selected channel sends independently when email or mobile is available.";
        }

        return new AudiencePreviewResponse(
                requested,
                preferredEligible,
                preferredMatched,
                randomFill,
                uniqueCount,
                exclusions,
                audienceRepository.countByInterest(preferredQuery),
                note,
                request);
    }

    /**
     * Lazily resolves bounded pages. Preferred filter first, then random top-up
     * when the date/order window cannot fill the selected audience band.
     */
    public Stream<Long> resolveUserIds(
            PromoCampaignRequest request,
            Long excludeRequesterId,
            List<Channel> channels,
            int pageSize
    ) {
        Query preferredQuery = query(
                csv(request.getAccountTypesCsv()),
                request.getRegisteredFrom(),
                request.getRegisteredTo(),
                request.getRegistrationSort(),
                request.getMidJoinDate(),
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
        Iterator<Long> iterator = new FilledUserIdIterator(preferredQuery, cap, boundedPageSize);
        return StreamSupport.stream(
                Spliterators.spliteratorUnknownSize(iterator, 0), false);
    }

    private Query query(
            List<String> accountTypes,
            Instant registeredFrom,
            Instant registeredTo,
            String registrationSort,
            Instant midJoinDate,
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
        String sort = normalizedEnum(registrationSort, "ASCENDING", SORT_MODES, "registrationSort");
        if ("MID_FROM_DATE".equals(sort) && midJoinDate == null) {
            throw ApiException.badRequest("midJoinDate is required when registrationSort is MID_FROM_DATE");
        }
        String matchMode = normalizedEnum(
                interestMatchMode, "OR", Set.of("OR", "AND"), "interestMatchMode");
        return new Query(
                roles(accountTypes),
                registeredFrom,
                registeredTo,
                sort,
                midJoinDate,
                states == null ? List.of() : states,
                cities == null ? List.of() : cities,
                countries == null ? List.of() : countries,
                interestIds == null ? List.of() : interestIds,
                matchMode,
                channels.stream().map(Enum::name).toList(),
                excludeUserId);
    }

    private static boolean hasDatePreference(Query query) {
        return query.registeredFrom() != null
                || query.registeredTo() != null
                || query.midJoinDate() != null
                || "MID_FROM_DATE".equalsIgnoreCase(query.registrationSort());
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

    private final class FilledUserIdIterator implements Iterator<Long> {
        private final Query preferredQuery;
        private final Query fillQuery;
        private final long cap;
        private final int pageSize;
        private final LinkedHashSet<Long> seen = new LinkedHashSet<>();
        private List<Long> page = List.of();
        private int index;
        private long preferredOffset;
        private long fillOffset;
        private boolean preferredExhausted;
        private boolean fillExhausted;
        private boolean filling;

        private FilledUserIdIterator(Query preferredQuery, long cap, int pageSize) {
            this.preferredQuery = preferredQuery;
            this.fillQuery = preferredQuery.withoutDateWindow();
            this.cap = cap;
            this.pageSize = pageSize;
            this.filling = false;
            this.preferredExhausted = false;
            this.fillExhausted = !hasDatePreference(preferredQuery);
        }

        @Override
        public boolean hasNext() {
            loadPage();
            return index < page.size() && seen.size() < cap;
        }

        @Override
        public Long next() {
            if (!hasNext()) {
                throw new NoSuchElementException();
            }
            Long id = page.get(index++);
            seen.add(id);
            return id;
        }

        private void loadPage() {
            if (seen.size() >= cap || index < page.size()) {
                return;
            }
            int need = (int) Math.min(pageSize, cap - seen.size());
            if (!filling && !preferredExhausted) {
                page = audienceRepository.findUserIds(preferredQuery, preferredOffset, need);
                preferredOffset += page.size();
                preferredExhausted = page.isEmpty();
                index = 0;
                if (!page.isEmpty()) {
                    return;
                }
            }
            filling = true;
            if (fillExhausted) {
                page = List.of();
                index = 0;
                return;
            }
            page = audienceRepository.findUserIdsExcluding(fillQuery, seen, fillOffset, need);
            fillOffset += page.size();
            fillExhausted = page.isEmpty();
            index = 0;
        }
    }
}
