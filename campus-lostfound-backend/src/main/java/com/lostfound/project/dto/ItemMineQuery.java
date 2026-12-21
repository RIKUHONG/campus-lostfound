package com.lostfound.project.dto;

import lombok.Data;

/**
 * 我的发布列表查询（分页 + 状态筛选，招领/寻物共用）
 */
@Data
public class ItemMineQuery {

    private Integer pageNum = 1;

    private Integer pageSize = 10;

    /** 状态筛选（null 查全部；招领 0-4 / 寻物 0-3） */
    private Integer status;
}
