package com.wxu.edurecsys.repository;

import com.wxu.edurecsys.entity.Resource;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ResourceRepository extends JpaRepository<Resource, Long> {

    @Query("""
            SELECT r FROM Resource r
            LEFT JOIN FETCH r.teacher
            WHERE (:keyword IS NULL
                   OR r.title LIKE CONCAT('%', :keyword, '%')
                   OR CAST(r.id AS string) = :keyword)
              AND (:type IS NULL OR r.type = :type)
              AND (:subject IS NULL OR r.subject = :subject)
              AND (:status IS NULL OR r.status = :status)
            """)
    Page<Resource> search(@Param("keyword") String keyword,
                          @Param("type") String type,
                          @Param("subject") String subject,
                          @Param("status") Integer status,
                          Pageable pageable);
}
