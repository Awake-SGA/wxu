package com.wxu.edurecsys.controller;

import com.wxu.edurecsys.common.ApiResponse;
import com.wxu.edurecsys.dto.ChangePasswordRequest;
import com.wxu.edurecsys.dto.StudentResponse;
import com.wxu.edurecsys.dto.UpdateProfileRequest;
import com.wxu.edurecsys.security.JwtAuthenticationFilter;
import com.wxu.edurecsys.service.StudentService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Tag(name = "学生")
@RestController
@RequestMapping("/api/students")
@RequiredArgsConstructor
public class StudentController {

    private final StudentService service;

    @Operation(summary = "我的信息")
    @GetMapping("/me")
    public ApiResponse<StudentResponse> me(@AuthenticationPrincipal JwtAuthenticationFilter.AuthUser user) {
        return ApiResponse.ok(service.me(user.id()));
    }

    @Operation(summary = "更新我的信息")
    @PutMapping("/me")
    public ApiResponse<StudentResponse> updateMe(@AuthenticationPrincipal JwtAuthenticationFilter.AuthUser user,
                                                 @RequestBody UpdateProfileRequest req) {
        return ApiResponse.ok(service.updateProfile(user.id(), req));
    }

    @Operation(summary = "修改我的密码")
    @PutMapping("/me/password")
    public ApiResponse<Void> changePassword(@AuthenticationPrincipal JwtAuthenticationFilter.AuthUser user,
                                           @jakarta.validation.Valid @RequestBody ChangePasswordRequest req) {
        service.changePassword(user.id(), req.getOldPassword(), req.getNewPassword());
        return ApiResponse.ok();
    }

    @Operation(summary = "学生详情")
    @PreAuthorize("hasRole('ADMIN')")
    @GetMapping("/{id}")
    public ApiResponse<StudentResponse> get(@PathVariable Long id) {
        return ApiResponse.ok(service.get(id));
    }

    @Operation(summary = "学生列表")
    @PreAuthorize("hasRole('ADMIN')")
    @GetMapping
    public ApiResponse<List<StudentResponse>> listAll() {
        return ApiResponse.ok(service.listAll());
    }
}
