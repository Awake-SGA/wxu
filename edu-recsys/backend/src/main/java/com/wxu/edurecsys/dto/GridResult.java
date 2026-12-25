package com.wxu.edurecsys.dto;

import lombok.Data;

import java.util.ArrayList;
import java.util.List;

@Data
public class GridResult {

    private int topK;
    private int sampleUsers;
    private List<Item> items = new ArrayList<>();

    @Data
    public static class Item {
        private double alpha;
        private double beta;
        private double gamma;
        private double precision;
        private double recall;
        private double ndcg;
        private double coverage;
        private double novelty;
    }
}
