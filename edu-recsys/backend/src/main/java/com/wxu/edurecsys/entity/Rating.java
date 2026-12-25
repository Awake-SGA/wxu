package com.wxu.edurecsys.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "rating")
@IdClass(RatingId.class)
public class Rating {

    @Id
    @Column(name = "student_id")
    private Long studentId;

    @Id
    @Column(name = "resource_id")
    private Long resourceId;

    @Column(nullable = false)
    private Double score;

    @Column(name = "refreshed_at")
    private LocalDateTime refreshedAt;
}
