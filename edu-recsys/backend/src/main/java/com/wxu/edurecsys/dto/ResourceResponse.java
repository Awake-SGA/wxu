package com.wxu.edurecsys.dto;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class ResourceResponse {

    private Long id;
    private String title;
    private String type;
    private String subject;
    private Integer difficulty;
    private Integer minGrade;
    private String coverUrl;
    private String url;
    private String description;
    private Long teacherId;
    private String teacherName;
    private Integer status;
    private LocalDateTime createdAt;
}
