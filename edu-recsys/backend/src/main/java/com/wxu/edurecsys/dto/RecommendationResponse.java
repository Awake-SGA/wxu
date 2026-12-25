package com.wxu.edurecsys.dto;

import lombok.Data;

@Data
public class RecommendationResponse {

    private Long resourceId;
    private String title;
    private String type;
    private String subject;
    private String teacherName;
    private String description;
    private Integer difficulty;
    private Integer minGrade;
    private Double score;
    private Integer rankNo;
    private String algorithm;
    private String reason;
    private Double scoreUcf;
    private Double scoreIcf;
    private Double scoreCb;
    private Boolean enrolled;
    private Boolean favorited;
}
