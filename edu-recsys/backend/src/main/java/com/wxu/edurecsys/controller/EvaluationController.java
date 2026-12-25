package com.wxu.edurecsys.controller;

import com.wxu.edurecsys.common.ApiResponse;
import com.wxu.edurecsys.dto.EvaluationResult;
import com.wxu.edurecsys.dto.GridResult;
import com.wxu.edurecsys.service.EvaluationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@Tag(name = "离线评测")
@RestController
@RequestMapping("/api/evaluation")
@RequiredArgsConstructor
public class EvaluationController {

    private final EvaluationService evaluationService;

    @Operation(summary = "运行离线评测（时间切分 80/20，对比+消融）ADMIN")
    @PreAuthorize("hasRole('ADMIN')")
    @PostMapping("/run")
    public ApiResponse<EvaluationResult> run(@RequestParam(defaultValue = "10") int topK,
                                             @RequestParam(defaultValue = "500") int sampleUsers,
                                             @RequestParam(required = false) Double alpha,
                                             @RequestParam(required = false) Double beta,
                                             @RequestParam(required = false) Double gamma) {
        if (alpha != null && beta != null && gamma != null) {
            return ApiResponse.ok(evaluationService.run(topK, sampleUsers, alpha, beta, gamma));
        }
        return ApiResponse.ok(evaluationService.run(topK, sampleUsers));
    }

    @Operation(summary = "融合权重网格搜索（α+β+γ=1）ADMIN")
    @PreAuthorize("hasRole('ADMIN')")
    @PostMapping("/grid")
    public ApiResponse<GridResult> grid(@RequestParam(defaultValue = "10") int topK,
                                        @RequestParam(defaultValue = "300") int sampleUsers,
                                        @RequestParam(defaultValue = "0.1") double step) {
        return ApiResponse.ok(evaluationService.gridSearch(topK, sampleUsers, step));
    }
}
