package com.lostfound.project.dto;

import lombok.Data;

/**
 * 感谢墙运营列表查询：关键词（内容）/方向/精选/隐藏组合筛选
 */
@Data
public class ThanksAdminQuery {

    private Integer pageNum = 1;

    private Integer pageSize = 10;

    /** 内容关键词（LIKE） */
    private String keyword;

    /** thanks_to_finder 致拾获方 / thanks_to_owner 致失主（null 全部） */
    private String direction;

    /** 精选筛选（null 全部） */
    private Boolean featured;

    /** 隐藏筛选（null 全部） */
    private Boolean hidden;
}
