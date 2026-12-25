package com.wxu.edurecsys.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class BehaviorRequest {

    @NotNull(message = "资源 ID 不能为空")
    private Long resourceId;

    @NotBlank(message = "行为类型不能为空")
    private String action;

    private Double value;
}
