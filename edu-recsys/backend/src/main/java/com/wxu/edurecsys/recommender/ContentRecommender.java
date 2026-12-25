package com.wxu.edurecsys.recommender;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 内容推荐：基于知识点的 TF-IDF 向量余弦相似度
 * 学生画像 = 已交互资源知识点向量的加权平均
 */
public class ContentRecommender implements Recommender {

    private final RecModel model;

    public ContentRecommender(RecModel model) {
        this.model = model;
    }

    @Override
    public RecAlgorithm type() {
        return RecAlgorithm.CONTENT;
    }

    @Override
    public List<ScoredItem> score(Long studentId, Set<Long> exclude) {
        RatingMatrix matrix = model.ratingMatrix();
        ContentModel content = model.contentModel();
        List<ScoredItem> result = new ArrayList<>();
        if (content == null || content.resourceCount() == 0) {
            return result;
        }
        int u = matrix.userIndexOf(studentId);
        if (u < 0) {
            return result;
        }
        int[] ratedItems = matrix.itemsOfUser(u);
        if (ratedItems.length == 0) {
            return result;
        }

        // 构建学生知识点画像（各资源向量加权求和后归一化）
        Map<Integer, Double> profile = new HashMap<>();
        for (int itemIdx : ratedItems) {
            int resIdx = content.resourceIndexOf(matrix.itemIdAt(itemIdx));
            if (resIdx < 0) {
                continue;
            }
            int[] cs = content.conceptsOfResource(resIdx);
            double[] ws = content.weightsOfResource(resIdx);
            for (int k = 0; k < cs.length; k++) {
                profile.merge(cs[k], ws[k], Double::sum);
            }
        }
        double norm = 0.0;
        for (double v : profile.values()) {
            norm += v * v;
        }
        norm = Math.sqrt(norm);
        if (norm <= 0) {
            return result;
        }
        Map<Integer, Double> normProfile = new HashMap<>();
        for (Map.Entry<Integer, Double> e : profile.entrySet()) {
            normProfile.put(e.getKey(), e.getValue() / norm);
        }

        // 倒排累积候选资源得分
        Map<Integer, Double> scoreMap = new HashMap<>();
        Map<Integer, Double> bestHit = new HashMap<>();
        Map<Integer, Integer> bestConcept = new HashMap<>();
        for (Map.Entry<Integer, Double> e : normProfile.entrySet()) {
            int conceptIdx = e.getKey();
            double pw = e.getValue();
            int[] resList = content.resourcesOfConcept(conceptIdx);
            double[] resWeights = content.weightsOfConcept(conceptIdx);
            for (int k = 0; k < resList.length; k++) {
                int resIdx = resList[k];
                double contribution = pw * resWeights[k];
                scoreMap.merge(resIdx, contribution, Double::sum);
                if (contribution > bestHit.getOrDefault(resIdx, 0.0)) {
                    bestHit.put(resIdx, contribution);
                    bestConcept.put(resIdx, conceptIdx);
                }
            }
        }

        for (Map.Entry<Integer, Double> e : scoreMap.entrySet()) {
            int resIdx = e.getKey();
            long resourceId = content.resourceIdAt(resIdx);
            if (exclude != null && exclude.contains(resourceId)) {
                continue;
            }
            int itemIdx = matrix.itemIndexOf(resourceId);
            if (itemIdx >= 0 && u >= 0 && matrix.hasRating(u, itemIdx)) {
                continue;
            }
            ScoredItem item = new ScoredItem();
            item.setResourceId(resourceId);
            item.setRawScore(e.getValue());
            Integer bestC = bestConcept.get(resIdx);
            if (bestC != null) {
                Long conceptId = content.conceptIdAt(bestC);
                item.getEvidence().put("topConceptId", conceptId);
                String conceptName = model.conceptName(conceptId);
                if (conceptName != null) {
                    item.getEvidence().put("topConceptName", conceptName);
                }
                item.getEvidence().put("topConceptHit", bestHit.get(resIdx));
            }
            result.add(item);
        }
        return result;
    }
}
