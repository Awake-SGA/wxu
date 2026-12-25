package com.wxu.edurecsys.controller;

import com.wxu.edurecsys.common.ApiResponse;
import com.wxu.edurecsys.dto.*;
import com.wxu.edurecsys.service.ResourceService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Tag(name = "资源管理")
@RestController
@RequestMapping("/api/resources")
@RequiredArgsConstructor
public class ResourceController {

    private final ResourceService service;

    @Operation(summary = "资源分页检索")
    @GetMapping
    public ApiResponse<PageResult<ResourceResponse>> search(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String type,
            @RequestParam(required = false) String subject,
            @RequestParam(required = false) Integer status,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size) {
        return ApiResponse.ok(service.search(keyword, type, subject, status, page, size));
    }

    @Operation(summary = "资源详情")
    @GetMapping("/{id}")
    public ApiResponse<ResourceResponse> get(@PathVariable Long id) {
        return ApiResponse.ok(service.get(id));
    }

    @Operation(summary = "新增资源")
    @PreAuthorize("hasRole('ADMIN')")
    @PostMapping
    public ApiResponse<ResourceResponse> create(@Valid @RequestBody ResourceRequest req) {
        return ApiResponse.ok(service.create(req));
    }

    @Operation(summary = "修改资源")
    @PreAuthorize("hasRole('ADMIN')")
    @PutMapping("/{id}")
    public ApiResponse<ResourceResponse> update(@PathVariable Long id, @Valid @RequestBody ResourceRequest req) {
        return ApiResponse.ok(service.update(id, req));
    }

    @Operation(summary = "删除资源")
    @PreAuthorize("hasRole('ADMIN')")
    @DeleteMapping("/{id}")
    public ApiResponse<Void> delete(@PathVariable Long id) {
        service.delete(id);
        return ApiResponse.ok();
    }

    // ---------- 知识点关联 ----------

    @Operation(summary = "资源关联的知识点列表")
    @GetMapping("/{id}/concepts")
    public ApiResponse<List<ResourceConceptResponse>> listConcepts(@PathVariable Long id) {
        return ApiResponse.ok(service.listConcepts(id));
    }

    @Operation(summary = "设置资源关联的知识点（全量覆盖）")
    @PreAuthorize("hasRole('ADMIN')")
    @PutMapping("/{id}/concepts")
    public ApiResponse<Void> assignConcepts(@PathVariable Long id,
                                            @Valid @RequestBody ResourceConceptAssignment req) {
        service.assignConcepts(id, req);
        return ApiResponse.ok();
    }

    // ---------- 先修关系 ----------

    @Operation(summary = "资源的先修关系列表")
    @GetMapping("/{id}/prerequisites")
    public ApiResponse<List<PrerequisiteResponse>> listPrerequisites(@PathVariable Long id) {
        return ApiResponse.ok(service.listPrerequisites(id));
    }

    @Operation(summary = "设置资源的先修关系（全量覆盖）")
    @PreAuthorize("hasRole('ADMIN')")
    @PutMapping("/{id}/prerequisites")
    public ApiResponse<Void> assignPrerequisites(@PathVariable Long id,
                                                 @Valid @RequestBody PrerequisiteRequest req) {
        service.assignPrerequisites(id, req);
        return ApiResponse.ok();
    }
}
