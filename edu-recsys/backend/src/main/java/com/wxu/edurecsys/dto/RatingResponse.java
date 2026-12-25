package com.wxu.edurecsys.dto;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class RatingResponse {

    private Long studentId;
    private Long resourceId;
    private Double score;
    private LocalDateTime ratedAt;
    private LocalDateTime refreshedAt;
}
