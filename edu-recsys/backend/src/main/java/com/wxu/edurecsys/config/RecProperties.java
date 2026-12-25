package com.wxu.edurecsys.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

@Data
@ConfigurationProperties(prefix = "rec")
public class RecProperties {

    private int topK = 20;
    private int neighborSize = 20;
    private int shrinkageLambda = 30;
    private int minInteractions = 5;
    private int minCoOccurrence = 2;

    private Fusion fusion = new Fusion();
    private Constraint constraint = new Constraint();
    private BehaviorWeight behaviorWeight = new BehaviorWeight();
    private Hot hot = new Hot();
    private MajorAffinity majorAffinity = new MajorAffinity();
    private Job job = new Job();

    @Data
    public static class Fusion {
        private double alpha = 0.05;
        private double beta = 0.65;
        private double gamma = 0.30;
    }

    @Data
    public static class Constraint {
        private double prerequisitePenalty = 0.9;
        private double gradePenalty = 0.9;
        private int gradeHardFilterGap = 2;
    }

    @Data
    public static class BehaviorWeight {
        private double enroll = 1.0;
        private double play = 2.0;
        private double answer = 3.0;
        private double favorite = 2.5;
    }

    @Data
    public static class Hot {
        private int tauDays = 30;
    }

    @Data
    public static class MajorAffinity {
        /** 已有候选中属于本专业的资源加权 */
        private double boost = 1.6;
        /** 未进入候选的本专业资源，按融合最高分的该比例补入（保证本专业课程进入推荐位） */
        private double injectRatio = 0.95;
    }

    @Data
    public static class Job {
        private String cron = "0 0 2 * * ?";
    }
}
