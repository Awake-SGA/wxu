package com.wxu.edurecsys.dto;

import lombok.Data;

@Data
public class ResourceConceptResponse {

    private Long conceptId;
    private String conceptName;
    private String subject;
    private Double weight;
}
