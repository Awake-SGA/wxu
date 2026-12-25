package com.wxu.edurecsys.recommender;

import com.wxu.edurecsys.config.RecProperties;
import com.wxu.edurecsys.entity.Resource;
import com.wxu.edurecsys.entity.ResourcePrerequisite;
import com.wxu.edurecsys.entity.Student;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 三路召回 + 加权融合 + 约束过滤 + 冷启动兜底 + 解释生成
 *
 * 融合方式：Rank-based Fusion（RRF）
 *   S(u,i) = Σ_x w_x · 1 / (K + rank_x(u,i))
 * 其中 rank_x 为资源 i 在第 x 路（UserCF / ItemCF / Content）候选中的名次；
 * RRF 对分数尺度差异不敏感，避免弱路候选被高权重放大。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class HybridFusionService {

    private static final int RRF_K = 60;

    private final RecProperties props;

    /** 融合结果 */
    public record FusionResult(
            Long resourceId, double score,
            RecAlgorithm algorithm, String reason,
            Double scoreUcf, Double scoreIcf, Double scoreCb,
            Map<String, Object> evidence
    ) {
    }

    /** 各路归一化后的候选组件（供融合与离线评测复用） */
    public static class Components {
        public final Map<Long, ScoredItem> ucf = new HashMap<>();
        public final Map<Long, ScoredItem> icf = new HashMap<>();
        public final Map<Long, ScoredItem> cb = new HashMap<>();
        public final List<ScoredItem> hot = new ArrayList<>();
    }

    /** 计算三路召回 + 热度，并赋予 RRF 排名分 */
    public Components computeComponents(RecModel model, Long studentId, Set<Long> exclude) {
        List<ScoredItem> ucfList = new UserCfRecommender(model).score(studentId, exclude);
        List<ScoredItem> icfList = new ItemCfRecommender(model).score(studentId, exclude);
        List<ScoredItem> cbList = new ContentRecommender(model).score(studentId, exclude);
        List<ScoredItem> hotList = new HotRecommender(model).score(studentId, exclude);

        SimilarityUtils.maxNormalize(ucfList);
        SimilarityUtils.maxNormalize(icfList);
        SimilarityUtils.maxNormalize(cbList);
        SimilarityUtils.minMaxNormalize(hotList);

        Components comps = new Components();
        mergeInto(comps.ucf, ucfList);
        mergeInto(comps.icf, icfList);
        mergeInto(comps.cb, cbList);
        comps.hot.addAll(hotList);
        return comps;
    }

    private void mergeInto(Map<Long, ScoredItem> map, List<ScoredItem> list) {
        for (ScoredItem item : list) {
            ScoredItem prev = map.get(item.getResourceId());
            if (prev == null || item.getRawScore() > prev.getRawScore()) {
                map.put(item.getResourceId(), item);
            }
        }
        // 对合并后的候选按 rawScore 排名，写入 rankScore = 1 / (RRF_K + rank)
        List<ScoredItem> sorted = new ArrayList<>(map.values());
        sorted.sort((a, b) -> Double.compare(b.getRawScore(), a.getRawScore()));
        for (int i = 0; i < sorted.size(); i++) {
            sorted.get(i).setRankScore(1.0 / (RRF_K + i + 1));
        }
    }

    /** 资源学科 subject（可能为逗号分隔多学科）是否包含学生专业 */
    private static boolean subjectMatchesMajor(String subject, String major) {
        String m = major.trim();
        if (m.isEmpty()) {
            return false;
        }
        for (String part : subject.split("[,，]")) {
            String s = part.trim();
            if (s.isEmpty()) {
                continue;
            }
            if (s.equals(m) || s.contains(m) || m.contains(s)) {
                return true;
            }
        }
        return false;
    }

    /** 按配置权重融合（线上/离线重建入口） */
    public List<FusionResult> recommend(RecModel model, Student student, Set<Long> learned,
                                        Map<Long, Resource> resourceMap,
                                        Map<Long, List<ResourcePrerequisite>> prereqMap,
                                        int topK) {
        Components comps = computeComponents(model, student.getId(), learned);
        RecProperties.Fusion f = props.getFusion();
        return fuse(model, comps, student, learned, resourceMap, prereqMap, topK,
                f.getAlpha(), f.getBeta(), f.getGamma(), true, true);
    }

    /** 可指定权重/开关的融合（离线评测与消融实验复用） */
    public List<FusionResult> fuse(RecModel model, Components comps, Student student,
                                   Set<Long> learned,
                                   Map<Long, Resource> resourceMap,
                                   Map<Long, List<ResourcePrerequisite>> prereqMap,
                                   int topK, double alpha, double beta, double gamma,
                                   boolean allowHotBackfill, boolean applyConstraints) {
        Map<Long, ScoredItem> ucfMap = comps.ucf;
        Map<Long, ScoredItem> icfMap = comps.icf;
        Map<Long, ScoredItem> cbMap = comps.cb;
        List<ScoredItem> hot = comps.hot;

        Set<Long> candidateIds = new HashSet<>();
        candidateIds.addAll(ucfMap.keySet());
        candidateIds.addAll(icfMap.keySet());
        candidateIds.addAll(cbMap.keySet());

        double sumW = alpha + beta + gamma;
        if (sumW > 0) {
            alpha /= sumW;
            beta /= sumW;
            gamma /= sumW;
        }

        Map<Long, double[]> scoreMatrix = new HashMap<>();
        for (Long rid : candidateIds) {
            ScoredItem u = ucfMap.get(rid);
            ScoredItem i = icfMap.get(rid);
            ScoredItem c = cbMap.get(rid);
            double su = u == null ? 0.0 : u.getNormScore();
            double si = i == null ? 0.0 : i.getNormScore();
            double sc = c == null ? 0.0 : c.getNormScore();
            double fused = alpha * su + beta * si + gamma * sc;
            scoreMatrix.put(rid, new double[]{fused, su, si, sc});
        }

        Map<Long, Double> scaled = new HashMap<>();
        for (Map.Entry<Long, double[]> e : scoreMatrix.entrySet()) {
            scaled.put(e.getKey(), e.getValue()[0]);
        }

        // 专业亲和加权：在融合分基础上对与本专业学科匹配的资源加权（仅影响排序，不改变解释通路）
        Set<Long> majorMatched = new HashSet<>();
        String major = student == null ? null : student.getMajor();
        if (major != null && !major.isBlank()) {
            RecProperties.MajorAffinity ma = props.getMajorAffinity();
            double maxFused = 0.0;
            for (double v : scaled.values()) {
                if (v > maxFused) {
                    maxFused = v;
                }
            }
            double injectScore = maxFused * ma.getInjectRatio();
            for (Map.Entry<Long, Resource> e : resourceMap.entrySet()) {
                Resource res = e.getValue();
                if (res == null || res.getSubject() == null) {
                    continue;
                }
                if (!subjectMatchesMajor(res.getSubject(), major)) {
                    continue;
                }
                Long rid = e.getKey();
                if (learned != null && learned.contains(rid)) {
                    continue;
                }
                majorMatched.add(rid);
                if (scaled.containsKey(rid)) {
                    scaled.put(rid, scaled.get(rid) * ma.getBoost());
                } else {
                    scaled.put(rid, injectScore);
                }
            }
        }
        if (applyConstraints) {
            ConstraintFilter filter = new ConstraintFilter(props.getConstraint());
            Map<Long, Double> filtered = filter.apply(scaled, student, learned, resourceMap, prereqMap);
            for (Long rid : new ArrayList<>(scaled.keySet())) {
                if (!filtered.containsKey(rid)) {
                    scaled.remove(rid);
                } else {
                    scaled.put(rid, filtered.get(rid));
                }
            }
        }

        List<Long> sorted = new ArrayList<>(scaled.keySet());
        sorted.sort((a, b) -> Double.compare(scaled.get(b), scaled.get(a)));

        List<FusionResult> results = new ArrayList<>();
        ExplanationGenerator explainer = new ExplanationGenerator();
        int limit = Math.min(topK, sorted.size());
        for (int idx = 0; idx < limit; idx++) {
            Long rid = sorted.get(idx);
            double[] arr = scoreMatrix.get(rid);
            if (arr == null) {
                // 专业亲和补入的资源：没有三路召回得分
                arr = new double[]{0.0, 0.0, 0.0, 0.0};
                scoreMatrix.put(rid, arr);
            }
            double su = arr[1], si = arr[2], sc = arr[3];
            double fused = scaled.get(rid);

            // 主导通路：取三路归一化得分中最强的一路（解释来源，不影响融合排序）
            RecAlgorithm dominant;
            Map<String, Object> evidence;
            boolean majorHit = majorMatched.contains(rid);
            if (cbMap.containsKey(rid) && sc >= si && sc >= su) {
                dominant = RecAlgorithm.CONTENT;
                evidence = cbMap.get(rid).getEvidence();
            } else if (icfMap.containsKey(rid) && si >= su) {
                dominant = RecAlgorithm.ITEM_CF;
                evidence = icfMap.get(rid).getEvidence();
            } else if (ucfMap.containsKey(rid)) {
                dominant = RecAlgorithm.USER_CF;
                evidence = ucfMap.get(rid).getEvidence();
            } else {
                dominant = RecAlgorithm.HOT;
                evidence = new HashMap<>();
            }

            String baseTitle = null;
            Object baseIdObj = evidence.get("topBaseResourceId");
            if (baseIdObj instanceof Long baseId) {
                baseTitle = model.resourceTitle(baseId);
            }
            String reason;
            if (majorHit && major != null && !major.isBlank()) {
                String baseReason = dominant == RecAlgorithm.HOT
                        ? null
                        : explainer.generate(dominant, evidence, model.resourceTitle(rid), baseTitle);
                reason = "与你专业「" + major + "」相关" +
                        (baseReason == null ? "的热门课程" : "，" + baseReason);
            } else {
                reason = explainer.generate(dominant, evidence, model.resourceTitle(rid), baseTitle);
            }

            results.add(new FusionResult(rid, fused, dominant, reason, su, si, sc, evidence));
        }

        if (allowHotBackfill && results.size() < topK && !hot.isEmpty()) {
            Set<Long> used = new HashSet<>();
            for (FusionResult r : results) {
                used.add(r.resourceId());
            }
            for (ScoredItem h : hot) {
                if (results.size() >= topK) {
                    break;
                }
                if (used.contains(h.getResourceId())) {
                    continue;
                }
                String reason = explainer.generate(RecAlgorithm.HOT, h.getEvidence(),
                        model.resourceTitle(h.getResourceId()), null);
                results.add(new FusionResult(h.getResourceId(), h.getNormScore(),
                        RecAlgorithm.HOT, reason, null, null, null, h.getEvidence()));
                used.add(h.getResourceId());
            }
        }

        // 两级排序：个性化项（非 HOT）在前按 score 降序；HOT 兜底项在后按热度降序
        results.sort((a, b) -> {
            boolean aHot = a.algorithm() == RecAlgorithm.HOT;
            boolean bHot = b.algorithm() == RecAlgorithm.HOT;
            if (aHot != bHot) {
                return aHot ? 1 : -1;
            }
            if (!aHot) {
                return Double.compare(b.score(), a.score());
            }
            return Double.compare(model.hotScore(b.resourceId()), model.hotScore(a.resourceId()));
        });
        return results;
    }
}