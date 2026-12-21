package com.lostfound.project.controller;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.lostfound.project.common.NotifyType;
import com.lostfound.project.common.Result;
import com.lostfound.project.dto.NotificationVO;
import com.lostfound.project.dto.UnreadStats;
import com.lostfound.project.exception.CustomException;
import com.lostfound.project.security.SecurityUtils;
import com.lostfound.project.service.NotificationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 站内消息中心接口（消息列表 / 未读统计 / 已读操作，接收人一律从登录态获取）
 */
@Tag(name = "站内消息", description = "消息分页 / 未读数 / 已读 / 全部已读")
@RestController
@RequestMapping("/notification")
@RequiredArgsConstructor
public class NotificationController {

    private final NotificationService notificationService;

    @Operation(summary = "我的消息分页", description = "type 可空=全部；onlyUnread=true 仅未读")
    @GetMapping("/page")
    public Result<Page<NotificationVO>> page(@RequestParam(required = false) String type,
                                             @RequestParam(required = false) Boolean onlyUnread,
                                             @RequestParam(required = false) Integer pageNum,
                                             @RequestParam(required = false) Integer pageSize) {
        return Result.success(notificationService.page(currentUserId(), type, onlyUnread, pageNum, pageSize));
    }

    @Operation(summary = "未读统计", description = "总数 + 按类型细分（MATCH/AUDIT/CLAIM/RETURN/NOTICE/SYSTEM）")
    @GetMapping("/unread-count")
    public Result<UnreadStats> unreadCount() {
        return Result.success(notificationService.unreadStats(currentUserId()));
    }

    @Operation(summary = "消息类型字典", description = "类型 tab 与图标渲染所需的类型-中文标签映射")
    @GetMapping("/types")
    public Result<Map<String, String>> types() {
        Map<String, String> types = new LinkedHashMap<>();
        for (String type : List.of(NotifyType.MATCH, NotifyType.AUDIT, NotifyType.CLAIM,
                NotifyType.RETURN, NotifyType.NOTICE, NotifyType.SYSTEM)) {
            types.put(type, NotifyType.label(type));
        }
        return Result.success(types);
    }

    @Operation(summary = "最近消息", description = "铃铛下拉最近几条，limit 默认 5（上限 20）")
    @GetMapping("/latest")
    public Result<List<NotificationVO>> latest(@RequestParam(defaultValue = "5") Integer limit) {
        return Result.success(notificationService.latest(currentUserId(), limit));
    }

    @Operation(summary = "标记已读", description = "仅能操作本人的消息，重复标记无副作用")
    @PutMapping("/{id}/read")
    public Result<Void> markRead(@PathVariable Long id) {
        notificationService.markRead(currentUserId(), id);
        return Result.success("已标记为已读", null);
    }

    @Operation(summary = "全部已读", description = "返回本次实际标记的条数")
    @PutMapping("/read-all")
    public Result<Integer> markAllRead() {
        int count = notificationService.markAllRead(currentUserId());
        return Result.success(count > 0 ? "已将 " + count + " 条消息标记为已读" : "没有未读消息", count);
    }

    private Long currentUserId() {
        Long userId = SecurityUtils.getCurrentUserId();
        if (userId == null) {
            throw new CustomException("401", "请先登录");
        }
        return userId;
    }
}
