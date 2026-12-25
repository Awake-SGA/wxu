package com.wxu.edurecsys.service;

import com.wxu.edurecsys.config.RecProperties;
import com.wxu.edurecsys.dto.RecommendationResponse;
import com.wxu.edurecsys.dto.RecommendationStats;
import com.wxu.edurecsys.entity.Recommendation;
import com.wxu.edurecsys.entity.Resource;
import com.wxu.edurecsys.entity.ResourcePrerequisite;
import com.wxu.edurecsys.entity.Student;
import com.wxu.edurecsys.entity.Teacher;
import com.wxu.edurecsys.repository.RecommendationRepository;
import com.wxu.edurecsys.repository.ResourcePrerequisiteRepository;
import com.wxu.edurecsys.repository.ResourceRepository;
import com.wxu.edurecsys.repository.StudentRepository;
import com.wxu.edurecsys.repository.TeacherRepository;
import com.wxu.edurecsys.repository.BehaviorRepository;
import com.wxu.edurecsys.recommender.ContentModel;
import com.wxu.edurecsys.recommender.HybridFusionService;
import com.wxu.edurecsys.recommender.Neighbor;
import com.wxu.edurecsys.recommender.RatingMaterializer;
import com.wxu.edurecsys.recommender.RatingMatrix;
import com.wxu.edurecsys.recommender.RecAlgorithm;
import com.wxu.edurecsys.recommender.RecModel;
import com.wxu.edurecsys.recommender.RecModelService;
import com.wxu.edurecsys.recommender.SimilarityIndex;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Slf4j
@Service
@RequiredArgsConstructor
public class RecommendationService {

    private final RecModelService modelService;
    private final RatingMaterializer ratingMaterializer;
    private final HybridFusionService fusionService;
    private final RecommendationRepository recommendationRepository;
    private final StudentRepository studentRepository;
    private final ResourceRepository resourceRepository;
    private final ResourcePrerequisiteRepository prerequisiteRepository;
    private final TeacherRepository teacherRepository;
    private final BehaviorRepository behaviorRepository;
    private final RecProperties props;

    /**
     * 离线重建：行为->评分 + 模型 + 为所有学生生成推荐落表
     */
    @Transactional
    public RecommendationStats rebuildAll() {
        long t0 = System.currentTimeMillis();
        int ratingCount = ratingMaterializer.materializeAll();
        RecModel model = modelService.rebuild();
        List<Student> students = studentRepository.findAll();
        Map<Long, Resource> resourceMap = loadResourceMap();
        Map<Long, List<ResourcePrerequisite>> prereqMap = loadPrereqMap();

        recommendationRepository.deleteAllInBatch();

        LocalDate batchDate = LocalDate.now();
        LocalDateTime now = LocalDateTime.now();
        List<Recommendation> toSave = new ArrayList<>();
        int explainCount = 0;
        Set<Long> coveredResources = new HashSet<>();

        for (Student s : students) {
            Set<Long> learned = learnedSet(model, s.getId());
            List<HybridFusionService.FusionResult> results =
                    fusionService.recommend(model, s, learned, resourceMap, prereqMap, props.getTopK());
            int rank = 1;
            for (var r : results) {
                Recommendation rec = new Recommendation();
                rec.setStudentId(s.getId());
                rec.setResourceId(r.resourceId());
                rec.setScore(r.score());
                rec.setRankNo(rank++);
                rec.setAlgorithm(r.algorithm().name());
                rec.setReason(r.reason());
                rec.setScoreUcf(r.scoreUcf());
                rec.setScoreIcf(r.scoreIcf());
                rec.setScoreCb(r.scoreCb());
                rec.setBatchDate(batchDate);
                rec.setCreatedAt(now);
                toSave.add(rec);
                if (r.reason() != null && !r.reason().isBlank()) {
                    explainCount++;
                }
                coveredResources.add(r.resourceId());
            }
            if (toSave.size() >= 2000) {
                recommendationRepository.saveAll(toSave);
                toSave.clear();
            }
        }
        if (!toSave.isEmpty()) {
            recommendationRepository.saveAll(toSave);
        }

        RecommendationStats stats = new RecommendationStats();
        stats.setStudentCount(students.size());
        stats.setRecommendationCount(recommendationRepository.count());
        stats.setExplainCoverage(stats.getRecommendationCount() == 0 ? 0.0
                : (double) explainCount / stats.getRecommendationCount());
        stats.setResourceCoverage(resourceMap.isEmpty() ? 0.0
                : (double) coveredResources.size() / resourceMap.size());
        stats.setResourceCount(resourceMap.size());
        log.info("Recommendation rebuild done: students={}, recommendations={}, ratings={}, ec={}, cov={}, cost={}ms",
                stats.getStudentCount(), stats.getRecommendationCount(), ratingCount,
                String.format("%.3f", stats.getExplainCoverage()),
                String.format("%.3f", stats.getResourceCoverage()),
                System.currentTimeMillis() - t0);
        return stats;
    }

    /** 为单个学生在内存中计算推荐（不落库，用于实时推荐/调试） */
    public List<RecommendedItem> recommendForStudent(Long studentId, int topK) {
        Student student = studentRepository.findById(studentId).orElse(null);
        if (student == null) {
            return List.of();
        }
        RecModel baseModel = modelService.getModel();

        // 实时合成该学生最新行为评分，用于替换离线评分矩阵中的旧行，
        // 保证在「我的课程」取消选课/收藏后实时推荐立即反映（不影响其他用户的相似度索引）
        Map<Long, Double> freshRatings = ratingMaterializer.materializeForStudent(studentId);
        if (freshRatings.isEmpty()) {
            // 冷启动：新用户 / 无任何行为 → 基于专业、兴趣标签的热门个性化
            return coldStartRecommend(student, baseModel, loadResourceMap(), topK);
        }
        RatingMatrix freshMatrix = baseModel.ratingMatrix().withUserRatings(studentId, freshRatings);
        RecModel model;
        int u = freshMatrix.userIndexOf(studentId);
        if (u >= 0) {
            java.util.List<Neighbor> freshNeighbors = SimilarityIndex.neighborsForUser(
                    freshMatrix, u, props.getNeighborSize(),
                    props.getShrinkageLambda(), props.getMinCoOccurrence());
            SimilarityIndex freshIndex = baseModel.similarityIndex().withUserNeighbors(u, freshNeighbors);
            model = baseModel.withMatrixAndIndex(freshMatrix, freshIndex);
        } else {
            model = baseModel.withMatrixAndIndex(freshMatrix, baseModel.similarityIndex());
        }

        Map<Long, Resource> resourceMap = loadResourceMap();
        Map<Long, List<ResourcePrerequisite>> prereqMap = loadPrereqMap();
        Set<Long> learned = new HashSet<>(freshRatings.keySet());
        var results = fusionService.recommend(model, student, learned, resourceMap, prereqMap, topK);
        List<RecommendedItem> out = new ArrayList<>();
        for (var r : results) {
            out.add(new RecommendedItem(r.resourceId(), r.score(), r.algorithm(), r.reason(),
                    r.scoreUcf(), r.scoreIcf(), r.scoreCb()));
        }
        return out;
    }

    /**
     * 冷启动推荐（新用户无任何行为）：
     * 1. 同专业学科资源加权（匹配 major 与 resource.subject）
     * 2. 兴趣标签匹配（匹配 title / subject / description / 知识点名称）加权
     * 3. 其余按全局热度兜底
     */
    private List<RecommendedItem> coldStartRecommend(Student student, RecModel model,
                                                     Map<Long, Resource> resourceMap, int topK) {
        String major = trimToNull(student.getMajor());
        List<String> tags = splitTags(student.getInterestTags());
        ContentModel content = model.contentModel();

        List<ColdStartCand> cands = new ArrayList<>();
        double maxRaw = 0.0;
        for (Map.Entry<Long, Double> e : model.hotScores().entrySet()) {
            if (e.getValue() > maxRaw) {
                maxRaw = e.getValue();
            }
        }
        if (maxRaw <= 0) {
            maxRaw = 1.0;
        }
        for (Map.Entry<Long, Double> e : model.hotScores().entrySet()) {
            Long rid = e.getKey();
            double base = e.getValue();
            if (base <= 0) {
                continue;
            }
            // 时间衰减后热度可能是极小值（数据是 2020 年的），先归一化到 [0,1]
            double normBase = base / maxRaw;
            Resource res = resourceMap.get(rid);
            if (res == null) {
                continue;
            }
            double boost = 1.0;
            boolean majorHit = false;
            String matchedTag = null;
            String reason = "当前热门课程";

            // 专业匹配
            if (major != null && res.getSubject() != null
                    && containsAny(res.getSubject(), major)) {
                boost *= 3.0;
                majorHit = true;
                reason = "与你专业「" + major + "」相关的热门课程";
            }
            // 兴趣标签匹配
            if (!tags.isEmpty()) {
                String haystack = ((res.getTitle() == null ? "" : res.getTitle()) + " "
                        + (res.getSubject() == null ? "" : res.getSubject()) + " "
                        + (res.getDescription() == null ? "" : res.getDescription())).toLowerCase();
                // 也匹配知识点名称
                StringBuilder concepts = new StringBuilder();
                if (content != null) {
                    int resIdx = content.resourceIndexOf(rid);
                    if (resIdx >= 0) {
                        for (int cIdx : content.conceptsOfResource(resIdx)) {
                            String cname = model.conceptName(content.conceptIdAt(cIdx));
                            if (cname != null) {
                                concepts.append(cname).append(' ');
                            }
                        }
                    }
                }
                String conceptStr = concepts.toString().toLowerCase();
                for (String tag : tags) {
                    String t = tag.toLowerCase();
                    if (haystack.contains(t) || conceptStr.contains(t)) {
                        matchedTag = tag;
                        break;
                    }
                }
                if (matchedTag != null) {
                    boost *= 2.5;
                    reason = majorHit
                            ? "与你专业「" + major + "」和兴趣「" + matchedTag + "」相关的热门课程"
                            : "与你兴趣「" + matchedTag + "」相关的热门课程";
                }
            }
            cands.add(new ColdStartCand(rid, normBase * boost, reason));
        }
        cands.sort((a, b) -> Double.compare(b.score(), a.score()));
        double topScore = cands.isEmpty() ? 1.0 : Math.max(cands.get(0).score(), 1e-9);

        List<RecommendedItem> out = new ArrayList<>();
        int limit = Math.min(topK, cands.size());
        for (int i = 0; i < limit; i++) {
            ColdStartCand c = cands.get(i);
            // 展示用分数归一化到 [0,1] 区间
            out.add(new RecommendedItem(c.resourceId(), c.score() / topScore, RecAlgorithm.HOT, c.reason(),
                    null, null, null));
        }
        return out;
    }

    private record ColdStartCand(Long resourceId, double score, String reason) {
    }

    private static String trimToNull(String s) {
        if (s == null) {
            return null;
        }
        String t = s.trim();
        return t.isEmpty() ? null : t;
    }

    private static List<String> splitTags(String raw) {
        List<String> tags = new ArrayList<>();
        if (raw == null || raw.isBlank()) {
            return tags;
        }
        for (String p : raw.split("[,，;；\\s]+")) {
            if (!p.isBlank()) {
                tags.add(p.trim());
            }
        }
        return tags;
    }

    private static boolean containsAny(String subject, String major) {
        for (String s : subject.split("[,，]")) {
            if (s.trim().equals(major) || s.trim().contains(major) || major.contains(s.trim())) {
                return true;
            }
        }
        return false;
    }

    public List<RecommendationResponse> listRecommendations(Long studentId, int topK) {
        List<RecommendedItem> items = recommendForStudent(studentId, topK);
        return toResponses(items, studentId);
    }

    public List<RecommendationResponse> listStoredRecommendations(Long studentId) {
        List<Recommendation> stored = recommendationRepository.findByStudentIdOrderByBatchDateDescRankNoAsc(studentId);
        List<RecommendedItem> items = new ArrayList<>();
        for (Recommendation r : stored) {
            RecAlgorithm alg;
            try {
                alg = RecAlgorithm.valueOf(r.getAlgorithm());
            } catch (Exception e) {
                alg = RecAlgorithm.HOT;
            }
            items.add(new RecommendedItem(r.getResourceId(), r.getScore(), alg, r.getReason(),
                    r.getScoreUcf(), r.getScoreIcf(), r.getScoreCb()));
        }
        return toResponses(items, studentId);
    }

    public RecommendationStats stats() {
        RecommendationStats s = new RecommendationStats();
        s.setStudentCount((int) studentRepository.count());
        s.setResourceCount((int) resourceRepository.count());
        long total = recommendationRepository.count();
        long withReason = recommendationRepository.findAll().stream()
                .filter(r -> r.getReason() != null && !r.getReason().isBlank()).count();
        long distinctResources = recommendationRepository.findAll().stream()
                .map(Recommendation::getResourceId).distinct().count();
        s.setRecommendationCount(total);
        s.setExplainCoverage(total == 0 ? 0.0 : (double) withReason / total);
        s.setResourceCoverage(repositoryResourceCount() == 0 ? 0.0
                : (double) distinctResources / repositoryResourceCount());
        return s;
    }

    private long repositoryResourceCount() {
        return resourceRepository.count();
    }

    private List<RecommendationResponse> toResponses(List<RecommendedItem> items, Long studentId) {
        Map<Long, Resource> resourceMap = loadResourceMap();
        Map<Long, String> teacherNames = new HashMap<>();
        for (Teacher t : teacherRepository.findAll()) {
            teacherNames.put(t.getId(), t.getName());
        }
        // 当前用户的选课/收藏状态，避免前端二次请求
        Set<Long> enrolledIds = new HashSet<>();
        Set<Long> favoriteIds = new HashSet<>();
        if (studentId != null) {
            for (var b : behaviorRepository.findByStudentId(studentId)) {
                if ("ENROLL".equalsIgnoreCase(b.getAction())) {
                    enrolledIds.add(b.getResourceId());
                } else if ("FAVORITE".equalsIgnoreCase(b.getAction())) {
                    favoriteIds.add(b.getResourceId());
                }
            }
        }
        List<RecommendationResponse> responses = new ArrayList<>();
        int rank = 1;
        for (RecommendedItem it : items) {
            RecommendationResponse resp = new RecommendationResponse();
            resp.setResourceId(it.resourceId());
            Resource res = resourceMap.get(it.resourceId());
            if (res != null) {
                resp.setTitle(res.getTitle());
                resp.setType(res.getType());
                resp.setSubject(res.getSubject());
                resp.setDescription(res.getDescription());
                resp.setDifficulty(res.getDifficulty());
                resp.setMinGrade(res.getMinGrade());
                if (res.getTeacher() != null) {
                    resp.setTeacherName(teacherNames.get(res.getTeacher().getId()));
                }
            }
            resp.setScore(it.score());
            resp.setRankNo(rank++);
            resp.setAlgorithm(it.algorithm().name());
            resp.setReason(it.reason());
            resp.setScoreUcf(it.scoreUcf());
            resp.setScoreIcf(it.scoreIcf());
            resp.setScoreCb(it.scoreCb());
            resp.setEnrolled(enrolledIds.contains(it.resourceId()));
            resp.setFavorited(favoriteIds.contains(it.resourceId()));
            responses.add(resp);
        }
        return responses;
    }

    private Map<Long, Resource> loadResourceMap() {
        Map<Long, Resource> resourceMap = new HashMap<>();
        for (Resource r : resourceRepository.findAll()) {
            resourceMap.put(r.getId(), r);
        }
        return resourceMap;
    }

    private Map<Long, List<ResourcePrerequisite>> loadPrereqMap() {
        Map<Long, List<ResourcePrerequisite>> prereqMap = new HashMap<>();
        for (ResourcePrerequisite p : prerequisiteRepository.findAll()) {
            prereqMap.computeIfAbsent(p.getResourceId(), k -> new ArrayList<>()).add(p);
        }
        return prereqMap;
    }

    private Set<Long> learnedSet(RecModel model, Long studentId) {
        Set<Long> set = new HashSet<>();
        var matrix = model.ratingMatrix();
        int u = matrix.userIndexOf(studentId);
        if (u >= 0) {
            for (int itemIdx : matrix.itemsOfUser(u)) {
                set.add(matrix.itemIdAt(itemIdx));
            }
        }
        return set;
    }

    public record RecommendedItem(Long resourceId, double score, RecAlgorithm algorithm, String reason,
                                  Double scoreUcf, Double scoreIcf, Double scoreCb) {
    }
}
