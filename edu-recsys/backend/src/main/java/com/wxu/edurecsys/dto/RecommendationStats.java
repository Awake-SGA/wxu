package com.wxu.edurecsys.dto;

import lombok.Data;

@Data
public class RecommendationStats {

    private long studentCount;
    private long recommendationCount;
    private double explainCoverage;
    private double resourceCoverage;
    private long resourceCount;
}
