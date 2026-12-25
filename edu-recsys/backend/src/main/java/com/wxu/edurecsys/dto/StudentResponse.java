package com.wxu.edurecsys.dto;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class StudentResponse {

    private Long id;
    private String username;
    private String realName;
    private String major;
    private Integer grade;
    private String interestTags;
    private String role;
    private Integer status;
    private LocalDateTime createdAt;
}
