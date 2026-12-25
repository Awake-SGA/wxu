package com.wxu.edurecsys.controller;

import com.wxu.edurecsys.common.ApiResponse;
import com.wxu.edurecsys.dto.ConceptRequest;
import com.wxu.edurecsys.dto.ConceptResponse;
import com.wxu.edurecsys.service.ConceptService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Tag(name = "知识点管理")
@RestController
@RequestMapping("/api/concepts")
@RequiredArgsConstructor
public class ConceptController {

    private final ConceptService service;

    @Operation(summary = "知识点列表")
    @GetMapping
    public ApiResponse<List<ConceptResponse>> list() {
        return ApiResponse.ok(service.list());
    }

    @Operation(summary = "知识点详情")
    @GetMapping("/{id}")
    public ApiResponse<ConceptResponse> get(@PathVariable Long id) {
        return ApiResponse.ok(service.get(id));
    }

    @Operation(summary = "新增知识点")
    @PreAuthorize("hasRole('ADMIN')")
    @PostMapping
    public ApiResponse<ConceptResponse> create(@Valid @RequestBody ConceptRequest req) {
        return ApiResponse.ok(service.create(req));
    }

    @Operation(summary = "修改知识点")
    @PreAuthorize("hasRole('ADMIN')")
    @PutMapping("/{id}")
    public ApiResponse<ConceptResponse> update(@PathVariable Long id, @Valid @RequestBody ConceptRequest req) {
        return ApiResponse.ok(service.update(id, req));
    }

    @Operation(summary = "删除知识点")
    @PreAuthorize("hasRole('ADMIN')")
    @DeleteMapping("/{id}")
    public ApiResponse<Void> delete(@PathVariable Long id) {
        service.delete(id);
        return ApiResponse.ok();
    }
}
