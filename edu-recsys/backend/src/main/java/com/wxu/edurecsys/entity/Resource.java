package com.wxu.edurecsys.entity;

import com.wxu.edurecsys.entity.base.BaseEntity;
import jakarta.persistence.*;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "resource")
public class Resource extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 255)
    private String title;

    @Column(nullable = false, length = 16)
    private String type;

    @Column(length = 64)
    private String subject;

    private Integer difficulty;

    @Column(name = "min_grade")
    private Integer minGrade;

    @Column(name = "cover_url", length = 512)
    private String coverUrl;

    @Column(length = 512)
    private String url;

    @Column(columnDefinition = "TEXT")
    private String description;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "teacher_id")
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    private Teacher teacher;

    @Column(nullable = false)
    private Integer status = 1;
}
