package com.wxu.edurecsys.repository;

import com.wxu.edurecsys.entity.Recommendation;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;

public interface RecommendationRepository extends JpaRepository<Recommendation, Long> {

    List<Recommendation> findByStudentIdAndBatchDateOrderByRankNoAsc(Long studentId, LocalDate batchDate);

    List<Recommendation> findByStudentIdOrderByBatchDateDescRankNoAsc(Long studentId);

    List<Recommendation> findByBatchDate(LocalDate batchDate);
}
