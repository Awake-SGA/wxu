package com.wxu.edurecsys.dto;

import lombok.Data;

@Data
public class EvalMetrics {

    private String method;
    private double precision;
    private double recall;
    private double ndcg;
    private double coverage;
    private double novelty;
    private int userCount;
    private long recommendationCount;
}
