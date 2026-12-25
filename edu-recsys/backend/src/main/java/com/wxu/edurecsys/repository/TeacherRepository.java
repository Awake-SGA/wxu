package com.wxu.edurecsys.repository;

import com.wxu.edurecsys.entity.Teacher;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TeacherRepository extends JpaRepository<Teacher, Long> {
}
