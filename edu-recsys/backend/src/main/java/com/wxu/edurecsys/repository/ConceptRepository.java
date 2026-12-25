package com.wxu.edurecsys.repository;

import com.wxu.edurecsys.entity.Concept;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ConceptRepository extends JpaRepository<Concept, Long> {
}
