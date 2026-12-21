package com.lostfound.project.service.impl;

import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.lostfound.project.dto.LocationNode;
import com.lostfound.project.dto.SortOrder;
import com.lostfound.project.entity.FoundItem;
import com.lostfound.project.entity.Location;
import com.lostfound.project.entity.LostItem;
import com.lostfound.project.exception.CustomException;
import com.lostfound.project.mapper.FoundItemMapper;
import com.lostfound.project.mapper.LocationMapper;
import com.lostfound.project.mapper.LostItemMapper;
import com.lostfound.project.service.LocationService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 地点字典服务实现
 */
@Service
@RequiredArgsConstructor
public class LocationServiceImpl extends ServiceImpl<LocationMapper, Location> implements LocationService {

    private static final Set<String> TOP_TYPES = Set.of("campus");
    private static final Set<String> CHILD_TYPES = Set.of("building", "zone");

    private final FoundItemMapper foundItemMapper;
    private final LostItemMapper lostItemMapper;

    @Override
    public List<LocationNode> getTree(boolean includeDisabled) {
        List<Location> all = this.list(Wrappers.<Location>lambdaQuery()
                .orderByAsc(Location::getSortOrder)
                .orderByAsc(Location::getId));
        Map<Long, List<Location>> childrenMap = all.stream()
                .filter(l -> l.getParentId() != null && l.getParentId() != 0)
                .collect(Collectors.groupingBy(Location::getParentId, LinkedHashMap::new, Collectors.toList()));

        Map<Long, Long> refMap = loadRefCounts();
        List<LocationNode> tree = all.stream()
                .filter(l -> l.getParentId() == null || l.getParentId() == 0)
                .map(l -> {
                    LocationNode node = LocationNode.from(l);
                    node.setFullPath(l.getName());
                    return node;
                })
                .collect(Collectors.toList());
        for (LocationNode parent : tree) {
            List<Location> children = childrenMap.getOrDefault(parent.getId(), List.of());
            long childRefTotal = 0L;
            for (Location child : children) {
                LocationNode node = LocationNode.from(child);
                long ref = refMap.getOrDefault(child.getId(), 0L);
                node.setRefCount(ref);
                node.setFullPath(parent.getName() + "/" + child.getName());
                childRefTotal += ref;
                parent.getChildren().add(node);
            }
            parent.setChildCount(children.size());
            parent.setRefCount(refMap.getOrDefault(parent.getId(), 0L) + childRefTotal);
        }
        if (!includeDisabled) {
            tree = tree.stream()
                    .filter(p -> p.getStatus() != null && p.getStatus() == 1)
                    .peek(p -> p.setChildren(p.getChildren().stream()
                            .filter(c -> c.getStatus() != null && c.getStatus() == 1)
                            .collect(Collectors.toList())))
                    .collect(Collectors.toList());
        }
        tree.sort(Comparator.comparing(LocationNode::getSortOrder, Comparator.nullsFirst(Comparator.naturalOrder()))
                .thenComparing(LocationNode::getId));
        return tree;
    }

    @Override
    public Location create(Location location) {
        String name = StrUtil.trimToEmpty(location.getName());
        if (name.isEmpty() || name.length() > 30) {
            throw new CustomException("地点名称需为 1-30 字");
        }
        Long parentId = location.getParentId() == null ? 0L : location.getParentId();
        String type = StrUtil.trimToEmpty(location.getType());
        Location parent = null;
        if (parentId != 0) {
            parent = this.getById(parentId);
            if (parent == null) {
                throw new CustomException("所属校区不存在或已删除");
            }
            if (parent.getParentId() != null && parent.getParentId() != 0) {
                throw new CustomException("仅支持两级地点，不能在建筑/区域下继续新增");
            }
            if (type.isEmpty()) {
                type = "building";
            }
            if (!CHILD_TYPES.contains(type)) {
                throw new CustomException("校区下的地点类型仅支持 building（建筑）/ zone（区域）");
            }
        } else {
            type = "campus";
        }
        checkSiblingName(parentId, name, null);

        Location entity = new Location();
        entity.setParentId(parentId);
        entity.setName(name);
        entity.setType(type);
        entity.setSortOrder(location.getSortOrder() == null ? nextSiblingSort(parentId) : location.getSortOrder());
        entity.setStatus(location.getStatus() == null ? 1 : location.getStatus());
        entity.setDeleted(0);
        this.save(entity);
        return entity;
    }

    @Override
    public Location update(Long id, Location param) {
        Location entity = this.getById(id);
        if (entity == null) {
            throw new CustomException("地点不存在或已删除");
        }
        boolean isTop = entity.getParentId() == null || entity.getParentId() == 0;
        if (StrUtil.isNotBlank(param.getName())) {
            String name = param.getName().trim();
            if (name.length() > 30) {
                throw new CustomException("地点名称不能超过 30 字");
            }
            checkSiblingName(entity.getParentId(), name, id);
            entity.setName(name);
        }
        if (StrUtil.isNotBlank(param.getType())) {
            String type = param.getType().trim();
            Set<String> allowed = isTop ? TOP_TYPES : CHILD_TYPES;
            if (!allowed.contains(type)) {
                throw new CustomException(isTop ? "校区类型固定为 campus" : "校区下的地点类型仅支持 building / zone");
            }
            entity.setType(type);
        }
        if (param.getSortOrder() != null) {
            entity.setSortOrder(param.getSortOrder());
        }
        if (param.getStatus() != null) {
            entity.setStatus(param.getStatus());
        }
        this.updateById(entity);
        return entity;
    }

    @Override
    public void delete(Long id) {
        Location entity = this.getById(id);
        if (entity == null) {
            throw new CustomException("地点不存在或已删除");
        }
        long childCount = this.count(Wrappers.<Location>lambdaQuery().eq(Location::getParentId, id));
        if (childCount > 0) {
            throw new CustomException("该校区下还有 " + childCount + " 个建筑/区域，请先删除全部子级地点");
        }
        long refs = foundItemMapper.selectCount(Wrappers.<FoundItem>lambdaQuery().eq(FoundItem::getLocationId, id))
                + lostItemMapper.selectCount(Wrappers.<LostItem>lambdaQuery().eq(LostItem::getLocationId, id));
        if (refs > 0) {
            throw new CustomException("已有 " + refs + " 条招领/寻物信息使用该地点，无法删除；如不再使用可改为停用");
        }
        this.removeById(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateSort(List<SortOrder> orders) {
        if (orders == null || orders.isEmpty()) {
            throw new CustomException("请提供要调整排序的地点");
        }
        for (SortOrder order : orders) {
            if (order.getId() == null || order.getSortOrder() == null) {
                continue;
            }
            this.update(Wrappers.<Location>lambdaUpdate()
                    .eq(Location::getId, order.getId())
                    .set(Location::getSortOrder, order.getSortOrder()));
        }
    }

    @Override
    public String buildFullPath(Long locationId) {
        if (locationId == null) {
            return "";
        }
        Location location = this.getById(locationId);
        if (location == null) {
            return "";
        }
        if (location.getParentId() == null || location.getParentId() == 0) {
            return location.getName();
        }
        Location parent = this.getById(location.getParentId());
        return parent == null ? location.getName() : parent.getName() + "/" + location.getName();
    }

    /**
     * 招领/寻物两表对地点的引用计数（key=location_id，GROUP BY 聚合）
     */
    private Map<Long, Long> loadRefCounts() {
        Map<Long, Long> counts = new HashMap<>();
        foundItemMapper.selectMaps(new QueryWrapper<FoundItem>()
                        .select("location_id AS refId", "COUNT(*) AS cnt").groupBy("location_id"))
                .forEach(row -> mergeCount(counts, row));
        lostItemMapper.selectMaps(new QueryWrapper<LostItem>()
                        .select("location_id AS refId", "COUNT(*) AS cnt").groupBy("location_id"))
                .forEach(row -> mergeCount(counts, row));
        return counts;
    }

    private void mergeCount(Map<Long, Long> target, Map<String, Object> row) {
        Number id = (Number) row.get("refId");
        Number cnt = (Number) row.get("cnt");
        if (id != null && cnt != null) {
            target.merge(id.longValue(), cnt.longValue(), Long::sum);
        }
    }

    private void checkSiblingName(Long parentId, String name, Long excludeId) {
        Long pid = parentId == null ? 0L : parentId;
        long same = this.count(Wrappers.<Location>lambdaQuery()
                .eq(Location::getParentId, pid)
                .eq(Location::getName, name)
                .ne(excludeId != null, Location::getId, excludeId));
        if (same > 0) {
            throw new CustomException("同级下已存在同名地点「" + name + "」");
        }
    }

    private int nextSiblingSort(Long parentId) {
        Long pid = parentId == null ? 0L : parentId;
        List<Location> siblings = this.list(Wrappers.<Location>lambdaQuery()
                .eq(Location::getParentId, pid)
                .orderByDesc(Location::getSortOrder)
                .last("limit 1"));
        return siblings.isEmpty() ? 0 : siblings.get(0).getSortOrder() + 10;
    }
}
