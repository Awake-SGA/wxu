package com.wxu.edurecsys.recommender;

import com.wxu.edurecsys.entity.Rating;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 内存稀疏评分矩阵（学生-资源）
 * 维度和评分均用数组存储，便于离线快速计算相似度
 */
public class RatingMatrix {

    private final List<Long> userIds;
    private final Map<Long, Integer> userIndex;
    private final List<Long> itemIds;
    private final Map<Long, Integer> itemIndex;
    private final double[] userAvg;
    private final int[][] userItems;
    private final double[][] userScores;
    private final int[][] itemUsers;
    private final double[][] itemScores;
    private final double minScore;
    private final double maxScore;
    private final double modeShare;
    private final boolean implicitDominant;

    private RatingMatrix(List<Long> userIds, Map<Long, Integer> userIndex,
                         List<Long> itemIds, Map<Long, Integer> itemIndex,
                         double[] userAvg,
                         int[][] userItems, double[][] userScores,
                         int[][] itemUsers, double[][] itemScores,
                         double minScore, double maxScore,
                         double modeShare, boolean implicitDominant) {
        this.userIds = userIds;
        this.userIndex = userIndex;
        this.itemIds = itemIds;
        this.itemIndex = itemIndex;
        this.userAvg = userAvg;
        this.userItems = userItems;
        this.userScores = userScores;
        this.itemUsers = itemUsers;
        this.itemScores = itemScores;
        this.minScore = minScore;
        this.maxScore = maxScore;
        this.modeShare = modeShare;
        this.implicitDominant = implicitDominant;
    }

    public static RatingMatrix build(Collection<Rating> ratings, Collection<Long> resourceIds) {
        List<Long> itemIds = new ArrayList<>(resourceIds);
        Collections.sort(itemIds);
        Map<Long, Integer> itemIndex = new HashMap<>();
        for (int i = 0; i < itemIds.size(); i++) {
            itemIndex.put(itemIds.get(i), i);
        }

        Map<Long, Map<Long, Double>> byUser = new HashMap<>();
        double minScore = Double.MAX_VALUE;
        double maxScore = -Double.MAX_VALUE;
        Map<Double, Integer> scoreCounts = new HashMap<>();
        for (Rating r : ratings) {
            if (r.getStudentId() == null || r.getResourceId() == null || r.getScore() == null) {
                continue;
            }
            if (!itemIndex.containsKey(r.getResourceId())) {
                continue;
            }
            byUser.computeIfAbsent(r.getStudentId(), k -> new HashMap<>())
                    .put(r.getResourceId(), r.getScore());
            if (r.getScore() < minScore) minScore = r.getScore();
            if (r.getScore() > maxScore) maxScore = r.getScore();
            scoreCounts.merge(r.getScore(), 1, Integer::sum);
        }
        double modeShare = 0.0;
        if (!scoreCounts.isEmpty()) {
            int total = scoreCounts.values().stream().mapToInt(Integer::intValue).sum();
            int modeCount = scoreCounts.values().stream().mapToInt(Integer::intValue).max().orElse(0);
            modeShare = total == 0 ? 0.0 : (double) modeCount / total;
        }
        if (byUser.isEmpty()) {
            minScore = 0.0;
            maxScore = 0.0;
        }

        List<Long> userIds = new ArrayList<>(byUser.keySet());
        Collections.sort(userIds);
        Map<Long, Integer> userIndex = new HashMap<>();
        for (int i = 0; i < userIds.size(); i++) {
            userIndex.put(userIds.get(i), i);
        }

        int uCount = userIds.size();
        int iCount = itemIds.size();
        double[] userAvg = new double[uCount];
        int[][] userItems = new int[uCount][];
        double[][] userScores = new double[uCount][];

        List<List<Integer>> itemUsersL = new ArrayList<>(iCount);
        List<List<Double>> itemScoresL = new ArrayList<>(iCount);
        for (int i = 0; i < iCount; i++) {
            itemUsersL.add(new ArrayList<>());
            itemScoresL.add(new ArrayList<>());
        }

        for (int ui = 0; ui < uCount; ui++) {
            Map<Long, Double> ratingMap = byUser.get(userIds.get(ui));
            List<Map.Entry<Long, Double>> entries = new ArrayList<>(ratingMap.entrySet());
            entries.sort(Map.Entry.comparingByKey());
            int n = entries.size();
            int[] its = new int[n];
            double[] scs = new double[n];
            double sum = 0.0;
            for (int p = 0; p < n; p++) {
                var e = entries.get(p);
                int ii = itemIndex.get(e.getKey());
                its[p] = ii;
                scs[p] = e.getValue();
                sum += e.getValue();
                itemUsersL.get(ii).add(ui);
                itemScoresL.get(ii).add(e.getValue());
            }
            userItems[ui] = its;
            userScores[ui] = scs;
            userAvg[ui] = n > 0 ? sum / n : 0.0;
        }

        int[][] itemUsers = new int[iCount][];
        double[][] itemScores = new double[iCount][];
        for (int ii = 0; ii < iCount; ii++) {
            int sz = itemUsersL.get(ii).size();
            itemUsers[ii] = new int[sz];
            itemScores[ii] = new double[sz];
            for (int j = 0; j < sz; j++) {
                itemUsers[ii][j] = itemUsersL.get(ii).get(j);
                itemScores[ii][j] = itemScoresL.get(ii).get(j);
            }
        }

        return new RatingMatrix(userIds, userIndex, itemIds, itemIndex, userAvg,
                userItems, userScores, itemUsers, itemScores, minScore, maxScore,
                modeShare, modeShare >= 0.9);
    }

    /**
     * 是否为隐式反馈主导的数据（众数占比 >= 90%，例如选课权重 1.0 占 98%）。
     * 此类数据下不应使用显式评分的均值中心化/加权平均公式，否则当用户只有 1 条评分时预测分退化为常数。
     */
    public boolean isImplicitDominant() {
        return implicitDominant;
    }

    /** 评分是否有差异（全为同一值时为二元隐式反馈，皮尔逊会退化） */
    public boolean hasScoreVariance() {
        return maxScore - minScore > 1e-9;
    }

    /**
     * 返回一个新矩阵：仅替换指定学生的评分行（用于实时推荐反映最新行为）
     */
    public RatingMatrix withUserRatings(Long studentId, Map<Long, Double> freshRatings) {
        List<Rating> rebuilt = new ArrayList<>();
        java.time.LocalDateTime now = java.time.LocalDateTime.now();
        for (int u = 0; u < userIds.size(); u++) {
            Long sid = userIds.get(u);
            if (sid.equals(studentId)) {
                continue;
            }
            int[] its = userItems[u];
            double[] scs = userScores[u];
            for (int k = 0; k < its.length; k++) {
                Rating r = new Rating();
                r.setStudentId(sid);
                r.setResourceId(itemIds.get(its[k]));
                r.setScore(scs[k]);
                r.setRefreshedAt(now);
                rebuilt.add(r);
            }
        }
        if (freshRatings != null) {
            for (Map.Entry<Long, Double> e : freshRatings.entrySet()) {
                Rating r = new Rating();
                r.setStudentId(studentId);
                r.setResourceId(e.getKey());
                r.setScore(e.getValue());
                r.setRefreshedAt(now);
                rebuilt.add(r);
            }
        }
        return RatingMatrix.build(rebuilt, itemIds);
    }

    public int userCount() {
        return userIds.size();
    }

    public int itemCount() {
        return itemIds.size();
    }

    public int userIndexOf(Long id) {
        Integer idx = userIndex.get(id);
        return idx == null ? -1 : idx;
    }

    public int itemIndexOf(Long id) {
        Integer idx = itemIndex.get(id);
        return idx == null ? -1 : idx;
    }

    public Long userIdAt(int idx) {
        return userIds.get(idx);
    }

    public Long itemIdAt(int idx) {
        return itemIds.get(idx);
    }

    public double userAvg(int uIdx) {
        return userAvg[uIdx];
    }

    public int[] itemsOfUser(int uIdx) {
        return userItems[uIdx];
    }

    public double[] scoresOfUser(int uIdx) {
        return userScores[uIdx];
    }

    public int[] usersOfItem(int iIdx) {
        return itemUsers[iIdx];
    }

    public double[] scoresOfItem(int iIdx) {
        return itemScores[iIdx];
    }

    public boolean hasRating(int uIdx, int iIdx) {
        for (int it : userItems[uIdx]) {
            if (it == iIdx) {
                return true;
            }
        }
        return false;
    }

    public double rating(int uIdx, int iIdx) {
        int[] its = userItems[uIdx];
        double[] scs = userScores[uIdx];
        for (int k = 0; k < its.length; k++) {
            if (its[k] == iIdx) {
                return scs[k];
            }
        }
        return 0.0;
    }

    public int totalRatings() {
        int sum = 0;
        for (int[] its : userItems) {
            sum += its.length;
        }
        return sum;
    }
}
