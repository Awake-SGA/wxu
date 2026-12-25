package com.wxu.edurecsys.recommender;

import com.wxu.edurecsys.config.RecProperties;
import com.wxu.edurecsys.entity.Resource;
import com.wxu.edurecsys.entity.ResourcePrerequisite;
import com.wxu.edurecsys.entity.Student;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 教育业务约束过滤器：
 * 1. 已学/已评/已收藏资源剔除（exclude 集合在召回层完成）
 * 2. 先修不满足 -> 降权
 * 3. 年级不匹配 -> 降权或硬过滤
 */
public class ConstraintFilter {

    private final RecProperties.Constraint cfg;

    public ConstraintFilter(RecProperties.Constraint cfg) {
        this.cfg = cfg;
    }

    /**
     * @param candidates 候选资源得分（resourceId -> 归一化分数）
     * @param student    目标学生
     * @param learned    学生已学资源集合
     * @param resourceMap 资源信息
     * @param prereqMap  资源 -> 先修关系列表
     */
    public Map<Long, Double> apply(Map<Long, Double> candidates,
                                   Student student,
                                   Set<Long> learned,
                                   Map<Long, Resource> resourceMap,
                                   Map<Long, List<ResourcePrerequisite>> prereqMap) {
        Map<Long, Double> filtered = new HashMap<>();
        Integer grade = student == null ? null : student.getGrade();
        for (Map.Entry<Long, Double> e : candidates.entrySet()) {
            Long rid = e.getKey();
            double score = e.getValue();

            Resource resource = resourceMap.get(rid);
            // 年级约束
            Integer minGrade = resource == null ? null : resource.getMinGrade();
            if (grade != null && minGrade != null) {
                int gap = minGrade - grade;
                if (gap >= cfg.getGradeHardFilterGap()) {
                    continue;
                }
                if (gap > 0) {
                    score *= cfg.getGradePenalty();
                }
            }

            // 先修约束（软降权）
            List<ResourcePrerequisite> prereqs = prereqMap.get(rid);
            if (prereqs != null && !prereqs.isEmpty()) {
                boolean satisfied = true;
                for (ResourcePrerequisite p : prereqs) {
                    if (p.getConfidence() != null && p.getConfidence() > 0.7
                            && !learned.contains(p.getPrerequisiteId())) {
                        satisfied = false;
                        break;
                    }
                }
                if (!satisfied) {
                    score *= cfg.getPrerequisitePenalty();
                }
            }
            filtered.put(rid, score);
        }
        return filtered;
    }

    /**
     * 计算学生已学资源集合
     */
    public static Set<Long> learnedSet(List<Long> interactedResourceIds) {
        return new HashSet<>(interactedResourceIds);
    }
}
