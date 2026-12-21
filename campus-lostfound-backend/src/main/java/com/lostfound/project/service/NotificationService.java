package com.lostfound.project.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.lostfound.project.dto.NotificationVO;
import com.lostfound.project.dto.UnreadStats;
import com.lostfound.project.entity.Notification;

import java.util.List;

/**
 * 站内通知统一入口：所有业务通知（审核结果/匹配命中/认领动态/归还提醒/公告）
 * 一律经由 send 落库后再尝试 WebSocket 实时推送，在线即推、离线仅落库；
 * 推送失败不影响落库结果
 */
public interface NotificationService {

    /**
     * 落库一条通知并尝试实时推送
     *
     * @param userId  接收用户
     * @param type    NotifyType 常量
     * @param title   标题
     * @param content 内容
     * @param bizType 关联业务类型（found/lost/claim/match/notice）
     * @param bizId   关联业务ID
     */
    void send(Long userId, String type, String title, String content, String bizType, Long bizId);

    /** 对已落库的通知补发实时推送（如公告广播，TASK020 使用） */
    void push(Notification notification);

    /** 当前用户消息分页（type 可空=全部；onlyUnread 可空=全部状态） */
    Page<NotificationVO> page(Long userId, String type, Boolean onlyUnread, Integer pageNum, Integer pageSize);

    /** 未读统计（总数 + 按类型） */
    UnreadStats unreadStats(Long userId);

    /** 最近 limit 条（铃铛下拉） */
    List<NotificationVO> latest(Long userId, int limit);

    /** 标记单条已读（仅本人的消息） */
    void markRead(Long userId, Long id);

    /** 全部已读，返回本次标记条数 */
    int markAllRead(Long userId);
}
