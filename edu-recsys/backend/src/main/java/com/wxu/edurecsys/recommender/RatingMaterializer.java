package com.wxu.edurecsys.recommender;

import com.wxu.edurecsys.config.RecProperties;
import com.wxu.edurecsys.entity.Behavior;
import com.wxu.edurecsys.entity.Rating;
import com.wxu.edurecsys.repository.BehaviorRepository;
import com.wxu.edurecsys.repository.RatingRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 行为 -> 评分合成（物化到 rating 表）
 *
 * r(u,i) = min(5, sum_b w_b * f_b(behavior))
 * 当前数据只有 ENROLL 行为，f = 1.0，评分 = w_enroll = 1.0（二元隐式反馈）
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class RatingMaterializer {

    private final BehaviorRepository behaviorRepository;
    private final RatingRepository ratingRepository;
    private final RecProperties props;

    @Transactional
    public int materializeAll() {
        List<Behavior> all = behaviorRepository.findAll();
        Map<String, Double> acc = new HashMap<>();
        for (Behavior b : all) {
            Long sid = b.getStudentId();
            Long rid = b.getResourceId();
            if (sid == null || rid == null) {
                continue;
            }
            double w = weightOf(b.getAction());
            double val = b.getValue() == null ? 1.0 : b.getValue();
            double contribution = w * val;
            String key = sid + ":" + rid;
            acc.merge(key, contribution, Double::sum);
        }

        List<Rating> ratings = new ArrayList<>(acc.size());
        LocalDateTime now = LocalDateTime.now();
        for (Map.Entry<String, Double> e : acc.entrySet()) {
            String[] parts = e.getKey().split(":");
            Rating r = new Rating();
            r.setStudentId(Long.valueOf(parts[0]));
            r.setResourceId(Long.valueOf(parts[1]));
            r.setScore(Math.min(5.0, Math.max(0.0, e.getValue())));
            r.setRefreshedAt(now);
            ratings.add(r);
        }

        ratingRepository.deleteAllInBatch();
        ratingRepository.saveAll(ratings);
        log.info("RatingMaterializer: {} behaviors -> {} ratings", all.size(), ratings.size());
        return ratings.size();
    }

    /**
     * 实时合成单个学生的评分（用于实时推荐，保证取消/新增行为立即生效，不依赖离线重建）
     */
    @Transactional(readOnly = true)
    public Map<Long, Double> materializeForStudent(Long studentId) {
        List<Behavior> behaviors = behaviorRepository.findByStudentId(studentId);
        Map<Long, Double> acc = new HashMap<>();
        for (Behavior b : behaviors) {
            Long rid = b.getResourceId();
            if (rid == null) {
                continue;
            }
            double w = weightOf(b.getAction());
            double val = b.getValue() == null ? 1.0 : b.getValue();
            acc.merge(rid, w * val, Double::sum);
        }
        acc.replaceAll((k, v) -> Math.min(5.0, Math.max(0.0, v)));
        return acc;
    }

    private double weightOf(String action) {
        if (action == null) {
            return 1.0;
        }
        RecProperties.BehaviorWeight bw = props.getBehaviorWeight();
        return switch (action.toUpperCase()) {
            case "ENROLL" -> bw.getEnroll();
            case "PLAY" -> bw.getPlay();
            case "ANSWER" -> bw.getAnswer();
            case "FAVORITE" -> bw.getFavorite();
            default -> 1.0;
        };
    }
}
