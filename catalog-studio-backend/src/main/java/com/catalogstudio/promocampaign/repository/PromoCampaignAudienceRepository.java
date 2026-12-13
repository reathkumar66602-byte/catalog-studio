package com.catalogstudio.promocampaign.repository;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class PromoCampaignAudienceRepository {

    private final NamedParameterJdbcTemplate jdbc;

    public long count(Query query) {
        Sql sql = build(query);
        Long count = jdbc.queryForObject(
                "select count(*) from (" + sql.statement() + ") eligible",
                sql.parameters(),
                Long.class);
        return count == null ? 0 : count;
    }

    public long countActiveWorkspaceUsers() {
        Long count = jdbc.queryForObject("""
                select count(*) from users
                where status = 'ACTIVE' and role in ('USER', 'SELLER', 'TEAM_MEMBER')
                """, Map.of(), Long.class);
        return count == null ? 0 : count;
    }

    public List<Long> findUserIds(Query query, long offset, int limit) {
        Sql sql = build(query);
        String orderBy = orderByClause(query);
        MapSqlParameterSource parameters = sql.parameters()
                .addValue("limit", limit)
                .addValue("offset", offset);
        return jdbc.queryForList(
                sql.statement() + " " + orderBy + " limit :limit offset :offset",
                parameters,
                Long.class);
    }

    public List<Long> findUserIdsExcluding(
            Query query,
            Collection<Long> excludeIds,
            long offset,
            int limit
    ) {
        Sql sql = build(query);
        MapSqlParameterSource parameters = sql.parameters()
                .addValue("limit", limit)
                .addValue("offset", offset);
        String statement = sql.statement();
        if (excludeIds != null && !excludeIds.isEmpty()) {
            statement += " and u.id not in (:excludeIds)";
            parameters.addValue("excludeIds", excludeIds);
        }
        return jdbc.queryForList(
                statement + " order by random(), u.id asc limit :limit offset :offset",
                parameters,
                Long.class);
    }

    public Map<Long, Long> countByInterest(Query query) {
        if (query.interestIds().isEmpty()) {
            return Map.of();
        }
        Sql sql = build(query);
        String statement = """
                select ui.interest_id, count(distinct eligible.id)
                from (%s) eligible
                join user_interests ui on ui.user_id = eligible.id
                where ui.interest_id in (:interestIds)
                group by ui.interest_id
                order by ui.interest_id
                """.formatted(sql.statement());
        Map<Long, Long> result = new LinkedHashMap<>();
        jdbc.query(statement, sql.parameters(), (org.springframework.jdbc.core.RowCallbackHandler) rs ->
                result.put(rs.getLong(1), rs.getLong(2)));
        return result;
    }

    private static String orderByClause(Query query) {
        String mode = query.registrationSort() == null ? "ASCENDING" : query.registrationSort().trim().toUpperCase();
        return switch (mode) {
            case "OLDEST_FIRST", "DESCENDING" -> "order by u.created_at asc, u.id asc";
            case "ALL" -> "order by random(), u.id asc";
            case "MID_FROM_DATE" -> {
                // Prefer users from mid date forward, then older users before mid.
                if (query.midJoinDate() != null) {
                    yield """
                            order by
                              case when u.created_at >= :midJoinDate then 0 else 1 end asc,
                              case when u.created_at >= :midJoinDate then u.created_at end asc,
                              case when u.created_at < :midJoinDate then u.created_at end desc,
                              u.id asc
                            """;
                }
                yield "order by u.created_at desc, u.id desc";
            }
            default -> "order by u.created_at desc, u.id desc"; // ASCENDING / NEWEST_FIRST
        };
    }

    private Sql build(Query query) {
        StringBuilder statement = new StringBuilder("select u.id from users u where u.status = 'ACTIVE'");
        MapSqlParameterSource parameters = new MapSqlParameterSource();

        statement.append(" and u.role in (:roles)");
        parameters.addValue("roles", query.roles());

        if (query.excludeUserId() != null) {
            statement.append(" and u.id <> :excludeUserId");
            parameters.addValue("excludeUserId", query.excludeUserId());
        }
        if (query.registeredFrom() != null) {
            statement.append(" and u.created_at >= :registeredFrom");
            parameters.addValue("registeredFrom", toTimestamp(query.registeredFrom()));
        }
        if (query.registeredTo() != null) {
            statement.append(" and u.created_at <= :registeredTo");
            parameters.addValue("registeredTo", toTimestamp(query.registeredTo()));
        }
        if (query.midJoinDate() != null
                && "MID_FROM_DATE".equalsIgnoreCase(query.registrationSort())) {
            // Mid date is used for ordering; keep it bound for ORDER BY.
            parameters.addValue("midJoinDate", toTimestamp(query.midJoinDate()));
        }
        if (!query.states().isEmpty() || !query.cities().isEmpty() || !query.countries().isEmpty()) {
            statement.append(" and exists (select 1 from businesses b where b.user_id = u.id");
            appendLowerIn(statement, parameters, "b.state", "states", query.states());
            appendLowerIn(statement, parameters, "b.city", "cities", query.cities());
            appendLowerIn(statement, parameters, "b.country", "countries", query.countries());
            statement.append(")");
        }
        if (!query.interestIds().isEmpty()) {
            parameters.addValue("interestIds", query.interestIds());
            if ("AND".equalsIgnoreCase(query.interestMatchMode())) {
                statement.append("""
                         and (select count(distinct ui.interest_id) from user_interests ui
                              where ui.user_id = u.id and ui.interest_id in (:interestIds)) = :interestCount
                        """);
                parameters.addValue("interestCount", query.interestIds().size());
            } else {
                statement.append("""
                         and exists (select 1 from user_interests ui
                                     where ui.user_id = u.id and ui.interest_id in (:interestIds))
                        """);
            }
        }
        if (!query.channels().isEmpty()) {
            // Reachable on ANY selected channel (not AND). Example: EMAIL+WHATSAPP
            // includes people with email only; WhatsApp is skipped at send time.
            List<String> reachable = new ArrayList<>();
            if (query.channels().contains("EMAIL")) {
                reachable.add("""
                        (u.email is not null and length(trim(u.email)) > 0
                         and not exists (select 1 from marketing_consents mc
                                         where mc.user_id = u.id
                                           and mc.channel = 'EMAIL'
                                           and mc.status = 'OPTED_OUT'))
                        """);
            }
            if (query.channels().contains("WHATSAPP")) {
                reachable.add("""
                        (u.mobile is not null and length(trim(u.mobile)) > 0
                         and not exists (select 1 from marketing_consents mc
                                         where mc.user_id = u.id
                                           and mc.channel = 'WHATSAPP'
                                           and mc.status = 'OPTED_OUT'))
                        """);
            }
            if (query.channels().contains("SMS")) {
                reachable.add("""
                        (u.mobile is not null and length(trim(u.mobile)) > 0
                         and not exists (select 1 from marketing_consents mc
                                         where mc.user_id = u.id
                                           and mc.channel = 'SMS'
                                           and mc.status = 'OPTED_OUT'))
                        """);
            }
            if (!reachable.isEmpty()) {
                statement.append(" and (").append(String.join(" or ", reachable)).append(")");
            }
        }
        return new Sql(statement.toString(), parameters);
    }

    private static void appendLowerIn(
            StringBuilder statement,
            MapSqlParameterSource parameters,
            String column,
            String name,
            List<String> values
    ) {
        if (!values.isEmpty()) {
            statement.append(" and lower(").append(column).append(") in (:").append(name).append(")");
            parameters.addValue(name, values);
        }
    }

    /** NamedParameterJdbcTemplate + PG cannot bind bare Instant — use Timestamp. */
    private static Timestamp toTimestamp(Instant instant) {
        return Timestamp.from(instant);
    }

    private record Sql(String statement, MapSqlParameterSource parameters) {}

    public record Query(
            List<String> roles,
            Instant registeredFrom,
            Instant registeredTo,
            String registrationSort,
            Instant midJoinDate,
            List<String> states,
            List<String> cities,
            List<String> countries,
            List<Long> interestIds,
            String interestMatchMode,
            List<String> channels,
            Long excludeUserId
    ) {
        public Query {
            roles = List.copyOf(roles);
            states = normalized(states);
            cities = normalized(cities);
            countries = normalized(countries);
            interestIds = interestIds == null
                    ? List.of()
                    : interestIds.stream().filter(java.util.Objects::nonNull).distinct().toList();
            channels = channels == null ? List.of() : List.copyOf(channels);
        }

        /** Same filters without join-date window — used for random top-up. */
        public Query withoutDateWindow() {
            return new Query(
                    roles,
                    null,
                    null,
                    "ALL",
                    null,
                    states,
                    cities,
                    countries,
                    interestIds,
                    interestMatchMode,
                    channels,
                    excludeUserId);
        }

        private static List<String> normalized(List<String> values) {
            if (values == null) {
                return List.of();
            }
            List<String> normalized = new ArrayList<>();
            for (String value : values) {
                if (value != null && !value.isBlank()) {
                    normalized.add(value.trim().toLowerCase(java.util.Locale.ROOT));
                }
            }
            return normalized.stream().distinct().toList();
        }
    }
}
