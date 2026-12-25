package com.wxu.edurecsys.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * 推荐离线任务：默认每日 02:00 触发（见 application.yml rec.job.cron）
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class RecommendationJob {

    private final RecommendationService recommendationService;

    @Scheduled(cron = "${rec.job.cron:0 0 2 * * ?}")
    public void rebuildDaily() {
        log.info("RecommendationJob: scheduled rebuild start");
        try {
            recommendationService.rebuildAll();
        } catch (Exception e) {
            log.error("RecommendationJob failed", e);
        }
    }
}
