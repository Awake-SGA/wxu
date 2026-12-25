package com.wxu.edurecsys.repository;

import com.wxu.edurecsys.entity.ResourceConcept;
import com.wxu.edurecsys.entity.ResourceConceptId;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ResourceConceptRepository extends JpaRepository<ResourceConcept, ResourceConceptId> {

    List<ResourceConcept> findByResourceId(Long resourceId);

    void deleteByResourceId(Long resourceId);
}
