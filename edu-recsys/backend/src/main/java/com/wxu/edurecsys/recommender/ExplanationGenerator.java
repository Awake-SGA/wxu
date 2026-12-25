package com.wxu.edurecsys.recommender;

import java.util.Map;

/**
 * 基于证据链的可解释推荐生成器
 */
public class ExplanationGenerator {

    /**
     * 根据各路贡献度与证据生成推荐理由
     *
     * @param dominant   主导通路
     * @param evidence   该通路的证据
     * @param resourceTitle 被推荐资源名称
     * @param baseTitle  证据中关联的已学资源/知识点名称
     */
    public String generate(RecAlgorithm dominant,
                           Map<String, Object> evidence,
                           String resourceTitle,
                           String baseTitle) {
        if (dominant == null) {
            return null;
        }
        return switch (dominant) {
            case ITEM_CF -> {
                int support = getInt(evidence, "supportCount");
                int common = getInt(evidence, "commonUsers");
                if (baseTitle != null && common > 0) {
                    yield "学过《" + baseTitle + "》的同学中，有 " + common + " 位也学习了本资源";
                }
                if (support > 0) {
                    yield "与本资源相似的另一门课程被同学广泛选择，共同学过 " + support + " 门课";
                }
                yield "与你已学课程相似度较高";
            }
            case USER_CF -> {
                int n = getInt(evidence, "neighborCount");
                if (n > 0) {
                    yield "与你学习偏好相近的 " + n + " 位同学也在学习本资源";
                }
                yield "与你学习偏好相近的同学正在学习";
            }
            case CONTENT -> {
                String concept = getString(evidence, "topConceptName");
                if (concept != null) {
                    yield "与你已掌握的「" + concept + "」知识点高度相关";
                }
                yield "与你已学课程的知识点高度相关";
            }
            case HOT -> "本专业同学热门资源";
        };
    }

    private int getInt(Map<String, Object> evidence, String key) {
        if (evidence == null) {
            return 0;
        }
        Object v = evidence.get(key);
        if (v instanceof Number n) {
            return n.intValue();
        }
        return 0;
    }

    private String getString(Map<String, Object> evidence, String key) {
        if (evidence == null) {
            return null;
        }
        Object v = evidence.get(key);
        return v == null ? null : String.valueOf(v);
    }
}
