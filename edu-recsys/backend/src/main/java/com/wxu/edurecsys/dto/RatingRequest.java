package com.wxu.edurecsys.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class RatingRequest {

    @NotNull(message = "资源 ID 不能为空")
    private Long resourceId;

    @NotNull(message = "评分不能为空")
    @DecimalMin(value = "0.0", message = "评分不能小于 0")
    @DecimalMax(value = "5.0", message = "评分不能大于 5")
    private Double score;
}
