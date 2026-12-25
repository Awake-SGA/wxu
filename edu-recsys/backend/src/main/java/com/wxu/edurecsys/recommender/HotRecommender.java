package com.wxu.edurecsys.recommender;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * 热度兜底：基于带时间衰减的交互热度
 */
public class HotRecommender implements Recommender {

    private final RecModel model;

    public HotRecommender(RecModel model) {
        this.model = model;
    }

    @Override
    public RecAlgorithm type() {
        return RecAlgorithm.HOT;
    }

    @Override
    public List<ScoredItem> score(Long studentId, Set<Long> exclude) {
        List<ScoredItem> result = new ArrayList<>();
        for (var e : model.hotScores().entrySet()) {
            Long resourceId = e.getKey();
            double hot = e.getValue();
            if (hot <= 0) {
                continue;
            }
            if (exclude != null && exclude.contains(resourceId)) {
                continue;
            }
            ScoredItem item = new ScoredItem();
            item.setResourceId(resourceId);
            item.setRawScore(hot);
            item.getEvidence().put("interactionCount", model.interactionCount(resourceId));
            result.add(item);
        }
        result.sort((a, b) -> Double.compare(b.getRawScore(), a.getRawScore()));
        return result;
    }
}
