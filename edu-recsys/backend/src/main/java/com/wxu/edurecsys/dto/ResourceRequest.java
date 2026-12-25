package com.wxu.edurecsys.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class ResourceRequest {

    @NotBlank(message = "资源标题不能为空")
    @Size(max = 255, message = "标题过长")
    private String title;

    @NotBlank(message = "资源类型不能为空")
    private String type;

    private String subject;
    private Integer difficulty;
    private Integer minGrade;
    private String coverUrl;
    private String url;
    private String description;
    private Long teacherId;
    private Integer status;
}
