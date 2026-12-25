package com.wxu.edurecsys.dto;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class MyResourceItem {

    private Long resourceId;
    private String title;
    private String type;
    private String subject;
    private String teacherName;
    private String action;
    private Double value;
    private LocalDateTime time;
}
