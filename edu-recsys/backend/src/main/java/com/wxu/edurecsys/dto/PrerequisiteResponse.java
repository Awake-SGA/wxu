package com.wxu.edurecsys.dto;

import lombok.Data;

@Data
public class PrerequisiteResponse {

    private Long prerequisiteId;
    private String prerequisiteTitle;
    private Double confidence;
}
