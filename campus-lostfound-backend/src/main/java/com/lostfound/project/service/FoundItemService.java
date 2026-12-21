package com.lostfound.project.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.IService;
import com.lostfound.project.dto.FoundItemDTO;
import com.lostfound.project.dto.FoundItemDetailDTO;
import com.lostfound.project.dto.FoundItemSaveRequest;
import com.lostfound.project.dto.ItemHallQuery;
import com.lostfound.project.dto.ItemMineQuery;
import com.lostfound.project.dto.ItemSaveResult;
import com.lostfound.project.entity.FoundItem;

/**
 * 拾获招领信息服务（发布中心 + 招领大厅）
 * 创建/编辑提交后状态一律为 0 待审核；user_id 一律由调用方从登录态传入
 */
public interface FoundItemService extends IService<FoundItem> {

    /**
     * 发布拾获招领（状态 0 待审核；标题/描述过敏感词；证件卡类返回脱敏提示）
     */
    ItemSaveResult create(FoundItemSaveRequest request, Long userId);

    /**
     * 编辑并重新提交（状态回 0 待审核，审核留痕清空；待认领/已归还状态不可编辑）
     */
    ItemSaveResult resubmit(Long id, FoundItemSaveRequest request, Long userId);

    /**
     * 我的招领发布列表（分页 + 状态筛选，证件卡类标题脱敏）
     */
    Page<FoundItemDTO> mine(ItemMineQuery query, Long userId);

    /**
     * 招领大厅分页（公开；仅招领中/待认领，分类/地点/时间段/关键词/排序五维筛选，
     * 证件卡类标题与摘要无差别脱敏）
     */
    Page<FoundItemDTO> hallPage(ItemHallQuery query);

    /**
     * 招领详情（待审核仅本人/管理员可见；证件卡类标题与描述脱敏；组装相似推荐与代管台账信息）
     *
     * @param adminView 当前操作人是否管理员
     * @param trackView 是否累计浏览量（详情页访问计数，编辑回填传 false）
     */
    FoundItemDetailDTO detail(Long id, Long currentUserId, boolean adminView, boolean trackView);

    /**
     * 主动关闭（必填原因；已归还/已关闭状态不可操作）
     */
    void close(Long id, String reason, Long userId);
}
