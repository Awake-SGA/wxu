package com.wxu.edurecsys.recommender;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 用户协同过滤：
 * - 评分矩阵有方差（显式评分）时：皮尔逊相似度 + 收缩系数 + 均值中心化加权预测
 * - 评分矩阵为二元隐式反馈时：余弦相似度 + 近邻加权投票
 */
public class UserCfRecommender implements Recommender {

    private final RecModel model;

    public UserCfRecommender(RecModel model) {
        this.model = model;
    }

    @Override
    public RecAlgorithm type() {
        return RecAlgorithm.USER_CF;
    }

    @Override
    public List<ScoredItem> score(Long studentId, Set<Long> exclude) {
        RatingMatrix matrix = model.ratingMatrix();
        SimilarityIndex index = model.similarityIndex();
        int u = matrix.userIndexOf(studentId);
        List<ScoredItem> result = new ArrayList<>();
        if (u < 0) {
            return result;
        }
        int[] neighbors = index.userNeighbors(u);
        double[] sims = index.userNeighborSims(u);
        if (neighbors.length == 0) {
            return result;
        }

        boolean explicit = matrix.hasScoreVariance() && !matrix.isImplicitDominant();
        double avgU = matrix.userAvg(u);
        Map<Integer, Double> num = new HashMap<>();
        Map<Integer, Double> den = new HashMap<>();
        Map<Integer, Integer> neighborCount = new HashMap<>();
        Map<Integer, Integer> topNeighbor = new HashMap<>();
        Map<Integer, Double> topAbsSim = new HashMap<>();

        for (int k = 0; k < neighbors.length; k++) {
            int v = neighbors[k];
            double sim = sims[k];
            double avgV = matrix.userAvg(v);
            int[] vItems = matrix.itemsOfUser(v);
            double[] vScores = matrix.scoresOfUser(v);
            for (int p = 0; p < vItems.length; p++) {
                int itemIdx = vItems[p];
                if (matrix.hasRating(u, itemIdx)) {
                    continue;
                }
                double rv = vScores[p];
                // 显式评分：均值中心化加权预测；隐式反馈：相似度求和（赞同票加权）
                double contribution = explicit ? sim * (rv - avgV) : sim;
                num.merge(itemIdx, contribution, Double::sum);
                if (explicit) {
                    den.merge(itemIdx, Math.abs(sim), Double::sum);
                }
                neighborCount.merge(itemIdx, 1, Integer::sum);
                double absSim = Math.abs(sim);
                if (absSim > topAbsSim.getOrDefault(itemIdx, 0.0)) {
                    topAbsSim.put(itemIdx, absSim);
                    topNeighbor.put(itemIdx, v);
                }
            }
        }

        for (Map.Entry<Integer, Double> e : num.entrySet()) {
            int itemIdx = e.getKey();
            long resourceId = matrix.itemIdAt(itemIdx);
            if (exclude != null && exclude.contains(resourceId)) {
                continue;
            }
            double base;
            if (explicit) {
                double d = den.getOrDefault(itemIdx, 0.0);
                if (d <= 0) {
                    continue;
                }
                base = avgU + e.getValue() / d;
            } else {
                base = e.getValue();
            }
            if (base <= 0) {
                continue;
            }
            double prediction = Math.max(0.0, Math.min(5.0, base));

            ScoredItem item = new ScoredItem();
            item.setResourceId(resourceId);
            item.setRawScore(prediction);
            item.getEvidence().put("neighborCount", neighborCount.getOrDefault(itemIdx, 0));
            Integer nb = topNeighbor.get(itemIdx);
            if (nb != null) {
                item.getEvidence().put("topNeighborId", matrix.userIdAt(nb));
                item.getEvidence().put("topNeighborSim", topAbsSim.get(itemIdx));
            }
            result.add(item);
        }
        return result;
    }
}