package com.wxu.edurecsys.recommender;

import java.util.HashMap;
import java.util.Map;

/**
 * 离线计算得到的推荐模型（相似度索引 + 内容模型 + 热度统计 + 名称字典）
 */
public class RecModel {

    private final RatingMatrix ratingMatrix;
    private final SimilarityIndex similarityIndex;
    private final ContentModel contentModel;
    private final Map<Long, Double> hotScores;
    private final Map<Long, String> resourceTitles;
    private final Map<Long, String> conceptNames;

    public RecModel(RatingMatrix ratingMatrix, SimilarityIndex similarityIndex,
                    ContentModel contentModel, Map<Long, Double> hotScores,
                    Map<Long, String> resourceTitles, Map<Long, String> conceptNames) {
        this.ratingMatrix = ratingMatrix;
        this.similarityIndex = similarityIndex;
        this.contentModel = contentModel;
        this.hotScores = hotScores == null ? new HashMap<>() : hotScores;
        this.resourceTitles = resourceTitles == null ? new HashMap<>() : resourceTitles;
        this.conceptNames = conceptNames == null ? new HashMap<>() : conceptNames;
    }

    public RatingMatrix ratingMatrix() {
        return ratingMatrix;
    }

    public SimilarityIndex similarityIndex() {
        return similarityIndex;
    }

    public ContentModel contentModel() {
        return contentModel;
    }

    public Map<Long, Double> hotScores() {
        return hotScores;
    }

    public double hotScore(Long resourceId) {
        return hotScores.getOrDefault(resourceId, 0.0);
    }

    public String resourceTitle(Long resourceId) {
        return resourceTitles.get(resourceId);
    }

    public String conceptName(Long conceptId) {
        return conceptNames.get(conceptId);
    }

    /** 以新的评分矩阵与相似度索引构造模型（共用内容模型、热度与字典） */
    public RecModel withMatrixAndIndex(RatingMatrix newMatrix, SimilarityIndex newIndex) {
        return new RecModel(newMatrix, newIndex, contentModel, hotScores, resourceTitles, conceptNames);
    }

    public int interactionCount(Long resourceId) {
        int itemIdx = ratingMatrix.itemIndexOf(resourceId);
        if (itemIdx < 0) {
            return 0;
        }
        return ratingMatrix.usersOfItem(itemIdx).length;
    }
}
