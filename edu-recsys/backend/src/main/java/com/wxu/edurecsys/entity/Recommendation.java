package com.wxu.edurecsys.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "recommendation")
public class Recommendation {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "student_id", nullable = false)
    private Long studentId;

    @Column(name = "resource_id", nullable = false)
    private Long resourceId;

    @Column(nullable = false)
    private Double score;

    @Column(name = "rank_no", nullable = false)
    private Integer rankNo;

    @Column(nullable = false, length = 16)
    private String algorithm;

    @Column(length = 512)
    private String reason;

    @Column(name = "score_ucf")
    private Double scoreUcf;

    @Column(name = "score_icf")
    private Double scoreIcf;

    @Column(name = "score_cb")
    private Double scoreCb;

    @Column(name = "batch_date", nullable = false)
    private LocalDate batchDate;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;
}
