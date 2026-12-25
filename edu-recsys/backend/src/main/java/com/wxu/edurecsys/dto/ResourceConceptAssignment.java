package com.wxu.edurecsys.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.util.List;

@Data
public class ResourceConceptAssignment {

    @NotNull
    private List<Item> items;

    @Data
    public static class Item {
        @NotNull
        private Long conceptId;
        private Double weight = 1.0;
    }
}
