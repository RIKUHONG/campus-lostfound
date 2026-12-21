package com.lostfound.project.dto;

import lombok.Data;

/**
 * 字典排序项（分类/地点批量调整排序号）
 */
@Data
public class SortOrder {

    private Long id;

    private Integer sortOrder;
}
