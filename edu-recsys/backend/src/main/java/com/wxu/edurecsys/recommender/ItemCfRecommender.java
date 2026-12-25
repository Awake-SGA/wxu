package com.wxu.edurecsys.recommender;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 物品协同过滤：
 * - 显式评分时：余弦相似度 + 收缩系数 + 近邻加权预测
 * - 隐式二元反馈时：相似度求和（赞同频次加权）
 */
public class ItemCfRecommender implements Recommender {

    private final RecModel model;

    public ItemCfRecommender(RecModel model) {
        this.model = model;
    }

    @Override
    public RecAlgorithm type() {
        return RecAlgorithm.ITEM_CF;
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
        int[] ratedItems = matrix.itemsOfUser(u);
        double[] ratedScores = matrix.scoresOfUser(u);
        if (ratedItems.length == 0) {
            return result;
        }
        boolean explicit = matrix.hasScoreVariance() && !matrix.isImplicitDominant();

        Map<Integer, Double> num = new HashMap<>();
        Map<Integer, Double> den = new HashMap<>();
        Map<Integer, Integer> supportCount = new HashMap<>();
        Map<Integer, Long> topBaseItem = new HashMap<>();
        Map<Integer, Double> topSim = new HashMap<>();

        for (int p = 0; p < ratedItems.length; p++) {
            int baseItem = ratedItems[p];
            double r = ratedScores[p];
            int[] neighbors = index.itemNeighbors(baseItem);
            double[] sims = index.itemNeighborSims(baseItem);
            for (int k = 0; k < neighbors.length; k++) {
                int cand = neighbors[k];
                if (cand == baseItem || matrix.hasRating(u, cand)) {
                    continue;
                }
                double sim = sims[k];
                num.merge(cand, explicit ? sim * r : sim, Double::sum);
                if (explicit) {
                    den.merge(cand, Math.abs(sim), Double::sum);
                }
                supportCount.merge(cand, 1, Integer::sum);
                if (sim > topSim.getOrDefault(cand, 0.0)) {
                    topSim.put(cand, sim);
                    topBaseItem.put(cand, matrix.itemIdAt(baseItem));
                }
            }
        }

        for (Map.Entry<Integer, Double> e : num.entrySet()) {
            int itemIdx = e.getKey();
            long resourceId = matrix.itemIdAt(itemIdx);
            if (exclude != null && exclude.contains(resourceId)) {
                continue;
            }
            double raw;
            if (explicit) {
                double d = den.getOrDefault(itemIdx, 0.0);
                if (d <= 0) {
                    continue;
                }
                raw = e.getValue() / d;
            } else {
                raw = e.getValue();
            }
            if (raw <= 0) {
                continue;
            }
            double prediction = Math.max(0.0, Math.min(5.0, raw));

            ScoredItem item = new ScoredItem();
            item.setResourceId(resourceId);
            item.setRawScore(prediction);
            item.getEvidence().put("supportCount", supportCount.getOrDefault(itemIdx, 0));
            item.getEvidence().put("topBaseResourceId", topBaseItem.get(itemIdx));
            item.getEvidence().put("topSim", topSim.getOrDefault(itemIdx, 0.0));
            item.getEvidence().put("commonUsers", countCommonUsers(matrix, itemIdx, u));
            item.getEvidence().put("collaborativeScore", raw);
            result.add(item);
        }
        return result;
    }

    private int countCommonUsers(RatingMatrix matrix, int itemIdx, int targetUser) {
        int[] candUsers = matrix.usersOfItem(itemIdx);
        int[] myItems = matrix.itemsOfUser(targetUser);
        int common = 0;
        for (int v : candUsers) {
            if (v == targetUser) {
                continue;
            }
            for (int it : myItems) {
                if (matrix.hasRating(v, it)) {
                    common++;
                    break;
                }
            }
        }
        return common;
    }
}