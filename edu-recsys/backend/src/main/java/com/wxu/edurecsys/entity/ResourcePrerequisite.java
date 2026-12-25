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
@Table(name = "resource_prerequisite")
@IdClass(ResourcePrerequisiteId.class)
public class ResourcePrerequisite {

    @Id
    @Column(name = "resource_id")
    private Long resourceId;

    @Id
    @Column(name = "prerequisite_id")
    private Long prerequisiteId;

    @Column(nullable = false)
    private Double confidence = 1.0;
}
