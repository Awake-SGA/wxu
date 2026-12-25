package com.wxu.edurecsys.recommender;

/**
 * 近邻节点（按索引存储）
 *
 * @param index      用户索引或资源索引
 * @param similarity 相似度（保留符号）
 */
public record Neighbor(int index, double similarity) {
}
