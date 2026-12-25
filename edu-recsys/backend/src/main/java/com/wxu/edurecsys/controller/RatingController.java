package com.wxu.edurecsys.controller;

import com.wxu.edurecsys.common.ApiResponse;
import com.wxu.edurecsys.dto.RatingRequest;
import com.wxu.edurecsys.dto.RatingResponse;
import com.wxu.edurecsys.security.JwtAuthenticationFilter;
import com.wxu.edurecsys.service.RatingService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Tag(name = "评分")
@RestController
@RequestMapping("/api/ratings")
@RequiredArgsConstructor
public class RatingController {

    private final RatingService service;

    @Operation(summary = "提交评分（0-5）")
    @PostMapping
    public ApiResponse<RatingResponse> rate(@AuthenticationPrincipal JwtAuthenticationFilter.AuthUser user,
                                            @Valid @RequestBody RatingRequest req) {
        return ApiResponse.ok(service.rate(user.id(), req));
    }

    @Operation(summary = "我的评分记录")
    @GetMapping("/me")
    public ApiResponse<List<RatingResponse>> listMine(@AuthenticationPrincipal JwtAuthenticationFilter.AuthUser user) {
        return ApiResponse.ok(service.listMine(user.id()));
    }
}
