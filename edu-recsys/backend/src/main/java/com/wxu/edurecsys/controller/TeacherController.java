package com.wxu.edurecsys.controller;

import com.wxu.edurecsys.common.ApiResponse;
import com.wxu.edurecsys.dto.TeacherRequest;
import com.wxu.edurecsys.dto.TeacherResponse;
import com.wxu.edurecsys.service.TeacherService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Tag(name = "教师管理")
@RestController
@RequestMapping("/api/teachers")
@RequiredArgsConstructor
public class TeacherController {

    private final TeacherService service;

    @Operation(summary = "教师列表")
    @GetMapping
    public ApiResponse<List<TeacherResponse>> list() {
        return ApiResponse.ok(service.list());
    }

    @Operation(summary = "教师详情")
    @GetMapping("/{id}")
    public ApiResponse<TeacherResponse> get(@PathVariable Long id) {
        return ApiResponse.ok(service.get(id));
    }

    @Operation(summary = "新增教师")
    @PreAuthorize("hasRole('ADMIN')")
    @PostMapping
    public ApiResponse<TeacherResponse> create(@Valid @RequestBody TeacherRequest req) {
        return ApiResponse.ok(service.create(req));
    }

    @Operation(summary = "修改教师")
    @PreAuthorize("hasRole('ADMIN')")
    @PutMapping("/{id}")
    public ApiResponse<TeacherResponse> update(@PathVariable Long id, @Valid @RequestBody TeacherRequest req) {
        return ApiResponse.ok(service.update(id, req));
    }

    @Operation(summary = "删除教师")
    @PreAuthorize("hasRole('ADMIN')")
    @DeleteMapping("/{id}")
    public ApiResponse<Void> delete(@PathVariable Long id) {
        service.delete(id);
        return ApiResponse.ok();
    }
}
