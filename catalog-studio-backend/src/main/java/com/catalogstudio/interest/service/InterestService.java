package com.catalogstudio.interest.service;

import com.catalogstudio.common.exception.ApiException;
import com.catalogstudio.interest.dto.InterestCategoryResponse;
import com.catalogstudio.interest.entity.InterestCategory;
import com.catalogstudio.interest.entity.UserInterest;
import com.catalogstudio.interest.entity.UserInterest.Source;
import com.catalogstudio.interest.repository.InterestCategoryRepository;
import com.catalogstudio.interest.repository.UserInterestRepository;
import com.catalogstudio.security.SecurityUtils;
import com.catalogstudio.user.entity.User;
import com.catalogstudio.user.repository.UserRepository;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class InterestService {

    private final InterestCategoryRepository categoryRepository;
    private final UserInterestRepository userInterestRepository;
    private final UserRepository userRepository;

    @Transactional(readOnly = true)
    public List<InterestCategoryResponse> listTree() {
        List<InterestCategory> categories = categoryRepository.findByActiveTrueOrderBySortOrderAscNameAsc();
        Set<Long> activeIds = categories.stream()
                .map(InterestCategory::getId)
                .collect(java.util.stream.Collectors.toSet());
        Map<Long, List<InterestCategory>> childrenByParent = new HashMap<>();
        List<InterestCategory> roots = new ArrayList<>();

        for (InterestCategory category : categories) {
            InterestCategory parent = category.getParent();
            if (parent == null || !activeIds.contains(parent.getId())) {
                roots.add(category);
            } else {
                childrenByParent.computeIfAbsent(parent.getId(), ignored -> new ArrayList<>()).add(category);
            }
        }

        return roots.stream()
                .map(category -> toTree(category, childrenByParent, new HashSet<>()))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<InterestCategoryResponse> myInterests() {
        return userInterestRepository
                .findByUser_IdAndSourceOrderByInterest_SortOrderAscInterest_NameAsc(
                        SecurityUtils.currentUserId(), Source.PROFILE)
                .stream()
                .map(UserInterest::getInterest)
                .map(this::toFlatResponse)
                .toList();
    }

    @Transactional
    public List<InterestCategoryResponse> replaceMyInterests(List<UUID> uuids) {
        Long userId = SecurityUtils.currentUserId();
        LinkedHashSet<UUID> requested = new LinkedHashSet<>(uuids);
        List<InterestCategory> categories = categoryRepository.findByUuidInAndActiveTrue(requested);
        if (categories.size() != requested.size()) {
            throw ApiException.badRequest("One or more interest categories are invalid or inactive");
        }

        List<UserInterest> existing = userInterestRepository
                .findByUser_IdAndSourceOrderByInterest_SortOrderAscInterest_NameAsc(userId, Source.PROFILE);
        Set<UUID> requestedSet = Set.copyOf(requested);
        List<UserInterest> removed = existing.stream()
                .filter(row -> !requestedSet.contains(row.getInterest().getUuid()))
                .toList();
        if (!removed.isEmpty()) {
            userInterestRepository.deleteAll(removed);
        }

        Set<UUID> existingUuids = existing.stream()
                .map(row -> row.getInterest().getUuid())
                .collect(java.util.stream.Collectors.toSet());
        List<InterestCategory> missing = categories.stream()
                .filter(category -> !existingUuids.contains(category.getUuid()))
                .toList();
        if (!missing.isEmpty()) {
            User user = userRepository.findById(userId)
                    .orElseThrow(() -> ApiException.unauthorized("Unauthorized"));
            userInterestRepository.saveAll(missing.stream()
                    .map(category -> UserInterest.builder()
                            .user(user)
                            .interest(category)
                            .source(Source.PROFILE)
                            .score(BigDecimal.ONE)
                            .build())
                    .toList());
        }

        return userInterestRepository
                .findByUser_IdAndSourceOrderByInterest_SortOrderAscInterest_NameAsc(userId, Source.PROFILE)
                .stream()
                .map(UserInterest::getInterest)
                .map(this::toFlatResponse)
                .toList();
    }

    private InterestCategoryResponse toTree(
            InterestCategory category,
            Map<Long, List<InterestCategory>> childrenByParent,
            Set<Long> ancestors
    ) {
        if (!ancestors.add(category.getId())) {
            return toFlatResponse(category);
        }
        List<InterestCategoryResponse> children = childrenByParent
                .getOrDefault(category.getId(), List.of())
                .stream()
                .map(child -> toTree(child, childrenByParent, new HashSet<>(ancestors)))
                .toList();
        return new InterestCategoryResponse(
                category.getId(),
                category.getUuid(),
                category.getCode(),
                category.getName(),
                category.getSortOrder(),
                children);
    }

    private InterestCategoryResponse toFlatResponse(InterestCategory category) {
        return new InterestCategoryResponse(
                category.getId(),
                category.getUuid(),
                category.getCode(),
                category.getName(),
                category.getSortOrder(),
                List.of());
    }
}
