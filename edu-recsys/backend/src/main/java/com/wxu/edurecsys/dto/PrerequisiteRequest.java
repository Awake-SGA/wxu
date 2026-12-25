package com.wxu.edurecsys.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.util.List;

@Data
public class PrerequisiteRequest {

    @NotNull
    private List<Item> items;

    @Data
    public static class Item {
        @NotNull
        private Long prerequisiteId;
        private Double confidence = 1.0;
    }
}
