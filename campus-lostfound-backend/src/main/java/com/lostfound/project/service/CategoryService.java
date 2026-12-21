package com.lostfound.project.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.lostfound.project.dto.CategoryNode;
import com.lostfound.project.dto.SortOrder;
import com.lostfound.project.entity.Category;

import java.util.List;

/**
 * 物品分类字典服务（两级：大类/子类）
 */
public interface CategoryService extends IService<Category> {

    /**
     * 分类树（includeDisabled=false 仅启用节点，供前台级联与筛选）
     */
    List<CategoryNode> getTree(boolean includeDisabled);

    /**
     * 新增分类（parent 必须为顶级或 0，同层级禁止重名）
     */
    Category create(Category category);

    /**
     * 更新分类（名称/排序/证件标记/状态，不支持调整层级）
     */
    Category update(Long id, Category param);

    /**
     * 删除分类（存在子类或被物品信息引用时拒绝）
     */
    void delete(Long id);

    /**
     * 批量调整排序号
     */
    void updateSort(List<SortOrder> orders);

    /**
     * 判断分类是否证件卡类（子类或其所属大类任一标记即视为敏感）
     */
    boolean isSensitive(Long categoryId);

    /**
     * 分类全路径（如"电子设备-耳机"，顶级返回单名）
     */
    String buildFullPath(Long categoryId);
}
