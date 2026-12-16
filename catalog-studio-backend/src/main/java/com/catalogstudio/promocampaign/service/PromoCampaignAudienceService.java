package com.catalogstudio.promocampaign.service;

import com.catalogstudio.common.exception.ApiException;
import com.catalogstudio.promocampaign.dto.AudiencePreviewRequest;
import com.catalogstudio.promocampaign.dto.AudiencePreviewResponse;
import com.catalogstudio.promocampaign.dto.AudienceUserSearchResponse;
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
import java.util.Objects;
import java.util.Set;
import java.util.Spliterators;
import java.util.UUID;
import java.util.stream.Stream;
import java.util.stream.StreamSupport;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
@Service
@RequiredArgsConstructor
public class PromoCampaignAudienceService {

    private static final int MAX_PAGE_SIZE = 5_000;
    public static final int MAX_SELECTED_RECIPIENTS = 2_000;
    private static final Set<String> SORT_MODES = Set.of(
            "NEWEST_FIRST", "OLDEST_FIRST", "ALL", "ASCENDING", "DESCENDING", "MID_FROM_DATE");

    private final PromoCampaignAudienceRepository audienceRepository;

    @Transactional(readOnly = true)
    public AudiencePreviewResponse preview(AudiencePreviewRequest request) {
        List<Channel> channels = PromoCampaignQuoteService.parseChannels(request.channels());
        if (isSelectedMode(request.audienceMode())) {
            List<Long> selected = normalizeSelectedIds(request.targetUserIds());
            long active = audienceRepository.countActiveAmong(selected);
            Map<String, Long> exclusions = new LinkedHashMap<>();
            exclusions.put("inactiveOrMissing", Math.max(0, selected.size() - active));
            exclusions.put("selected", (long) selected.size());
            String note = active == selected.size()
                    ? "Exact pick ready: " + active + " selected people will be targeted."
                    : active + " of " + selected.size()
                            + " selected people are active workspace users (others skipped).";
            return new AudiencePreviewResponse(
                    selected.size(),
                    active,
                    active,
                    0,
                    active,
                    exclusions,
                    Map.of(),
                    note,
                    request);
        }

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
            long usable = Math.max(0, fillPool - preferredEligible);
            randomFill = Math.min(shortfall, usable);
        }

        long uniqueCount = preferredMatched + randomFill;
        long requested = cap == Long.MAX_VALUE ? preferredEligible : cap;
        // Do NOT scan all workspace users (million-row COUNT). Report capped-out only.
        Map<String, Long> exclusions = new LinkedHashMap<>();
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

        Map<Long, Long> byInterest = request.interestIds() == null || request.interestIds().isEmpty()
                ? Map.of()
                : audienceRepository.countByInterest(preferredQuery);

        return new AudiencePreviewResponse(
                requested,
                preferredEligible,
                preferredMatched,
                randomFill,
                uniqueCount,
                exclusions,
                byInterest,
                note,
                request);
    }

    @Transactional(readOnly = true)
    public AudienceUserSearchResponse searchUsers(String q, int page, int size) {
        int boundedSize = Math.max(1, Math.min(size, 50));
        int boundedPage = Math.max(0, page);
        int offset = boundedPage * boundedSize;
        List<Map<String, Object>> rows = audienceRepository.searchUsers(q, boundedSize, offset);
        long total = audienceRepository.countSearchUsers(q);
        List<AudienceUserSearchResponse.Hit> hits = rows.stream().map(this::toHit).toList();
        return new AudienceUserSearchResponse(hits, boundedPage, boundedSize, total);
    }

    @Transactional(readOnly = true)
    public AudienceUserSearchResponse resolveContacts(List<String> lines) {
        if (lines == null || lines.isEmpty()) {
            return new AudienceUserSearchResponse(List.of(), 0, 0, 0);
        }
        LinkedHashSet<String> emails = new LinkedHashSet<>();
        LinkedHashSet<String> mobiles = new LinkedHashSet<>();
        for (String raw : lines) {
            if (raw == null || raw.isBlank()) {
                continue;
            }
            for (String token : raw.split("[,;\\s]+")) {
                String t = token.trim();
                if (t.isEmpty()) {
                    continue;
                }
                if (t.contains("@")) {
                    emails.add(t.toLowerCase(Locale.ROOT));
                } else {
                    String digits = t.replaceAll("\\D+", "");
                    if (digits.length() >= 8) {
                        mobiles.add(digits);
                    }
                }
            }
        }
        List<Map<String, Object>> rows = audienceRepository.resolveContacts(emails, mobiles);
        List<AudienceUserSearchResponse.Hit> hits = rows.stream().map(this::toHit).toList();
        return new AudienceUserSearchResponse(hits, 0, hits.size(), hits.size());
    }

    /**
     * Lazily resolves bounded pages. Preferred filter first, then random top-up
     * when the date/order window cannot fill the selected audience band.
     * SELECTED mode streams the explicit id list (validated ACTIVE).
     */
    public Stream<Long> resolveUserIds(
            PromoCampaignRequest request,
            Long excludeRequesterId,
            List<Channel> channels,
            int pageSize
    ) {
        if (isSelectedMode(request.getAudienceMode())) {
            List<Long> selected = normalizeSelectedIds(request.getTargetUserIds());
            if (excludeRequesterId != null) {
                selected = selected.stream().filter(id -> !excludeRequesterId.equals(id)).toList();
            }
            return audienceRepository.findActiveAmong(selected).stream();
        }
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

    public static boolean isSelectedMode(String mode) {
        return mode != null && "SELECTED".equalsIgnoreCase(mode.trim());
    }

    public static List<Long> normalizeSelectedIds(List<Long> raw) {
        if (raw == null || raw.isEmpty()) {
            return List.of();
        }
        LinkedHashSet<Long> ids = new LinkedHashSet<>();
        for (Long id : raw) {
            if (id != null && id > 0) {
                ids.add(id);
            }
            if (ids.size() >= MAX_SELECTED_RECIPIENTS) {
                break;
            }
        }
        return List.copyOf(ids);
    }

    private AudienceUserSearchResponse.Hit toHit(Map<String, Object> row) {
        Object uuid = row.get("uuid");
        return new AudienceUserSearchResponse.Hit(
                ((Number) row.get("id")).longValue(),
                uuid instanceof UUID u ? u : UUID.fromString(String.valueOf(uuid)),
                Objects.toString(row.get("name"), ""),
                Objects.toString(row.get("email"), ""),
                row.get("mobile") == null ? null : String.valueOf(row.get("mobile")),
                Objects.toString(row.get("role"), ""));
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
