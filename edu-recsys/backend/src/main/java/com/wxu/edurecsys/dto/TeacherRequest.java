package com.wxu.edurecsys.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class TeacherRequest {

    @NotBlank(message = "教师姓名不能为空")
    private String name;

    private String orgName;
}
