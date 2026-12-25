package com.wxu.edurecsys.entity;

import java.io.Serializable;
import java.util.Objects;

public class ResourceConceptId implements Serializable {

    private Long resourceId;
    private Long conceptId;

    public ResourceConceptId() {
    }

    public ResourceConceptId(Long resourceId, Long conceptId) {
        this.resourceId = resourceId;
        this.conceptId = conceptId;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof ResourceConceptId that)) return false;
        return Objects.equals(resourceId, that.resourceId) && Objects.equals(conceptId, that.conceptId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(resourceId, conceptId);
    }
}
