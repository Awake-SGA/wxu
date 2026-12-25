package com.wxu.edurecsys.entity;

import java.io.Serializable;
import java.util.Objects;

public class RatingId implements Serializable {

    private Long studentId;
    private Long resourceId;

    public RatingId() {
    }

    public RatingId(Long studentId, Long resourceId) {
        this.studentId = studentId;
        this.resourceId = resourceId;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof RatingId that)) return false;
        return Objects.equals(studentId, that.studentId) && Objects.equals(resourceId, that.resourceId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(studentId, resourceId);
    }
}
