package com.wxu.edurecsys.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "resource_concept")
@IdClass(ResourceConceptId.class)
public class ResourceConcept {

    @Id
    @Column(name = "resource_id")
    private Long resourceId;

    @Id
    @Column(name = "concept_id")
    private Long conceptId;

    @Column(nullable = false)
    private Double weight = 1.0;
}
