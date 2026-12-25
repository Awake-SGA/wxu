package com.wxu.edurecsys.dto;

import lombok.Data;

@Data
public class UpdateProfileRequest {

    private String realName;
    private String major;
    private Integer grade;
    private String interestTags;
}
