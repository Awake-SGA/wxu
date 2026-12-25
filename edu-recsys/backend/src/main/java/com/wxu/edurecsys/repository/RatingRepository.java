package com.wxu.edurecsys.repository;

import com.wxu.edurecsys.entity.Rating;
import com.wxu.edurecsys.entity.RatingId;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface RatingRepository extends JpaRepository<Rating, RatingId> {

    List<Rating> findByStudentId(Long studentId);

    List<Rating> findByStudentIdOrderByRefreshedAtDesc(Long studentId);
}
