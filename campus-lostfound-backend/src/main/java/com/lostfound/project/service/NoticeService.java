package com.lostfound.project.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.lostfound.project.dto.NoticeDetailVO;
import com.lostfound.project.dto.NoticeQuery;
import com.lostfound.project.dto.NoticeSaveRequest;
import com.lostfound.project.dto.NoticeStatsVO;
import com.lostfound.project.dto.NoticeVO;

/**
 * 公告/招领处通知服务：富文本清洗落库、置顶与上下线、上线全站广播
 * （notification 落库 + WebSocket 实时推送，复用 TASK011 NotificationService）
 */
public interface NoticeService {

    /** 管理端分页（全类型全状态，可组合筛选） */
    Page<NoticeVO> adminPage(NoticeQuery query);

    /** 招领处分页（固定 type=staff） */
    Page<NoticeVO> staffPage(NoticeQuery query);

    /** 编辑用详情（含完整正文，管理端/招领处按权限取用） */
    NoticeDetailVO detail(Long id);

    /** 运营统计（staffScope=true 时仅统计招领处通知） */
    NoticeStatsVO stats(boolean staffScope);

    /** 创建（staffScope=true 强制 type=staff；publish=true 保存后立即上线广播） */
    NoticeDetailVO create(NoticeSaveRequest request, Long publisherId, boolean staffScope);

    /** 更新（staffScope=true 仅可改 type=staff 的通知且类型不可变更） */
    NoticeDetailVO update(Long id, NoticeSaveRequest request, boolean staffScope);

    /** 置顶/取消置顶 */
    void setTop(Long id, Integer isTop, boolean staffScope);

    /** 上线：status→1、记录 publish_time，并对全站启用账号广播 NOTICE 通知 */
    void online(Long id, boolean staffScope);

    /** 下线：status→0，前台公告条/详情立即不可见（不撤回已发送的站内信） */
    void offline(Long id, boolean staffScope);

    /** 逻辑删除（下线状态下删除即彻底隐藏，上线状态先自动下线再删除） */
    void delete(Long id, boolean staffScope);

    /** 前台公告分页（仅上线公告，置顶优先） */
    Page<NoticeVO> publicPage(String type, Integer pageNum, Integer pageSize);

    /** 前台公告详情（仅上线公告可见，下线/删除返回 404 语义异常） */
    NoticeDetailVO publicDetail(Long id);
}
