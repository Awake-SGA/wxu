package com.wxu.edurecsys.recommender;

import com.wxu.edurecsys.config.RecProperties;
import com.wxu.edurecsys.entity.Behavior;
import com.wxu.edurecsys.entity.Concept;
import com.wxu.edurecsys.entity.Rating;
import com.wxu.edurecsys.entity.Resource;
import com.wxu.edurecsys.entity.ResourceConcept;
import com.wxu.edurecsys.repository.BehaviorRepository;
import com.wxu.edurecsys.repository.ConceptRepository;
import com.wxu.edurecsys.repository.RatingRepository;
import com.wxu.edurecsys.repository.ResourceConceptRepository;
import com.wxu.edurecsys.repository.ResourceRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 离线推荐模型构建与缓存
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class RecModelService {

    private final RatingRepository ratingRepository;
    private final ResourceRepository resourceRepository;
    private final ResourceConceptRepository resourceConceptRepository;
    private final ConceptRepository conceptRepository;
    private final BehaviorRepository behaviorRepository;
    private final RecProperties props;

    private volatile RecModel model;

    public RecModel getModel() {
        RecModel m = model;
        if (m == null) {
            synchronized (this) {
                if (model == null) {
                    model = build();
                }
                m = model;
            }
        }
        return m;
    }

    public synchronized RecModel rebuild() {
        RecModel m = build();
        this.model = m;
        return m;
    }

    public RecModel build() {
        long t0 = System.currentTimeMillis();
        List<Resource> resources = resourceRepository.findAll();
        List<Long> resourceIds = resources.stream().map(Resource::getId).toList();
        Map<Long, String> titles = new HashMap<>();
        for (Resource r : resources) {
            titles.put(r.getId(), r.getTitle());
        }

        List<Rating> ratings = ratingRepository.findAll();
        RatingMatrix matrix = RatingMatrix.build(ratings, resourceIds);
        SimilarityIndex simIndex = SimilarityIndex.build(matrix,
                props.getNeighborSize(), props.getShrinkageLambda(), props.getMinCoOccurrence());

        List<ResourceConcept> rcLinks = resourceConceptRepository.findAll();
        ContentModel contentModel = ContentModel.build(rcLinks, resourceIds);

        List<Concept> concepts = conceptRepository.findAll();
        Map<Long, String> conceptNames = new HashMap<>();
        for (Concept c : concepts) {
            conceptNames.put(c.getId(), c.getName());
        }

        Map<Long, Double> hotScores = buildHotScores();
        RecModel built = new RecModel(matrix, simIndex, contentModel, hotScores, titles, conceptNames);
        log.info("RecModel built: users={}, items={}, ratings={}, concepts={}, links={} in {} ms",
                matrix.userCount(), matrix.itemCount(), matrix.totalRatings(),
                contentModel.conceptCount(), rcLinks.size(), System.currentTimeMillis() - t0);
        return built;
    }

    private Map<Long, Double> buildHotScores() {
        List<Behavior> behaviors = behaviorRepository.findAll();
        double tauDays = Math.max(props.getHot().getTauDays(), 1);
        LocalDateTime now = LocalDateTime.now();
        Map<Long, Double> hot = new HashMap<>();
        for (Behavior b : behaviors) {
            if (b.getResourceId() == null) {
                continue;
            }
            LocalDateTime t = b.getCreatedAt() == null ? now : b.getCreatedAt();
            double days = Math.max(0.0, Duration.between(t, now).toHours() / 24.0);
            double decay = Math.exp(-days / tauDays);
            hot.merge(b.getResourceId(), decay, Double::sum);
        }
        return hot;
    }
}
