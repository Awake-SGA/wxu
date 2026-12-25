package com.wxu.edurecsys.recommender;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.HashMap;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ScoredItem {

    private Long resourceId;
    private double rawScore;
    private double normScore;
    /** 排名融合分（RRF） */
    private double rankScore;

    @Builder.Default
    private Map<String, Object> evidence = new HashMap<>();
}
