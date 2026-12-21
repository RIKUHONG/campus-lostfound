package com.lostfound.project.dto;

import com.lostfound.project.entity.Category;
import lombok.Data;

import java.util.ArrayList;
import java.util.List;

/**
 * 分类树节点（前台级联筛选与管理端两级表格共用）
 */
@Data
public class CategoryNode {

    private Long id;

    private Long parentId;

    private String name;

    private Integer sortOrder;

    /**
     * 证件卡类标记（1-需脱敏展示并走招领处核验）
     */
    private Integer sensitive;

    private Integer status;

    /**
     * 子类数量（大类）
     */
    private Integer childCount;

    /**
     * 被招领/寻物/台账引用次数（大类聚合子类引用）
     */
    private Long refCount;

    private List<CategoryNode> children = new ArrayList<>();

    public static CategoryNode from(Category category) {
        CategoryNode node = new CategoryNode();
        node.setId(category.getId());
        node.setParentId(category.getParentId());
        node.setName(category.getName());
        node.setSortOrder(category.getSortOrder());
        node.setSensitive(category.getSensitive());
        node.setStatus(category.getStatus());
        node.setChildCount(0);
        node.setRefCount(0L);
        return node;
    }
}
