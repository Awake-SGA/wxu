package com.wxu.edurecsys.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class LoginResponse {

    private String token;
    private Long studentId;
    private String username;
    private String realName;
    private String role;
    private String major;
    private Integer grade;
}
