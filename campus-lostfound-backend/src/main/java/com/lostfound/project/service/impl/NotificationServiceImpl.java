package com.lostfound.project.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.lostfound.project.common.NotifyType;
import com.lostfound.project.dto.NotificationVO;
import com.lostfound.project.dto.UnreadStats;
import com.lostfound.project.entity.Notification;
import com.lostfound.project.mapper.NotificationMapper;
import com.lostfound.project.service.NotificationService;
import com.lostfound.project.websocket.NotifyWebSocketHandler;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;

/**
 * 站内通知实现：先落库（唯一事实源），再尝试 WebSocket 推送；
 * 处于事务中时延迟到提交后推送，避免前端先收到角标、列表却读不到记录的竞态；
 * 推送端离线或失败仅记日志，任何情况下不回滚落库
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class NotificationServiceImpl implements NotificationService {

    private static final DateTimeFormatter TIME_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final NotificationMapper notificationMapper;
    private final NotifyWebSocketHandler webSocketHandler;

    // ==================== 发送 ====================

    @Override
    public void send(Long userId, String type, String title, String content, String bizType, Long bizId) {
        if (userId == null || !StringUtils.hasText(title)) {
            return;
        }
        Notification notification = new Notification();
        notification.setUserId(userId);
        notification.setType(type);
        notification.setTitle(title.length() > 100 ? title.substring(0, 100) : title);
        notification.setContent(content == null ? "" : (content.length() > 500 ? content.substring(0, 500) : content));
        notification.setBizType(bizType);
        notification.setBizId(bizId);
        notification.setIsRead(0);
        notification.setDeleted(0);
        notificationMapper.insert(notification);
        push(notification);
    }

    @Override
    public void push(Notification notification) {
        if (notification == null || notification.getUserId() == null) {
            return;
        }
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    doPush(notification);
                }
            });
        } else {
            doPush(notification);
        }
    }

    private void doPush(Notification notification) {
        try {
            if (!webSocketHandler.isOnline(notification.getUserId())) {
                return;
            }
            LocalDateTime time = notification.getCreateTime() == null ? LocalDateTime.now() : notification.getCreateTime();
            webSocketHandler.pushNotification(notification.getUserId(), notification.getId(),
                    notification.getType(), NotifyType.label(notification.getType()),
                    notification.getTitle(), notification.getContent(),
                    notification.getBizType(), notification.getBizId(), time);
        } catch (Exception e) {
            log.info("[Notify] WebSocket 推送失败（消息已落库，不影响站内可读）：notificationId={}，{}",
                    notification.getId(), e.getMessage());
        }
    }

    // ==================== 查询与已读 ====================

    @Override
    public Page<NotificationVO> page(Long userId, String type, Boolean onlyUnread, Integer pageNum, Integer pageSize) {
        int num = pageNum == null || pageNum < 1 ? 1 : pageNum;
        int size = pageSize == null || pageSize < 1 ? 10 : Math.min(pageSize, 50);
        Page<Notification> page = notificationMapper.selectPage(new Page<>(num, size),
                Wrappers.<Notification>lambdaQuery()
                        .eq(Notification::getUserId, userId)
                        .eq(StringUtils.hasText(type), Notification::getType, type)
                        .eq(Boolean.TRUE.equals(onlyUnread), Notification::getIsRead, 0)
                        .orderByDesc(Notification::getId));
        Page<NotificationVO> result = new Page<>(page.getCurrent(), page.getSize(), page.getTotal());
        result.setRecords(page.getRecords().stream().map(this::toVO).toList());
        return result;
    }

    @Override
    public UnreadStats unreadStats(Long userId) {
        UnreadStats stats = new UnreadStats();
        stats.setTotal(0L);
        for (String type : List.of(NotifyType.MATCH, NotifyType.AUDIT, NotifyType.CLAIM,
                NotifyType.RETURN, NotifyType.NOTICE, NotifyType.SYSTEM)) {
            stats.getByType().put(type, 0L);
        }
        notificationMapper.selectMaps(Wrappers.<Notification>query()
                        .select("type", "COUNT(*) AS cnt")
                        .eq("user_id", userId)
                        .eq("is_read", 0)
                        .groupBy("type"))
                .forEach(row -> {
                    String type = String.valueOf(row.get("type"));
                    long count = row.get("cnt") == null ? 0L : Long.parseLong(String.valueOf(row.get("cnt")));
                    stats.getByType().put(type, count);
                    stats.setTotal(stats.getTotal() + count);
                });
        return stats;
    }

    @Override
    public List<NotificationVO> latest(Long userId, int limit) {
        int safeLimit = Math.max(1, Math.min(limit, 20));
        return notificationMapper.selectList(Wrappers.<Notification>lambdaQuery()
                        .eq(Notification::getUserId, userId)
                        .orderByDesc(Notification::getId)
                        .last("LIMIT " + safeLimit))
                .stream().map(this::toVO).toList();
    }

    @Override
    public void markRead(Long userId, Long id) {
        Notification notification = notificationMapper.selectById(id);
        if (notification == null || !userId.equals(notification.getUserId())) {
            return;
        }
        if (notification.getIsRead() != null && notification.getIsRead() == 1) {
            return;
        }
        notification.setIsRead(1);
        notification.setReadTime(LocalDateTime.now());
        notificationMapper.updateById(notification);
    }

    @Override
    public int markAllRead(Long userId) {
        return notificationMapper.update(null, Wrappers.<Notification>lambdaUpdate()
                .eq(Notification::getUserId, userId)
                .eq(Notification::getIsRead, 0)
                .set(Notification::getIsRead, 1)
                .set(Notification::getReadTime, LocalDateTime.now()));
    }

    private NotificationVO toVO(Notification notification) {
        NotificationVO vo = new NotificationVO();
        vo.setId(notification.getId());
        vo.setType(notification.getType());
        vo.setTypeLabel(NotifyType.label(notification.getType()));
        vo.setTitle(notification.getTitle());
        vo.setContent(notification.getContent());
        vo.setBizType(notification.getBizType());
        vo.setBizId(notification.getBizId());
        vo.setIsRead(notification.getIsRead());
        vo.setCreateTime(notification.getCreateTime() == null ? null : TIME_FORMAT.format(notification.getCreateTime()));
        vo.setReadTime(notification.getReadTime() == null ? null : TIME_FORMAT.format(notification.getReadTime()));
        return vo;
    }
}
