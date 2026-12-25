package com.wxu.edurecsys.recommender;

import java.util.List;
import java.util.Set;

public interface Recommender {

    RecAlgorithm type();

    /**
     * 为目标学生计算候选集
     *
     * @param studentId 目标学生
     * @param exclude   需排除的资源（已学/已评/已收藏）
     * @return 带证据的候选列表
     */
    List<ScoredItem> score(Long studentId, Set<Long> exclude);
}
