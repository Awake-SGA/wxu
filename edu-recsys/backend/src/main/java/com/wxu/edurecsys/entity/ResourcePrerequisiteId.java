package com.wxu.edurecsys.entity;

import java.io.Serializable;
import java.util.Objects;

public class ResourcePrerequisiteId implements Serializable {

    private Long resourceId;
    private Long prerequisiteId;

    public ResourcePrerequisiteId() {
    }

    public ResourcePrerequisiteId(Long resourceId, Long prerequisiteId) {
        this.resourceId = resourceId;
        this.prerequisiteId = prerequisiteId;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof ResourcePrerequisiteId that)) return false;
        return Objects.equals(resourceId, that.resourceId) && Objects.equals(prerequisiteId, that.prerequisiteId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(resourceId, prerequisiteId);
    }
}
