package com.wxu.edurecsys.recommender;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 相似度与归一化工具方法
 */
public final class SimilarityUtils {

    private SimilarityUtils() {
    }

    /**
     * 显著性收缩：共同评分数越少，相关系数越不可信
     * sim' = sim * coCount / (coCount + lambda)
     */
    public static double shrink(double similarity, int coCount, int lambda) {
        if (coCount <= 0) {
            return 0.0;
        }
        return similarity * coCount / (coCount + (double) lambda);
    }

    /**
     * 皮尔逊相关系数（仅在共同评分项上计算）
     */
    public static double pearson(Map<Long, Double> a, double meanA, Map<Long, Double> b, double meanB) {
        double num = 0.0, denA = 0.0, denB = 0.0;
        int n = 0;
        for (Map.Entry<Long, Double> e : a.entrySet()) {
            Double rb = b.get(e.getKey());
            if (rb == null) {
                continue;
            }
            double da = e.getValue() - meanA;
            double db = rb - meanB;
            num += da * db;
            denA += da * da;
            denB += db * db;
            n++;
        }
        if (n == 0 || denA == 0 || denB == 0) {
            return 0.0;
        }
        return num / (Math.sqrt(denA) * Math.sqrt(denB));
    }

    /**
     * 余弦相似度（仅在共同维度上计算）
     */
    public static double cosine(Map<Long, Double> a, Map<Long, Double> b) {
        double num = 0.0, sa = 0.0, sb = 0.0;
        for (Map.Entry<Long, Double> e : a.entrySet()) {
            Double vb = b.get(e.getKey());
            if (vb == null) {
                continue;
            }
            double va = e.getValue();
            num += va * vb;
            sa += va * va;
            sb += vb * vb;
        }
        if (sa == 0 || sb == 0) {
            return 0.0;
        }
        return num / (Math.sqrt(sa) * Math.sqrt(sb));
    }

    /**
     * 对候选列表的 rawScore 做 min-max 归一化到 [0,1]，写入 normScore
     */
    public static void minMaxNormalize(List<ScoredItem> items) {
        if (items == null || items.isEmpty()) {
            return;
        }
        double min = Double.MAX_VALUE;
        double max = -Double.MAX_VALUE;
        for (ScoredItem item : items) {
            if (item.getRawScore() < min) {
                min = item.getRawScore();
            }
            if (item.getRawScore() > max) {
                max = item.getRawScore();
            }
        }
        double range = max - min;
        for (ScoredItem item : items) {
            if (range < 1e-12) {
                item.setNormScore(item.getRawScore() > 0 ? 1.0 : 0.0);
            } else {
                item.setNormScore((item.getRawScore() - min) / range);
            }
        }
    }

    /**
     * 排名融合分：对候选按 rawScore 降序，rankScore = 1 / (RRF_K + rank)
     */
    public static void assignRankScores(List<ScoredItem> items, int rrfK) {
        if (items == null || items.isEmpty()) {
            return;
        }
        List<ScoredItem> sorted = new ArrayList<>(items);
        sorted.sort((a, b) -> Double.compare(b.getRawScore(), a.getRawScore()));
        for (int i = 0; i < sorted.size(); i++) {
            sorted.get(i).setRankScore(1.0 / (rrfK + i + 1));
        }
    }

    /**
     * 最大值归一化：x / max，保持各路原始分值的相对强度（避免弱路被 min-max 放大到 1）
     */
    public static void maxNormalize(List<ScoredItem> items) {
        if (items == null || items.isEmpty()) {
            return;
        }
        double max = 0.0;
        for (ScoredItem item : items) {
            if (item.getRawScore() > max) {
                max = item.getRawScore();
            }
        }
        for (ScoredItem item : items) {
            item.setNormScore(max <= 1e-12 ? 0.0 : Math.max(0.0, item.getRawScore()) / max);
        }
    }
}
