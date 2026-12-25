package com.wxu.edurecsys.service;

import com.wxu.edurecsys.config.RecProperties;
import com.wxu.edurecsys.dto.EvalMetrics;
import com.wxu.edurecsys.dto.EvaluationResult;
import com.wxu.edurecsys.dto.GridResult;
import com.wxu.edurecsys.entity.Behavior;
import com.wxu.edurecsys.entity.Resource;
import com.wxu.edurecsys.entity.ResourceConcept;
import com.wxu.edurecsys.entity.ResourcePrerequisite;
import com.wxu.edurecsys.entity.Student;
import com.wxu.edurecsys.repository.BehaviorRepository;
import com.wxu.edurecsys.repository.ResourceConceptRepository;
import com.wxu.edurecsys.repository.ResourcePrerequisiteRepository;
import com.wxu.edurecsys.repository.ResourceRepository;
import com.wxu.edurecsys.repository.StudentRepository;
import com.wxu.edurecsys.recommender.ContentModel;
import com.wxu.edurecsys.recommender.HotRecommender;
import com.wxu.edurecsys.recommender.HybridFusionService;
import com.wxu.edurecsys.recommender.RatingMatrix;
import com.wxu.edurecsys.recommender.RecModel;
import com.wxu.edurecsys.recommender.ScoredItem;
import com.wxu.edurecsys.recommender.SimilarityIndex;
import com.wxu.edurecsys.recommender.UserCfRecommender;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

/**
 * 离线评测：按行为时间做 80/20 切分，计算 P@K、R@K、NDCG@K、Coverage、Novelty
 * 对比：Random / Popular / UserCF / ItemCF / Content / Ours（融合）
 * 消融：Ours 去内容路 / 去约束过滤 / 去热度兜底
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class EvaluationService {

    private static final int DEFAULT_SEED = 2026;

    private final BehaviorRepository behaviorRepository;
    private final ResourceRepository resourceRepository;
    private final ResourceConceptRepository resourceConceptRepository;
    private final ResourcePrerequisiteRepository prerequisiteRepository;
    private final StudentRepository studentRepository;
    private final RecProperties props;

    public EvaluationResult run(int topK, int sampleUsers) {
        return run(topK, sampleUsers, props.getFusion().getAlpha(),
                props.getFusion().getBeta(), props.getFusion().getGamma());
    }

    public EvaluationResult run(int topK, int sampleUsers, double alpha, double beta, double gamma) {
        long t0 = System.currentTimeMillis();
        List<Behavior> allBehaviors = behaviorRepository.findAll();
        if (allBehaviors.isEmpty()) {
            throw new IllegalStateException("无行为数据，无法评测");
        }

        // ---------- 时间切分（前 80% 训练 / 后 20% 测试） ----------
        List<Behavior> sorted = new ArrayList<>(allBehaviors);
        sorted.sort(Comparator.comparing(b -> b.getCreatedAt() == null
                ? LocalDateTime.MIN : b.getCreatedAt()));
        int cutIdx = (int) Math.floor(sorted.size() * 0.8);
        LocalDateTime splitTime = sorted.get(Math.max(0, Math.min(cutIdx, sorted.size() - 1))).getCreatedAt();

        Map<Long, Set<Long>> trainByUser = new HashMap<>();
        Map<Long, Set<Long>> testByUser = new HashMap<>();
        int trainCount = 0, testCount = 0;
        for (Behavior b : allBehaviors) {
            if (b.getStudentId() == null || b.getResourceId() == null) {
                continue;
            }
            boolean isTrain = b.getCreatedAt() == null || !b.getCreatedAt().isAfter(splitTime);
            if (isTrain) {
                trainByUser.computeIfAbsent(b.getStudentId(), k -> new HashSet<>()).add(b.getResourceId());
                trainCount++;
            } else {
                testByUser.computeIfAbsent(b.getStudentId(), k -> new HashSet<>()).add(b.getResourceId());
                testCount++;
            }
        }
        List<Long> evalUsers = new ArrayList<>();
        for (Long uid : trainByUser.keySet()) {
            if (testByUser.containsKey(uid)) {
                evalUsers.add(uid);
            }
        }
        evalUsers.sort(Long::compareTo);
        if (sampleUsers > 0 && evalUsers.size() > sampleUsers) {
            Random rnd = new Random(DEFAULT_SEED);
            List<Long> shuffled = new ArrayList<>(evalUsers);
            java.util.Collections.shuffle(shuffled, rnd);
            evalUsers = new ArrayList<>(shuffled.subList(0, sampleUsers));
            evalUsers.sort(Long::compareTo);
        }
        log.info("Evaluation split: trainBehaviors={}, testBehaviors={}, splitTime={}, evalUsers={}",
                trainCount, testCount, splitTime, evalUsers.size());

        // ---------- 用训练集重建模型 ----------
        Map<Long, String> titles = new HashMap<>();
        List<Long> resourceIds = new ArrayList<>();
        for (Resource r : resourceRepository.findAll()) {
            titles.put(r.getId(), r.getTitle());
            if (r.getStatus() == null || r.getStatus() == 1) {
                resourceIds.add(r.getId());
            }
        }
        List<com.wxu.edurecsys.entity.Rating> trainRatings = new ArrayList<>();
        LocalDateTime now = LocalDateTime.now();
        for (var e : trainByUser.entrySet()) {
            for (Long rid : e.getValue()) {
                var rating = new com.wxu.edurecsys.entity.Rating();
                rating.setStudentId(e.getKey());
                rating.setResourceId(rid);
                rating.setScore(1.0);
                rating.setRefreshedAt(now);
                trainRatings.add(rating);
            }
        }
        RatingMatrix matrix = RatingMatrix.build(trainRatings, resourceIds);
        SimilarityIndex simIndex = SimilarityIndex.build(matrix,
                props.getNeighborSize(), props.getShrinkageLambda(), props.getMinCoOccurrence());
        // 内容模型用全量关联（资源固有属性，不算信息泄漏）
        ContentModel contentModel = ContentModel.build(resourceConceptRepository.findAll(), resourceIds);
        Map<Long, String> conceptNames = new HashMap<>();
        resourceConceptRepository.findAll();
        // concept 名从仓库读（只为解释生成，评测不使用）
        // 热度基于训练集交互频次（时间衰减用 splitTime 作为"当前时间"）
        Map<Long, Double> trainHot = new HashMap<>();
        double tauDays = Math.max(props.getHot().getTauDays(), 1);
        for (Behavior b : allBehaviors) {
            if (b.getStudentId() == null || b.getResourceId() == null) {
                continue;
            }
            if (b.getCreatedAt() == null || !b.getCreatedAt().isAfter(splitTime)) {
                LocalDateTime t = b.getCreatedAt() == null ? splitTime : b.getCreatedAt();
                double days = Math.max(0.0, java.time.Duration.between(t, splitTime).toHours() / 24.0);
                trainHot.merge(b.getResourceId(), Math.exp(-days / tauDays), Double::sum);
            }
        }
        // 流行度（用于 Novelty）：训练集交互次数 / 总交互次数
        Map<Long, Integer> popCount = new HashMap<>();
        for (var e : trainByUser.entrySet()) {
            for (Long rid : e.getValue()) {
                popCount.merge(rid, 1, Integer::sum);
            }
        }
        RecModel model = new RecModel(matrix, simIndex, contentModel, trainHot, titles, conceptNames);

        Map<Long, Resource> resourceMap = new HashMap<>();
        for (Resource r : resourceRepository.findAll()) {
            resourceMap.put(r.getId(), r);
        }
        Map<Long, List<ResourcePrerequisite>> prereqMap = new HashMap<>();
        for (ResourcePrerequisite p : prerequisiteRepository.findAll()) {
            prereqMap.computeIfAbsent(p.getResourceId(), k -> new ArrayList<>()).add(p);
        }

        // ---------- 各方法评测 ----------
        Map<String, MethodAcc> accs = new LinkedHashMap<>();
        for (String m : List.of("Random", "Popular", "UserCF", "ItemCF", "Content", "Ours",
                "Ours-Content", "Ours-Constraints", "Ours-HotBackfill")) {
            accs.put(m, new MethodAcc());
        }

        HybridFusionService fusion = new HybridFusionService(props);
        UserCfRecommender userCf = new UserCfRecommender(model);
        com.wxu.edurecsys.recommender.ItemCfRecommender itemCf = new com.wxu.edurecsys.recommender.ItemCfRecommender(model);
        com.wxu.edurecsys.recommender.ContentRecommender contentRec = new com.wxu.edurecsys.recommender.ContentRecommender(model);
        HotRecommender hotRec = new HotRecommender(model);

        List<Long> allResourceIds = new ArrayList<>(resourceIds);
        java.util.Collections.sort(allResourceIds);
        Random random = new Random(DEFAULT_SEED);

        for (Long uid : evalUsers) {
            Set<Long> trainItems = trainByUser.getOrDefault(uid, Set.of());
            Set<Long> testItems = testByUser.getOrDefault(uid, Set.of());
            if (testItems.isEmpty()) {
                continue;
            }
            Student student = studentRepository.findById(uid).orElse(null);
            if (student == null) {
                student = new Student();
                student.setId(uid);
            }

            // 组件只算一次，多种方法复用
            HybridFusionService.Components comps = fusion.computeComponents(model, uid, trainItems);

            // Random
            List<Long> randomRecs = new ArrayList<>();
            Set<Long> excluded = new HashSet<>(trainItems);
            int guard = 0;
            while (randomRecs.size() < topK && randomRecs.size() < allResourceIds.size() && guard++ < 1000) {
                Long rid = allResourceIds.get(random.nextInt(allResourceIds.size()));
                if (excluded.add(rid)) {
                    randomRecs.add(rid);
                }
            }
            accs.get("Random").add(randomRecs, testItems, popCount, trainCount);

            // Popular
            List<ScoredItem> hotCandidates = hotRec.score(uid, trainItems);
            List<Long> popularRecs = new ArrayList<>();
            for (int i = 0; i < Math.min(topK, hotCandidates.size()); i++) {
                popularRecs.add(hotCandidates.get(i).getResourceId());
            }
            accs.get("Popular").add(popularRecs, testItems, popCount, trainCount);

            // UserCF
            accs.get("UserCF").add(topIds(userCf.score(uid, trainItems), topK), testItems, popCount, trainCount);
            // ItemCF
            accs.get("ItemCF").add(topIds(itemCf.score(uid, trainItems), topK), testItems, popCount, trainCount);
            // Content
            accs.get("Content").add(topIds(contentRec.score(uid, trainItems), topK), testItems, popCount, trainCount);

            // Ours（融合 + 约束 + 兜底）
            List<Long> ours = fusion.fuse(model, comps, student, trainItems, resourceMap, prereqMap,
                    topK, alpha, beta, gamma, true, true).stream().map(HybridFusionService.FusionResult::resourceId).toList();
            accs.get("Ours").add(ours, testItems, popCount, trainCount);

            // 消融 1：去内容路
            List<Long> noContent = fusion.fuse(model, comps, student, trainItems, resourceMap, prereqMap,
                    topK, alpha, beta, 0.0, true, true).stream().map(HybridFusionService.FusionResult::resourceId).toList();
            accs.get("Ours-Content").add(noContent, testItems, popCount, trainCount);

            // 消融 2：去约束过滤
            List<Long> noConstraints = fusion.fuse(model, comps, student, trainItems, resourceMap, prereqMap,
                    topK, alpha, beta, gamma, true, false).stream().map(HybridFusionService.FusionResult::resourceId).toList();
            accs.get("Ours-Constraints").add(noConstraints, testItems, popCount, trainCount);

            // 消融 3：去热度兜底
            List<Long> noHot = fusion.fuse(model, comps, student, trainItems, resourceMap, prereqMap,
                    topK, alpha, beta, gamma, false, true).stream().map(HybridFusionService.FusionResult::resourceId).toList();
            accs.get("Ours-HotBackfill").add(noHot, testItems, popCount, trainCount);
        }

        // ---------- 汇总 ----------
        EvaluationResult result = new EvaluationResult();
        result.setGeneratedAt(LocalDateTime.now().format(DateTimeFormatter.ISO_LOCAL_DATE_TIME));
        result.setTopK(topK);
        result.setTrainUsers(trainByUser.size());
        result.setTestUsers(evalUsers.size());
        result.setTrainBehaviors(trainCount);
        result.setTestBehaviors(testCount);
        result.setSplitTime(splitTime == null ? null : splitTime.toString());
        for (var e : accs.entrySet()) {
            result.getMethods().put(e.getKey(), e.getValue().toMetrics(resourceIds.size(), e.getKey()));
        }
        log.info("Evaluation done in {} ms", System.currentTimeMillis() - t0);
        return result;
    }

    /**
     * 融合权重网格搜索（α + β + γ = 1，步长 step）
     * 为避免重复计算各通路，每个测试用户的分量表只算一次后缓存
     */
    public GridResult gridSearch(int topK, int sampleUsers, double step) {
        long t0 = System.currentTimeMillis();
        // 与 run() 相同的切分与训练模型
        List<Behavior> allBehaviors = behaviorRepository.findAll();
        List<Behavior> sorted = new ArrayList<>(allBehaviors);
        sorted.sort(Comparator.comparing(b -> b.getCreatedAt() == null ? LocalDateTime.MIN : b.getCreatedAt()));
        int cutIdx = (int) Math.floor(sorted.size() * 0.8);
        LocalDateTime splitTime = sorted.get(Math.max(0, Math.min(cutIdx, sorted.size() - 1))).getCreatedAt();

        Map<Long, Set<Long>> trainByUser = new HashMap<>();
        Map<Long, Set<Long>> testByUser = new HashMap<>();
        int trainCount = 0;
        for (Behavior b : allBehaviors) {
            if (b.getStudentId() == null || b.getResourceId() == null) {
                continue;
            }
            boolean isTrain = b.getCreatedAt() == null || !b.getCreatedAt().isAfter(splitTime);
            if (isTrain) {
                trainByUser.computeIfAbsent(b.getStudentId(), k -> new HashSet<>()).add(b.getResourceId());
                trainCount++;
            } else {
                testByUser.computeIfAbsent(b.getStudentId(), k -> new HashSet<>()).add(b.getResourceId());
            }
        }
        List<Long> evalUsers = new ArrayList<>();
        for (Long uid : trainByUser.keySet()) {
            if (testByUser.containsKey(uid)) {
                evalUsers.add(uid);
            }
        }
        evalUsers.sort(Long::compareTo);
        if (sampleUsers > 0 && evalUsers.size() > sampleUsers) {
            Random rnd = new Random(DEFAULT_SEED);
            List<Long> shuffled = new ArrayList<>(evalUsers);
            java.util.Collections.shuffle(shuffled, rnd);
            evalUsers = new ArrayList<>(shuffled.subList(0, sampleUsers));
            evalUsers.sort(Long::compareTo);
        }

        Map<Long, String> titles = new HashMap<>();
        List<Long> resourceIds = new ArrayList<>();
        for (Resource r : resourceRepository.findAll()) {
            titles.put(r.getId(), r.getTitle());
            if (r.getStatus() == null || r.getStatus() == 1) {
                resourceIds.add(r.getId());
            }
        }
        List<com.wxu.edurecsys.entity.Rating> trainRatings = new ArrayList<>();
        LocalDateTime now = LocalDateTime.now();
        for (var e : trainByUser.entrySet()) {
            for (Long rid : e.getValue()) {
                var rating = new com.wxu.edurecsys.entity.Rating();
                rating.setStudentId(e.getKey());
                rating.setResourceId(rid);
                rating.setScore(1.0);
                rating.setRefreshedAt(now);
                trainRatings.add(rating);
            }
        }
        RatingMatrix matrix = RatingMatrix.build(trainRatings, resourceIds);
        SimilarityIndex simIndex = SimilarityIndex.build(matrix,
                props.getNeighborSize(), props.getShrinkageLambda(), props.getMinCoOccurrence());
        ContentModel contentModel = ContentModel.build(resourceConceptRepository.findAll(), resourceIds);
        Map<Long, String> conceptNames = new HashMap<>();
        Map<Long, Double> trainHot = new HashMap<>();
        double tauDays = Math.max(props.getHot().getTauDays(), 1);
        for (Behavior b : allBehaviors) {
            if (b.getCreatedAt() == null || !b.getCreatedAt().isAfter(splitTime)) {
                LocalDateTime t = b.getCreatedAt() == null ? splitTime : b.getCreatedAt();
                double days = Math.max(0.0, java.time.Duration.between(t, splitTime).toHours() / 24.0);
                trainHot.merge(b.getResourceId(), Math.exp(-days / tauDays), Double::sum);
            }
        }
        Map<Long, Integer> popCount = new HashMap<>();
        for (var e : trainByUser.entrySet()) {
            for (Long rid : e.getValue()) {
                popCount.merge(rid, 1, Integer::sum);
            }
        }
        RecModel model = new RecModel(matrix, simIndex, contentModel, trainHot, titles, conceptNames);
        Map<Long, Resource> resourceMap = new HashMap<>();
        for (Resource r : resourceRepository.findAll()) {
            resourceMap.put(r.getId(), r);
        }
        Map<Long, List<ResourcePrerequisite>> prereqMap = new HashMap<>();
        for (ResourcePrerequisite p : prerequisiteRepository.findAll()) {
            prereqMap.computeIfAbsent(p.getResourceId(), k -> new ArrayList<>()).add(p);
        }
        HybridFusionService fusion = new HybridFusionService(props);

        // 每个测试用户缓存组件（每路只保留 Top 100，控内存）
        final int CACHE_LIMIT = 100;
        Map<Long, HybridFusionService.Components> cachedComponents = new HashMap<>();
        Map<Long, Student> studentCache = new HashMap<>();
        Map<Long, Set<Long>> trainCache = new HashMap<>();
        for (Long uid : evalUsers) {
            Set<Long> trainItems = trainByUser.getOrDefault(uid, Set.of());
            if (testByUser.getOrDefault(uid, Set.of()).isEmpty()) {
                continue;
            }
            trainCache.put(uid, trainItems);
            Student s = studentRepository.findById(uid).orElse(null);
            if (s == null) {
                s = new Student();
                s.setId(uid);
            }
            studentCache.put(uid, s);
            HybridFusionService.Components full = fusion.computeComponents(model, uid, trainItems);
            HybridFusionService.Components slim = new HybridFusionService.Components();
            trimToTop(full.ucf, slim.ucf, CACHE_LIMIT);
            trimToTop(full.icf, slim.icf, CACHE_LIMIT);
            trimToTop(full.cb, slim.cb, CACHE_LIMIT);
            slim.hot.addAll(full.hot.subList(0, Math.min(CACHE_LIMIT, full.hot.size())));
            cachedComponents.put(uid, slim);
        }

        GridResult grid = new GridResult();
        grid.setTopK(topK);
        grid.setSampleUsers(evalUsers.size());
        int steps = (int) Math.round(1.0 / step);
        for (int i = 0; i <= steps; i++) {
            for (int j = 0; j <= steps - i; j++) {
                int k = steps - i - j;
                double alpha = i * step, beta = j * step, gamma = k * step;
                MethodAcc acc = new MethodAcc();
                for (Long uid : cachedComponents.keySet()) {
                    List<Long> recs = fusion.fuse(model, cachedComponents.get(uid),
                            studentCache.get(uid), trainCache.get(uid), resourceMap, prereqMap,
                            topK, alpha, beta, gamma, true, true)
                            .stream().map(HybridFusionService.FusionResult::resourceId).toList();
                    acc.add(recs, testByUser.get(uid), popCount, trainCount);
                }
                EvalMetrics m = acc.toMetrics(resourceIds.size(), "grid");
                GridResult.Item item = new GridResult.Item();
                item.setAlpha(alpha);
                item.setBeta(beta);
                item.setGamma(gamma);
                item.setPrecision(m.getPrecision());
                item.setRecall(m.getRecall());
                item.setNdcg(m.getNdcg());
                item.setCoverage(m.getCoverage());
                item.setNovelty(m.getNovelty());
                grid.getItems().add(item);
            }
        }
        grid.getItems().sort((a, b) -> Double.compare(b.getNdcg(), a.getNdcg()));
        log.info("Grid search done: users={}, combos={}, cost={}ms",
                cachedComponents.size(), grid.getItems().size(), System.currentTimeMillis() - t0);
        return grid;
    }

    private void trimToTop(Map<Long, ScoredItem> src, Map<Long, ScoredItem> dst, int limit) {
        List<ScoredItem> list = new ArrayList<>(src.values());
        list.sort((a, b) -> Double.compare(b.getRawScore(), a.getRawScore()));
        for (int i = 0; i < Math.min(limit, list.size()); i++) {
            ScoredItem it = list.get(i);
            dst.put(it.getResourceId(), it);
        }
    }

    private List<Long> topIds(List<ScoredItem> items, int k) {
        List<ScoredItem> copy = new ArrayList<>(items);
        copy.sort((a, b) -> Double.compare(b.getRawScore(), a.getRawScore()));
        List<Long> ids = new ArrayList<>();
        for (int i = 0; i < Math.min(k, copy.size()); i++) {
            ids.add(copy.get(i).getResourceId());
        }
        return ids;
    }

    /** 单方法累加器 */
    private static class MethodAcc {
        private int users;
        private double precisionSum;
        private double recallSum;
        private double ndcgSum;
        private long recCount;
        private final Set<Long> recommendedItems = new HashSet<>();
        private double noveltySum;
        private long noveltyCount;

        void add(List<Long> recs, Set<Long> truth, Map<Long, Integer> popCount, int totalTrain) {
            users++;
            recCount += recs.size();
            for (Long rid : recs) {
                recommendedItems.add(rid);
            }
            int hits = 0;
            double dcg = 0.0;
            Set<Long> hitSet = new HashSet<>();
            for (int i = 0; i < recs.size(); i++) {
                Long rid = recs.get(i);
                boolean hit = truth.contains(rid);
                if (hit) {
                    hits++;
                    hitSet.add(rid);
                    dcg += 1.0 / (Math.log(i + 2) / Math.log(2));
                }
                // Novelty: -log2(p)
                int pc = popCount.getOrDefault(rid, 0);
                double p = totalTrain == 0 ? 1e-9 : Math.max((double) pc / totalTrain, 1e-9);
                noveltySum += -Math.log(p) / Math.log(2);
                noveltyCount++;
            }
            precisionSum += recs.isEmpty() ? 0 : (double) hits / recs.size();
            recallSum += truth.isEmpty() ? 0 : (double) hits / truth.size();
            // IDCG：理想情况下 min(truth.size, recs.size) 个命中排在最前
            int idealHits = Math.min(truth.size(), recs.size());
            double idcg = 0.0;
            for (int i = 0; i < idealHits; i++) {
                idcg += 1.0 / (Math.log(i + 2) / Math.log(2));
            }
            ndcgSum += idcg == 0 ? 0 : dcg / idcg;
        }

        EvalMetrics toMetrics(int totalResources, String method) {
            EvalMetrics m = new EvalMetrics();
            m.setMethod(method);
            m.setUserCount(users);
            m.setRecommendationCount(recCount);
            m.setPrecision(users == 0 ? 0 : precisionSum / users);
            m.setRecall(users == 0 ? 0 : recallSum / users);
            m.setNdcg(users == 0 ? 0 : ndcgSum / users);
            m.setCoverage(totalResources == 0 ? 0 : (double) recommendedItems.size() / totalResources);
            m.setNovelty(noveltyCount == 0 ? 0 : noveltySum / noveltyCount);
            return m;
        }
    }
}
