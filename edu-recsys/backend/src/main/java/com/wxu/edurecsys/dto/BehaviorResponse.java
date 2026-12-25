package com.wxu.edurecsys.dto;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class BehaviorResponse {

    private Long id;
    private Long studentId;
    private Long resourceId;
    private String resourceTitle;
    private String resourceType;
    private String resourceSubject;
    private String action;
    private Double value;
    private LocalDateTime createdAt;
}
