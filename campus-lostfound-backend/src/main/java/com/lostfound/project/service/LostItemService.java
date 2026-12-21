package com.lostfound.project.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.IService;
import com.lostfound.project.dto.ItemHallQuery;
import com.lostfound.project.dto.ItemMineQuery;
import com.lostfound.project.dto.ItemSaveResult;
import com.lostfound.project.dto.LostItemDTO;
import com.lostfound.project.dto.LostItemDetailDTO;
import com.lostfound.project.dto.LostItemSaveRequest;
import com.lostfound.project.entity.LostItem;

/**
 * 寻物启事信息服务（发布中心 + 寻物大厅）
 * 创建/编辑提交后状态一律为 0 待审核；user_id 一律由调用方从登录态传入
 */
public interface LostItemService extends IService<LostItem> {

    /**
     * 发布寻物启事（状态 0 待审核；标题/描述过敏感词；证件卡类返回脱敏提示）
     */
    ItemSaveResult create(LostItemSaveRequest request, Long userId);

    /**
     * 编辑并重新提交（状态回 0 待审核，审核留痕清空；已找到状态不可编辑）
     */
    ItemSaveResult resubmit(Long id, LostItemSaveRequest request, Long userId);

    /**
     * 我的寻物发布列表（分页 + 状态筛选，证件卡类标题脱敏）
     */
    Page<LostItemDTO> mine(ItemMineQuery query, Long userId);

    /**
     * 寻物大厅分页（公开；仅寻找中，分类/地点/时间段/关键词/排序五维筛选，
     * 证件卡类标题与摘要无差别脱敏）
     */
    Page<LostItemDTO> hallPage(ItemHallQuery query);

    /**
     * 寻物详情（待审核仅本人/管理员可见；证件卡类标题与描述脱敏；组装相似推荐）
     *
     * @param adminView 当前操作人是否管理员
     * @param trackView 是否累计浏览量（详情页访问计数，编辑回填传 false）
     */
    LostItemDetailDTO detail(Long id, Long currentUserId, boolean adminView, boolean trackView);

    /**
     * 主动关闭（必填原因；已找到/已关闭状态不可操作）
     */
    void close(Long id, String reason, Long userId);
}
