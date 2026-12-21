package com.lostfound.project.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.lostfound.project.dto.AuditActionRequest;
import com.lostfound.project.dto.ItemAuditDTO;
import com.lostfound.project.dto.ItemAuditDetailDTO;
import com.lostfound.project.dto.ItemAuditQuery;

import java.util.List;
import java.util.Map;

/**
 * 管理端内容审核与信息生命周期服务
 * pass：0→上架并触发异步自动匹配（TASK009 接管）；reject：0→关闭并通知发布者（理由必填）；
 * takedown：已上架信息违规下架（理由必填，留 close_reason + 操作人）
 */
public interface AuditService {

    /**
     * 生命周期分页（type = found / lost；状态/关键词/分类/校区/来源/时间组合筛选）
     */
    Page<ItemAuditDTO> page(String type, ItemAuditQuery query);

    /**
     * 两类信息各状态计数（状态 tab 角标，与真实数据一致）
     *
     * @return {found: [{status, count}...], lost: [{status, count}...]}
     */
    Map<String, List<StatusCount>> counts();

    /**
     * 审核详情预览（原文 + 图片组 + AI 特征 + 敏感词命中 + 发布者与审核留痕）
     */
    ItemAuditDetailDTO detail(String type, Long id);

    /**
     * 执行审核动作（action = pass / reject / takedown），审核人与时间留痕
     */
    void audit(String type, Long id, AuditActionRequest request, Long auditUserId);

    /**
     * 状态计数行
     */
    record StatusCount(Integer status, Long count) {
    }
}
