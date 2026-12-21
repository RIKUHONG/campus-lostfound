package com.lostfound.project.dto;

import com.lostfound.project.entity.Location;
import lombok.Data;

import java.util.ArrayList;
import java.util.List;

/**
 * 地点树节点（前台级联选择与管理端校区-建筑联动共用）
 */
@Data
public class LocationNode {

    private Long id;

    private Long parentId;

    private String name;

    /**
     * 类型（campus-校区, building-建筑, zone-区域）
     */
    private String type;

    private Integer sortOrder;

    private Integer status;

    /**
     * 全路径（如"主校区/图书馆"，代码拼装）
     */
    private String fullPath;

    /**
     * 子级数量（校区）
     */
    private Integer childCount;

    /**
     * 被招领/寻物引用次数（校区聚合子级引用）
     */
    private Long refCount;

    private List<LocationNode> children = new ArrayList<>();

    public static LocationNode from(Location location) {
        LocationNode node = new LocationNode();
        node.setId(location.getId());
        node.setParentId(location.getParentId());
        node.setName(location.getName());
        node.setType(location.getType());
        node.setSortOrder(location.getSortOrder());
        node.setStatus(location.getStatus());
        node.setChildCount(0);
        node.setRefCount(0L);
        return node;
    }
}
