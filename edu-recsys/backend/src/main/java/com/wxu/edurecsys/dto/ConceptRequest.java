package com.wxu.edurecsys.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class ConceptRequest {

    @NotBlank(message = "知识点名称不能为空")
    private String name;

    private String subject;
}
