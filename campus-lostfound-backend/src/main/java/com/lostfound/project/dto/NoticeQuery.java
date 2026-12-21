package com.lostfound.project.dto;

import lombok.Data;

/**
 * 公告列表查询（管理端全量 / 招领处固定 type=staff）
 */
@Data
public class NoticeQuery {

    /** 关键词（标题 LIKE） */
    private String keyword;

    /** 类型筛选（platform/staff，可空=全部） */
    private String type;

    /** 状态筛选（1-上线, 0-下线，null=全部） */
    private Integer status;

    private Integer pageNum;

    private Integer pageSize;
}
