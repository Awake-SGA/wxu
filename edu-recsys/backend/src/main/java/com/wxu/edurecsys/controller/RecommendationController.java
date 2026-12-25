package com.wxu.edurecsys.controller;

import com.wxu.edurecsys.common.ApiResponse;
import com.wxu.edurecsys.dto.RecommendationResponse;
import com.wxu.edurecsys.dto.RecommendationStats;
import com.wxu.edurecsys.security.JwtAuthenticationFilter;
import com.wxu.edurecsys.service.RecommendationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Tag(name = "推荐")
@RestController
@RequestMapping("/api/recommendations")
@RequiredArgsConstructor
public class RecommendationController {

    private final RecommendationService service;

    @Operation(summary = "为我推荐（实时计算，含解释）")
    @GetMapping("/me")
    public ApiResponse<List<RecommendationResponse>> me(
            @AuthenticationPrincipal JwtAuthenticationFilter.AuthUser user,
            @RequestParam(defaultValue = "10") int k) {
        return ApiResponse.ok(service.listRecommendations(user.id(), k));
    }

    @Operation(summary = "我离线存储的推荐结果")
    @GetMapping("/me/stored")
    public ApiResponse<List<RecommendationResponse>> stored(
            @AuthenticationPrincipal JwtAuthenticationFilter.AuthUser user) {
        return ApiResponse.ok(service.listStoredRecommendations(user.id()));
    }

    @Operation(summary = "离线重建全部推荐（ADMIN）")
    @PreAuthorize("hasRole('ADMIN')")
    @PostMapping("/rebuild")
    public ApiResponse<RecommendationStats> rebuild() {
        return ApiResponse.ok(service.rebuildAll());
    }

    @Operation(summary = "推荐效果统计（ADMIN）")
    @PreAuthorize("hasRole('ADMIN')")
    @GetMapping("/stats")
    public ApiResponse<RecommendationStats> stats() {
        return ApiResponse.ok(service.stats());
    }
}
