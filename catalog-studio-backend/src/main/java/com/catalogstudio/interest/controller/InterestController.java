package com.catalogstudio.interest.controller;

import com.catalogstudio.common.api.ApiResponse;
import com.catalogstudio.interest.dto.InterestCategoryResponse;
import com.catalogstudio.interest.dto.UserInterestUpdateRequest;
import com.catalogstudio.interest.service.InterestService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
@Tag(name = "Interests")
public class InterestController {

    private final InterestService interestService;

    @GetMapping("/interests")
    public ApiResponse<List<InterestCategoryResponse>> list() {
        return ApiResponse.ok(interestService.listTree());
    }

    @GetMapping("/me/interests")
    public ApiResponse<List<InterestCategoryResponse>> mine() {
        return ApiResponse.ok(interestService.myInterests());
    }

    @PutMapping("/me/interests")
    public ApiResponse<List<InterestCategoryResponse>> replace(
            @Valid @RequestBody UserInterestUpdateRequest request
    ) {
        return ApiResponse.ok("Interests updated", interestService.replaceMyInterests(request.interestUuids()));
    }
}
