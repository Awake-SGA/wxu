package com.wxu.edurecsys.recommender;

import java.util.ArrayList;
import java.util.List;

/**
 * 相似度缓存：包含 User-User 与 Item-Item 的 k 近邻
 *
 * 说明：
 * - 评分矩阵有方差时，UserCF 使用皮尔逊相关系数；
 * - 评分矩阵为二元隐式反馈（全部为 1.0）时，皮尔逊退化，自动回退为交互向量余弦相似度。
 * - 两者均施加收缩系数 sim * coCount / (coCount + lambda)。
 */
public class SimilarityIndex {

    private final int neighborSize;
    private final int[][] userNeighbors;
    private final double[][] userNeighborSims;
    private final int[][] itemNeighbors;
    private final double[][] itemNeighborSims;

    private SimilarityIndex(int neighborSize,
                            int[][] userNeighbors, double[][] userNeighborSims,
                            int[][] itemNeighbors, double[][] itemNeighborSims) {
        this.neighborSize = neighborSize;
        this.userNeighbors = userNeighbors;
        this.userNeighborSims = userNeighborSims;
        this.itemNeighbors = itemNeighbors;
        this.itemNeighborSims = itemNeighborSims;
    }

    /**
     * @param matrix     评分矩阵
     * @param k          近邻数
     * @param lambda     收缩系数
     * @param minCoCount 共同评分数下限
     */
    public static SimilarityIndex build(RatingMatrix matrix, int k, int lambda, int minCoCount) {
        int nUsers = matrix.userCount();
        int nItems = matrix.itemCount();
        boolean hasVariance = matrix.hasScoreVariance() && !matrix.isImplicitDominant();

        // ---------- User-User ----------
        List<List<Neighbor>> uLists = new ArrayList<>(nUsers);
        for (int i = 0; i < nUsers; i++) {
            uLists.add(null);
        }
        int[] userItemCount = new int[nUsers];
        for (int u = 0; u < nUsers; u++) {
            userItemCount[u] = matrix.itemsOfUser(u).length;
        }
        for (int u = 0; u < nUsers; u++) {
            List<Neighbor> neighbors = new ArrayList<>();
            uLists.set(u, neighbors);
            int[] uItems = matrix.itemsOfUser(u);
            if (uItems.length == 0) {
                continue;
            }
            double avgU = matrix.userAvg(u);
            double[] uScores = matrix.scoresOfUser(u);

            int[] coCount = new int[nUsers];
            double[] num = new double[nUsers];
            double[] denU = new double[nUsers];
            double[] denV = new double[nUsers];

            for (int p = 0; p < uItems.length; p++) {
                int item = uItems[p];
                double ru = uScores[p];
                double du = ru - avgU;
                int[] users = matrix.usersOfItem(item);
                double[] scores = matrix.scoresOfItem(item);
                for (int q = 0; q < users.length; q++) {
                    int v = users[q];
                    if (v == u) {
                        continue;
                    }
                    double rv = scores[q];
                    coCount[v]++;
                    if (hasVariance) {
                        double dv = rv - matrix.userAvg(v);
                        num[v] += du * dv;
                        denU[v] += du * du;
                        denV[v] += dv * dv;
                    } else {
                        num[v] += ru * rv;
                        denV[v] += rv * rv;
                    }
                }
            }

            for (int v = 0; v < nUsers; v++) {
                if (v == u || coCount[v] < minCoCount) {
                    continue;
                }
                double base;
                if (hasVariance) {
                    if (denU[v] <= 0 || denV[v] <= 0) {
                        // 个别用户评分无方差（只选过一门课），回退二元余弦
                        base = coCount[v] / Math.sqrt((double) userItemCount[u] * userItemCount[v]);
                    } else {
                        base = num[v] / (Math.sqrt(denU[v]) * Math.sqrt(denV[v]));
                    }
                } else {
                    base = coCount[v] / Math.sqrt((double) userItemCount[u] * userItemCount[v]);
                }
                if (Double.isNaN(base)) {
                    continue;
                }
                double sim = SimilarityUtils.shrink(base, coCount[v], lambda);
                if (Math.abs(sim) > 1e-6) {
                    neighbors.add(new Neighbor(v, sim));
                }
            }
            neighbors.sort((a, b) -> Double.compare(Math.abs(b.similarity()), Math.abs(a.similarity())));
            if (neighbors.size() > k) {
                neighbors = new ArrayList<>(neighbors.subList(0, k));
            }
            uLists.set(u, neighbors);
        }

        // ---------- Item-Item ----------
        List<List<Neighbor>> iLists = new ArrayList<>(nItems);
        for (int i = 0; i < nItems; i++) {
            iLists.add(null);
        }
        for (int item = 0; item < nItems; item++) {
            List<Neighbor> neighbors = new ArrayList<>();
            iLists.set(item, neighbors);
            int[] users = matrix.usersOfItem(item);
            if (users.length == 0) {
                continue;
            }
            int[] coCount = new int[nItems];
            double[] num = new double[nItems];
            double[] denA = new double[nItems];
            double[] denB = new double[nItems];
            double[] iScores = matrix.scoresOfItem(item);

            for (int p = 0; p < users.length; p++) {
                int user = users[p];
                double ra = iScores[p];
                int[] items = matrix.itemsOfUser(user);
                double[] scores = matrix.scoresOfUser(user);
                for (int q = 0; q < items.length; q++) {
                    int other = items[q];
                    if (other == item) {
                        continue;
                    }
                    double rb = scores[q];
                    coCount[other]++;
                    num[other] += ra * rb;
                    denA[other] += ra * ra;
                    denB[other] += rb * rb;
                }
            }

            for (int other = 0; other < nItems; other++) {
                if (other == item || coCount[other] < minCoCount) {
                    continue;
                }
                if (denA[other] <= 0 || denB[other] <= 0) {
                    continue;
                }
                double cos = num[other] / (Math.sqrt(denA[other]) * Math.sqrt(denB[other]));
                double sim = SimilarityUtils.shrink(cos, coCount[other], lambda);
                if (sim > 1e-6) {
                    neighbors.add(new Neighbor(other, sim));
                }
            }
            neighbors.sort((a, b) -> Double.compare(b.similarity(), a.similarity()));
            if (neighbors.size() > k) {
                neighbors = new ArrayList<>(neighbors.subList(0, k));
            }
            iLists.set(item, neighbors);
        }

        return new SimilarityIndex(k,
                toIntArrays(uLists, nUsers), toDoubleArrays(uLists, nUsers),
                toIntArrays(iLists, nItems), toDoubleArrays(iLists, nItems));
    }

    private static int[][] toIntArrays(List<List<Neighbor>> lists, int n) {
        int[][] out = new int[n][];
        for (int i = 0; i < n; i++) {
            List<Neighbor> l = lists.get(i);
            out[i] = new int[l.size()];
            for (int j = 0; j < l.size(); j++) {
                out[i][j] = l.get(j).index();
            }
        }
        return out;
    }

    private static double[][] toDoubleArrays(List<List<Neighbor>> lists, int n) {
        double[][] out = new double[n][];
        for (int i = 0; i < n; i++) {
            List<Neighbor> l = lists.get(i);
            out[i] = new double[l.size()];
            for (int j = 0; j < l.size(); j++) {
                out[i][j] = l.get(j).similarity();
            }
        }
        return out;
    }

    public int neighborSize() {
        return neighborSize;
    }

    public int[] userNeighbors(int u) {
        if (u < 0 || u >= userNeighbors.length) {
            return new int[0];
        }
        return userNeighbors[u];
    }

    public double[] userNeighborSims(int u) {
        if (u < 0 || u >= userNeighborSims.length) {
            return new double[0];
        }
        return userNeighborSims[u];
    }

    public int[] itemNeighbors(int i) {
        return itemNeighbors[i];
    }

    public double[] itemNeighborSims(int i) {
        return itemNeighborSims[i];
    }

    /**
     * 仅重算单个用户的近邻（供实时推荐使用最新行为评分，避免全量重建）
     */
    public static java.util.List<Neighbor> neighborsForUser(RatingMatrix matrix, int u, int k,
                                                            int lambda, int minCoCount) {
        java.util.List<Neighbor> neighbors = new ArrayList<>();
        int nUsers = matrix.userCount();
        if (u < 0 || u >= nUsers) {
            return neighbors;
        }
        int[] uItems = matrix.itemsOfUser(u);
        if (uItems.length == 0) {
            return neighbors;
        }
        boolean hasVariance = matrix.hasScoreVariance() && !matrix.isImplicitDominant();
        double avgU = matrix.userAvg(u);
        double[] uScores = matrix.scoresOfUser(u);
        int[] coCount = new int[nUsers];
        double[] num = new double[nUsers];
        double[] denU = new double[nUsers];
        double[] denV = new double[nUsers];
        for (int p = 0; p < uItems.length; p++) {
            int item = uItems[p];
            double ru = uScores[p];
            double du = ru - avgU;
            int[] users = matrix.usersOfItem(item);
            double[] scores = matrix.scoresOfItem(item);
            for (int q = 0; q < users.length; q++) {
                int v = users[q];
                if (v == u) {
                    continue;
                }
                double rv = scores[q];
                coCount[v]++;
                if (hasVariance) {
                    double dv = rv - matrix.userAvg(v);
                    num[v] += du * dv;
                    denU[v] += du * du;
                    denV[v] += dv * dv;
                } else {
                    num[v] += ru * rv;
                    denV[v] += rv * rv;
                }
            }
        }
        for (int v = 0; v < nUsers; v++) {
            if (v == u || coCount[v] < minCoCount) {
                continue;
            }
            double base;
            if (hasVariance) {
                if (denU[v] <= 0 || denV[v] <= 0) {
                    base = coCount[v] / Math.sqrt((double) uItems.length * matrix.itemsOfUser(v).length);
                } else {
                    base = num[v] / (Math.sqrt(denU[v]) * Math.sqrt(denV[v]));
                }
            } else {
                base = coCount[v] / Math.sqrt((double) uItems.length * matrix.itemsOfUser(v).length);
            }
            if (Double.isNaN(base)) {
                continue;
            }
            double sim = SimilarityUtils.shrink(base, coCount[v], lambda);
            if (Math.abs(sim) > 1e-6) {
                neighbors.add(new Neighbor(v, sim));
            }
        }
        neighbors.sort((a, b) -> Double.compare(Math.abs(b.similarity()), Math.abs(a.similarity())));
        if (neighbors.size() > k) {
            neighbors = new ArrayList<>(neighbors.subList(0, k));
        }
        return neighbors;
    }

    /** 复制索引并替换单个用户的近邻行；若 u 超出离线索引长度（新注册用户实时推荐），自动扩展数组 */
    public SimilarityIndex withUserNeighbors(int u, java.util.List<Neighbor> newNeighbors) {
        if (u < 0) {
            return this;
        }
        int n = Math.max(userNeighbors.length, u + 1);
        int[][] nn = new int[n][];
        double[][] ns = new double[n][];
        for (int i = 0; i < n; i++) {
            if (i < userNeighbors.length) {
                nn[i] = userNeighbors[i];
                ns[i] = userNeighborSims[i];
            } else {
                nn[i] = new int[0];
                ns[i] = new double[0];
            }
        }
        if (newNeighbors != null) {
            int[] idx = new int[newNeighbors.size()];
            double[] sims = new double[newNeighbors.size()];
            for (int i = 0; i < newNeighbors.size(); i++) {
                idx[i] = newNeighbors.get(i).index();
                sims[i] = newNeighbors.get(i).similarity();
            }
            nn[u] = idx;
            ns[u] = sims;
        }
        return new SimilarityIndex(neighborSize, nn, ns, itemNeighbors, itemNeighborSims);
    }
}
