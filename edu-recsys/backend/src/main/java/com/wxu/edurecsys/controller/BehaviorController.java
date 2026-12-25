package com.wxu.edurecsys.controller;

import com.wxu.edurecsys.common.ApiResponse;
import com.wxu.edurecsys.dto.BehaviorRequest;
import com.wxu.edurecsys.dto.BehaviorResponse;
import com.wxu.edurecsys.dto.MyResourceItem;
import com.wxu.edurecsys.security.JwtAuthenticationFilter;
import com.wxu.edurecsys.service.BehaviorService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Tag(name = "行为记录")
@RestController
@RequestMapping("/api/behaviors")
@RequiredArgsConstructor
public class BehaviorController {

    private final BehaviorService service;

    @Operation(summary = "上报行为")
    @PostMapping
    public ApiResponse<BehaviorResponse> record(@AuthenticationPrincipal JwtAuthenticationFilter.AuthUser user,
                                                @Valid @RequestBody BehaviorRequest req) {
        return ApiResponse.ok(service.record(user.id(), req));
    }

    @Operation(summary = "我的行为记录")
    @GetMapping("/me")
    public ApiResponse<List<BehaviorResponse>> listMine(@AuthenticationPrincipal JwtAuthenticationFilter.AuthUser user) {
        return ApiResponse.ok(service.listMine(user.id()));
    }

    @Operation(summary = "我的已选课程")
    @GetMapping("/me/enrolled")
    public ApiResponse<List<MyResourceItem>> myEnrolled(@AuthenticationPrincipal JwtAuthenticationFilter.AuthUser user) {
        return ApiResponse.ok(service.listMineByAction(user.id(), "ENROLL"));
    }

    @Operation(summary = "我的收藏课程")
    @GetMapping("/me/favorites")
    public ApiResponse<List<MyResourceItem>> myFavorites(@AuthenticationPrincipal JwtAuthenticationFilter.AuthUser user) {
        return ApiResponse.ok(service.listMineByAction(user.id(), "FAVORITE"));
    }

    @Operation(summary = "取消选课")
    @DeleteMapping("/me/enrolled/{resourceId}")
    public ApiResponse<Void> cancelEnroll(@AuthenticationPrincipal JwtAuthenticationFilter.AuthUser user,
                                          @PathVariable Long resourceId) {
        service.cancel(user.id(), resourceId, "ENROLL");
        return ApiResponse.ok();
    }

    @Operation(summary = "取消收藏")
    @DeleteMapping("/me/favorites/{resourceId}")
    public ApiResponse<Void> cancelFavorite(@AuthenticationPrincipal JwtAuthenticationFilter.AuthUser user,
                                            @PathVariable Long resourceId) {
        service.cancel(user.id(), resourceId, "FAVORITE");
        return ApiResponse.ok();
    }
}
