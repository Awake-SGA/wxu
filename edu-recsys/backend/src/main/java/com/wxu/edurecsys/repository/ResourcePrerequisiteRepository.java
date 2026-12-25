package com.wxu.edurecsys.repository;

import com.wxu.edurecsys.entity.ResourcePrerequisite;
import com.wxu.edurecsys.entity.ResourcePrerequisiteId;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ResourcePrerequisiteRepository extends JpaRepository<ResourcePrerequisite, ResourcePrerequisiteId> {

    List<ResourcePrerequisite> findByResourceId(Long resourceId);

    void deleteByResourceId(Long resourceId);
}
