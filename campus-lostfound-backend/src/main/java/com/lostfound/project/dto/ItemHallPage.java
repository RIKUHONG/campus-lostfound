package com.lostfound.project.dto;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.Getter;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** 大厅分页及同条件下的分类数量；分类统计不受当前分类、分页和排序限制。 */
@Getter
public class ItemHallPage<T> extends Page<T> {
    private final Map<Long, Long> categoryCounts = new LinkedHashMap<>();

    public ItemHallPage(Page<?> page, List<T> records, List<Map<String, Object>> groups) {
        super(page.getCurrent(), page.getSize(), page.getTotal());
        setRecords(records);
        for (Map<String, Object> group : groups) {
            Number category = (Number) group.get("category_id");
            if (category != null) {
                categoryCounts.put(category.longValue(), ((Number) group.get("item_count")).longValue());
            }
        }
    }
}
