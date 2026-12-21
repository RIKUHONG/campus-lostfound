package com.lostfound.project.service.impl;

import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.lostfound.project.dto.CategoryNode;
import com.lostfound.project.dto.SortOrder;
import com.lostfound.project.entity.Category;
import com.lostfound.project.entity.DepotItem;
import com.lostfound.project.entity.FoundItem;
import com.lostfound.project.entity.LostItem;
import com.lostfound.project.exception.CustomException;
import com.lostfound.project.mapper.CategoryMapper;
import com.lostfound.project.mapper.DepotItemMapper;
import com.lostfound.project.mapper.FoundItemMapper;
import com.lostfound.project.mapper.LostItemMapper;
import com.lostfound.project.service.CategoryService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 物品分类字典服务实现
 */
@Service
@RequiredArgsConstructor
public class CategoryServiceImpl extends ServiceImpl<CategoryMapper, Category> implements CategoryService {

    private final FoundItemMapper foundItemMapper;
    private final LostItemMapper lostItemMapper;
    private final DepotItemMapper depotItemMapper;

    @Override
    public List<CategoryNode> getTree(boolean includeDisabled) {
        List<Category> all = this.list(Wrappers.<Category>lambdaQuery()
                .orderByAsc(Category::getSortOrder)
                .orderByAsc(Category::getId));
        Map<Long, List<Category>> childrenMap = all.stream()
                .filter(c -> c.getParentId() != null && c.getParentId() != 0)
                .collect(Collectors.groupingBy(Category::getParentId, LinkedHashMap::new, Collectors.toList()));

        Map<Long, Long> refMap = loadRefCounts();
        List<CategoryNode> tree = all.stream()
                .filter(c -> c.getParentId() == null || c.getParentId() == 0)
                .map(CategoryNode::from)
                .collect(Collectors.toList());
        for (CategoryNode parent : tree) {
            List<Category> children = childrenMap.getOrDefault(parent.getId(), List.of());
            long parentRef = refMap.getOrDefault(parent.getId(), 0L);
            long childRefTotal = 0L;
            for (Category child : children) {
                CategoryNode node = CategoryNode.from(child);
                long ref = refMap.getOrDefault(child.getId(), 0L);
                node.setRefCount(ref);
                childRefTotal += ref;
                parent.getChildren().add(node);
            }
            parent.setChildCount(children.size());
            parent.setRefCount(parentRef + childRefTotal);
        }
        if (!includeDisabled) {
            tree = tree.stream()
                    .filter(p -> p.getStatus() != null && p.getStatus() == 1)
                    .peek(p -> p.setChildren(p.getChildren().stream()
                            .filter(c -> c.getStatus() != null && c.getStatus() == 1)
                            .collect(Collectors.toList())))
                    .collect(Collectors.toList());
        }
        tree.sort(Comparator.comparing(CategoryNode::getSortOrder, Comparator.nullsFirst(Comparator.naturalOrder()))
                .thenComparing(CategoryNode::getId));
        return tree;
    }

    @Override
    public Category create(Category category) {
        String name = StrUtil.trimToEmpty(category.getName());
        if (name.isEmpty() || name.length() > 20) {
            throw new CustomException("分类名称需为 1-20 字");
        }
        Long parentId = category.getParentId() == null ? 0L : category.getParentId();
        Category parent = null;
        if (parentId != 0) {
            parent = this.getById(parentId);
            if (parent == null) {
                throw new CustomException("所属大类不存在或已删除");
            }
            if (parent.getParentId() != null && parent.getParentId() != 0) {
                throw new CustomException("仅支持两级分类，不能在子类下继续新增");
            }
        }
        checkSiblingName(parentId, name, null);

        Category entity = new Category();
        entity.setParentId(parentId);
        entity.setName(name);
        entity.setSortOrder(category.getSortOrder() == null ? nextSiblingSort(parentId) : category.getSortOrder());
        // 子类默认继承大类的证件卡类标记（证件卡类下新增证件自动敏感）
        Integer inheritSensitive = parent != null ? parent.getSensitive() : null;
        entity.setSensitive(category.getSensitive() != null ? category.getSensitive()
                : (inheritSensitive != null ? inheritSensitive : 0));
        entity.setStatus(category.getStatus() == null ? 1 : category.getStatus());
        entity.setDeleted(0);
        this.save(entity);
        return entity;
    }

    @Override
    public Category update(Long id, Category param) {
        Category entity = this.getById(id);
        if (entity == null) {
            throw new CustomException("分类不存在或已删除");
        }
        if (StrUtil.isNotBlank(param.getName())) {
            String name = param.getName().trim();
            if (name.length() > 20) {
                throw new CustomException("分类名称不能超过 20 字");
            }
            checkSiblingName(entity.getParentId(), name, id);
            entity.setName(name);
        }
        if (param.getSortOrder() != null) {
            entity.setSortOrder(param.getSortOrder());
        }
        if (param.getSensitive() != null) {
            entity.setSensitive(param.getSensitive());
        }
        if (param.getStatus() != null) {
            entity.setStatus(param.getStatus());
        }
        this.updateById(entity);
        return entity;
    }

    @Override
    public void delete(Long id) {
        Category entity = this.getById(id);
        if (entity == null) {
            throw new CustomException("分类不存在或已删除");
        }
        long childCount = this.count(Wrappers.<Category>lambdaQuery().eq(Category::getParentId, id));
        if (childCount > 0) {
            throw new CustomException("该大类下还有 " + childCount + " 个子类，请先删除全部子类");
        }
        long refs = countRefs(id);
        if (refs > 0) {
            throw new CustomException("已有 " + refs + " 条招领/寻物/台账信息使用该分类，无法删除；如不再使用可改为停用");
        }
        this.removeById(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateSort(List<SortOrder> orders) {
        if (orders == null || orders.isEmpty()) {
            throw new CustomException("请提供要调整排序的分类");
        }
        for (SortOrder order : orders) {
            if (order.getId() == null || order.getSortOrder() == null) {
                continue;
            }
            this.update(Wrappers.<Category>lambdaUpdate()
                    .eq(Category::getId, order.getId())
                    .set(Category::getSortOrder, order.getSortOrder()));
        }
    }

    @Override
    public boolean isSensitive(Long categoryId) {
        if (categoryId == null) {
            return false;
        }
        Category category = this.getById(categoryId);
        if (category == null) {
            return false;
        }
        if (category.getSensitive() != null && category.getSensitive() == 1) {
            return true;
        }
        if (category.getParentId() != null && category.getParentId() != 0) {
            Category parent = this.getById(category.getParentId());
            return parent != null && parent.getSensitive() != null && parent.getSensitive() == 1;
        }
        return false;
    }

    @Override
    public String buildFullPath(Long categoryId) {
        if (categoryId == null) {
            return "";
        }
        Category category = this.getById(categoryId);
        if (category == null) {
            return "";
        }
        if (category.getParentId() == null || category.getParentId() == 0) {
            return category.getName();
        }
        Category parent = this.getById(category.getParentId());
        return parent == null ? category.getName() : parent.getName() + "-" + category.getName();
    }

    /**
     * 招领/寻物/台账三表对分类的引用计数（key=category_id，GROUP BY 聚合）
     */
    private Map<Long, Long> loadRefCounts() {
        Map<Long, Long> counts = new HashMap<>();
        foundItemMapper.selectMaps(new QueryWrapper<FoundItem>()
                        .select("category_id AS refId", "COUNT(*) AS cnt").groupBy("category_id"))
                .forEach(row -> mergeCount(counts, row));
        lostItemMapper.selectMaps(new QueryWrapper<LostItem>()
                        .select("category_id AS refId", "COUNT(*) AS cnt").groupBy("category_id"))
                .forEach(row -> mergeCount(counts, row));
        depotItemMapper.selectMaps(new QueryWrapper<DepotItem>()
                        .select("category_id AS refId", "COUNT(*) AS cnt").groupBy("category_id"))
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

    private long countRefs(Long categoryId) {
        long total = 0;
        total += foundItemMapper.selectCount(Wrappers.<FoundItem>lambdaQuery().eq(FoundItem::getCategoryId, categoryId));
        total += lostItemMapper.selectCount(Wrappers.<LostItem>lambdaQuery().eq(LostItem::getCategoryId, categoryId));
        total += depotItemMapper.selectCount(Wrappers.<DepotItem>lambdaQuery().eq(DepotItem::getCategoryId, categoryId));
        return total;
    }

    private void checkSiblingName(Long parentId, String name, Long excludeId) {
        Long pid = parentId == null ? 0L : parentId;
        long same = this.count(Wrappers.<Category>lambdaQuery()
                .eq(Category::getParentId, pid)
                .eq(Category::getName, name)
                .ne(excludeId != null, Category::getId, excludeId));
        if (same > 0) {
            throw new CustomException("同级下已存在同名分类「" + name + "」");
        }
    }

    private int nextSiblingSort(Long parentId) {
        Long pid = parentId == null ? 0L : parentId;
        List<Category> siblings = this.list(Wrappers.<Category>lambdaQuery()
                .eq(Category::getParentId, pid)
                .orderByDesc(Category::getSortOrder)
                .last("limit 1"));
        return siblings.isEmpty() ? 0 : siblings.get(0).getSortOrder() + 10;
    }
}
