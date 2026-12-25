package com.wxu.edurecsys.recommender;

import com.wxu.edurecsys.entity.ResourceConcept;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;

/**
 * 内容模型：资源的知识点 TF-IDF 向量与倒排索引
 */
public class ContentModel {

    private final List<Long> resourceIds;
    private final Map<Long, Integer> resourceIndex;
    private final List<Long> conceptIds;
    private final Map<Long, Integer> conceptIndex;
    private final int[][] resourceConcepts;
    private final double[][] resourceWeights;
    private final int[][] conceptResources;
    private final double[][] conceptResourceWeights;

    private ContentModel(List<Long> resourceIds, Map<Long, Integer> resourceIndex,
                         List<Long> conceptIds, Map<Long, Integer> conceptIndex,
                         int[][] resourceConcepts, double[][] resourceWeights,
                         int[][] conceptResources, double[][] conceptResourceWeights) {
        this.resourceIds = resourceIds;
        this.resourceIndex = resourceIndex;
        this.conceptIds = conceptIds;
        this.conceptIndex = conceptIndex;
        this.resourceConcepts = resourceConcepts;
        this.resourceWeights = resourceWeights;
        this.conceptResources = conceptResources;
        this.conceptResourceWeights = conceptResourceWeights;
    }

    public static ContentModel build(List<ResourceConcept> links, List<Long> resourceIds) {
        int nRes = resourceIds.size();
        Map<Long, Integer> rIndex = new HashMap<>();
        for (int i = 0; i < nRes; i++) {
            rIndex.put(resourceIds.get(i), i);
        }

        Map<Long, Double> df = new HashMap<>();
        Map<Long, List<ResourceConcept>> byRes = new HashMap<>();
        for (ResourceConcept rc : links) {
            if (!rIndex.containsKey(rc.getResourceId())) {
                continue;
            }
            byRes.computeIfAbsent(rc.getResourceId(), k -> new ArrayList<>()).add(rc);
            df.merge(rc.getConceptId(), 1.0, Double::sum);
        }

        List<Long> conceptIds = new ArrayList<>(new TreeSet<>(df.keySet()));
        Map<Long, Integer> cIndex = new HashMap<>();
        for (int i = 0; i < conceptIds.size(); i++) {
            cIndex.put(conceptIds.get(i), i);
        }
        int nCon = conceptIds.size();

        int[][] resConcepts = new int[nRes][];
        double[][] resWeights = new double[nRes][];
        List<List<Integer>> cResL = new ArrayList<>(nCon);
        List<List<Double>> cWtL = new ArrayList<>(nCon);
        for (int i = 0; i < nCon; i++) {
            cResL.add(new ArrayList<>());
            cWtL.add(new ArrayList<>());
        }

        for (int ri = 0; ri < nRes; ri++) {
            Long rid = resourceIds.get(ri);
            List<ResourceConcept> list = byRes.get(rid);
            if (list == null || list.isEmpty()) {
                resConcepts[ri] = new int[0];
                resWeights[ri] = new double[0];
                continue;
            }
            Map<Long, Double> tfIdf = new HashMap<>();
            for (ResourceConcept rc : list) {
                double idf = Math.log((double) nRes / df.get(rc.getConceptId()));
                double w = rc.getWeight() * Math.max(idf, 0.0);
                if (w > 0) {
                    tfIdf.merge(rc.getConceptId(), w, Double::sum);
                }
            }
            int m = tfIdf.size();
            int[] cs = new int[m];
            double[] ws = new double[m];
            double norm2 = 0.0;
            int p = 0;
            for (Map.Entry<Long, Double> e : tfIdf.entrySet()) {
                cs[p] = cIndex.get(e.getKey());
                ws[p] = e.getValue();
                norm2 += e.getValue() * e.getValue();
                p++;
            }
            double norm = Math.sqrt(norm2);
            if (norm > 0) {
                for (int k = 0; k < m; k++) {
                    ws[k] /= norm;
                }
            }
            resConcepts[ri] = cs;
            resWeights[ri] = ws;
            for (int k = 0; k < m; k++) {
                cResL.get(cs[k]).add(ri);
                cWtL.get(cs[k]).add(ws[k]);
            }
        }

        int[][] conceptResources = new int[nCon][];
        double[][] conceptResourceWeights = new double[nCon][];
        for (int ci = 0; ci < nCon; ci++) {
            int sz = cResL.get(ci).size();
            conceptResources[ci] = new int[sz];
            conceptResourceWeights[ci] = new double[sz];
            for (int k = 0; k < sz; k++) {
                conceptResources[ci][k] = cResL.get(ci).get(k);
                conceptResourceWeights[ci][k] = cWtL.get(ci).get(k);
            }
        }

        return new ContentModel(resourceIds, rIndex, conceptIds, cIndex,
                resConcepts, resWeights, conceptResources, conceptResourceWeights);
    }

    public int resourceIndexOf(Long id) {
        Integer idx = resourceIndex.get(id);
        return idx == null ? -1 : idx;
    }

    public Long resourceIdAt(int idx) {
        return resourceIds.get(idx);
    }

    public int resourceCount() {
        return resourceIds.size();
    }

    public int conceptCount() {
        return conceptIds.size();
    }

    public Long conceptIdAt(int idx) {
        return conceptIds.get(idx);
    }

    public int[] conceptsOfResource(int resIdx) {
        return resourceConcepts[resIdx];
    }

    public double[] weightsOfResource(int resIdx) {
        return resourceWeights[resIdx];
    }

    public int[] resourcesOfConcept(int conceptIdx) {
        return conceptResources[conceptIdx];
    }

    public double[] weightsOfConcept(int conceptIdx) {
        return conceptResourceWeights[conceptIdx];
    }
}
