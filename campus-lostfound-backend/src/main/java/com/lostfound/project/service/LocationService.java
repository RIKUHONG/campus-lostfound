package com.lostfound.project.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.lostfound.project.dto.LocationNode;
import com.lostfound.project.dto.SortOrder;
import com.lostfound.project.entity.Location;

import java.util.List;

/**
 * 地点字典服务（两级：校区 → 建筑/区域）
 */
public interface LocationService extends IService<Location> {

    /**
     * 地点树（includeDisabled=false 仅启用节点，供前台级联选择与筛选）
     */
    List<LocationNode> getTree(boolean includeDisabled);

    /**
     * 新增地点（顶级仅 campus，子级 building/zone，同层级禁止重名）
     */
    Location create(Location location);

    /**
     * 更新地点（名称/类型/排序/状态，不支持调整层级）
     */
    Location update(Long id, Location param);

    /**
     * 删除地点（存在子级或被物品信息引用时拒绝）
     */
    void delete(Long id);

    /**
     * 批量调整排序号
     */
    void updateSort(List<SortOrder> orders);

    /**
     * 地点全路径（如"主校区/图书馆"，校区返回单名）
     */
    String buildFullPath(Long locationId);
}
