package com.wxu.edurecsys.repository;

import com.wxu.edurecsys.entity.Behavior;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface BehaviorRepository extends JpaRepository<Behavior, Long> {

    List<Behavior> findByStudentId(Long studentId);

    List<Behavior> findByStudentIdOrderByCreatedAtDesc(Long studentId);

    List<Behavior> findByStudentIdAndActionOrderByCreatedAtDesc(Long studentId, String action);

    List<Behavior> findByStudentIdAndResourceIdAndAction(Long studentId, Long resourceId, String action);

    void deleteByStudentIdAndResourceIdAndAction(Long studentId, Long resourceId, String action);
}
