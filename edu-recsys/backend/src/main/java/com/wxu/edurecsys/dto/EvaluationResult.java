package com.wxu.edurecsys.dto;

import lombok.Data;

import java.util.LinkedHashMap;
import java.util.Map;

@Data
public class EvaluationResult {

    private String generatedAt;
    private int topK;
    private int trainUsers;
    private int testUsers;
    private int trainBehaviors;
    private int testBehaviors;
    private String splitTime;
    private Map<String, EvalMetrics> methods = new LinkedHashMap<>();
}
