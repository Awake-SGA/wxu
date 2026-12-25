-- 大学生教育资源推荐系统 数据库初始化脚本
-- 数据库: edu_recsys (MySQL 8)

CREATE DATABASE IF NOT EXISTS edu_recsys
    DEFAULT CHARACTER SET utf8mb4
    COLLATE utf8mb4_unicode_ci;

USE edu_recsys;

SET NAMES utf8mb4;
SET FOREIGN_KEY_CHECKS = 0;

DROP TABLE IF EXISTS recommendation;
DROP TABLE IF EXISTS resource_prerequisite;
DROP TABLE IF EXISTS rating;
DROP TABLE IF EXISTS behavior;
DROP TABLE IF EXISTS resource_concept;
DROP TABLE IF EXISTS concept;
DROP TABLE IF EXISTS resource;
DROP TABLE IF EXISTS teacher;
DROP TABLE IF EXISTS student;

SET FOREIGN_KEY_CHECKS = 1;

CREATE TABLE student (
    id            BIGINT       NOT NULL AUTO_INCREMENT,
    username      VARCHAR(64)  NOT NULL,
    password      VARCHAR(128) NOT NULL,
    real_name     VARCHAR(64)           DEFAULT NULL,
    major         VARCHAR(64)           DEFAULT NULL,
    grade         INT                   DEFAULT NULL COMMENT '1-4 表示大一至大四',
    interest_tags VARCHAR(512)          DEFAULT NULL COMMENT '冷启动用，逗号分隔',
    role          VARCHAR(16)  NOT NULL DEFAULT 'STUDENT' COMMENT 'STUDENT/ADMIN',
    status        INT          NOT NULL DEFAULT 1,
    created_at    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_student_username (username),
    KEY idx_student_major_grade (major, grade)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE teacher (
    id        BIGINT       NOT NULL AUTO_INCREMENT,
    name      VARCHAR(64)  NOT NULL,
    org_name  VARCHAR(128) DEFAULT NULL,
    PRIMARY KEY (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE resource (
    id          BIGINT       NOT NULL AUTO_INCREMENT,
    title       VARCHAR(255) NOT NULL,
    type        VARCHAR(16)  NOT NULL COMMENT 'COURSE/VIDEO/EXERCISE/DOC',
    subject     VARCHAR(64)           DEFAULT NULL COMMENT '学科',
    difficulty  INT                   DEFAULT NULL COMMENT '1-5',
    min_grade   INT                   DEFAULT NULL COMMENT '适合的最低年级',
    cover_url   VARCHAR(512)          DEFAULT NULL,
    url         VARCHAR(512)          DEFAULT NULL,
    description TEXT,
    teacher_id  BIGINT                DEFAULT NULL,
    status      INT          NOT NULL DEFAULT 1,
    created_at  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_resource_type_subject (type, subject),
    KEY idx_resource_teacher (teacher_id),
    CONSTRAINT fk_resource_teacher FOREIGN KEY (teacher_id) REFERENCES teacher (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE concept (
    id      BIGINT       NOT NULL AUTO_INCREMENT,
    name    VARCHAR(128) NOT NULL,
    subject VARCHAR(64)  DEFAULT NULL,
    PRIMARY KEY (id),
    KEY idx_concept_subject (subject)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE resource_concept (
    resource_id BIGINT NOT NULL,
    concept_id  BIGINT NOT NULL,
    weight      DOUBLE NOT NULL DEFAULT 1.0,
    PRIMARY KEY (resource_id, concept_id),
    KEY idx_rc_concept (concept_id),
    CONSTRAINT fk_rc_resource FOREIGN KEY (resource_id) REFERENCES resource (id) ON DELETE CASCADE,
    CONSTRAINT fk_rc_concept FOREIGN KEY (concept_id) REFERENCES concept (id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE behavior (
    id          BIGINT      NOT NULL AUTO_INCREMENT,
    student_id  BIGINT      NOT NULL,
    resource_id BIGINT      NOT NULL,
    action      VARCHAR(16) NOT NULL COMMENT 'ENROLL/PLAY/ANSWER/FAVORITE',
    value       DOUBLE      NOT NULL DEFAULT 1.0 COMMENT '完播率/正确率/次数',
    created_at  DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_behavior_student_resource_action (student_id, resource_id, action),
    KEY idx_behavior_student_time (student_id, created_at),
    KEY idx_behavior_resource (resource_id),
    KEY idx_behavior_action (action),
    CONSTRAINT fk_behavior_student FOREIGN KEY (student_id) REFERENCES student (id) ON DELETE CASCADE,
    CONSTRAINT fk_behavior_resource FOREIGN KEY (resource_id) REFERENCES resource (id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE rating (
    student_id   BIGINT   NOT NULL,
    resource_id  BIGINT   NOT NULL,
    score        DOUBLE   NOT NULL,
    refreshed_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (student_id, resource_id),
    KEY idx_rating_resource (resource_id),
    CONSTRAINT fk_rating_student FOREIGN KEY (student_id) REFERENCES student (id) ON DELETE CASCADE,
    CONSTRAINT fk_rating_resource FOREIGN KEY (resource_id) REFERENCES resource (id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE recommendation (
    id          BIGINT       NOT NULL AUTO_INCREMENT,
    student_id  BIGINT       NOT NULL,
    resource_id BIGINT       NOT NULL,
    score       DOUBLE       NOT NULL COMMENT '融合得分',
    rank_no     INT          NOT NULL COMMENT 'Top-K 内排名',
    algorithm   VARCHAR(16)  NOT NULL COMMENT '主导通路 USER_CF/ITEM_CF/CONTENT/HOT',
    reason      VARCHAR(512) DEFAULT NULL COMMENT '可解释文案',
    score_ucf   DOUBLE       DEFAULT NULL,
    score_icf   DOUBLE       DEFAULT NULL,
    score_cb    DOUBLE       DEFAULT NULL,
    batch_date  DATE         NOT NULL,
    created_at  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_rec_student_resource_batch (student_id, resource_id, batch_date),
    KEY idx_rec_student_batch (student_id, batch_date, rank_no),
    CONSTRAINT fk_rec_student FOREIGN KEY (student_id) REFERENCES student (id) ON DELETE CASCADE,
    CONSTRAINT fk_rec_resource FOREIGN KEY (resource_id) REFERENCES resource (id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE resource_prerequisite (
    resource_id     BIGINT NOT NULL,
    prerequisite_id BIGINT NOT NULL,
    confidence      DOUBLE NOT NULL DEFAULT 1.0 COMMENT '推断置信度',
    PRIMARY KEY (resource_id, prerequisite_id),
    KEY idx_prereq_pre (prerequisite_id),
    CONSTRAINT fk_prereq_resource FOREIGN KEY (resource_id) REFERENCES resource (id) ON DELETE CASCADE,
    CONSTRAINT fk_prereq_prerequisite FOREIGN KEY (prerequisite_id) REFERENCES resource (id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
