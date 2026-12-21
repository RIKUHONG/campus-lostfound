package com.lostfound.project.controller;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.lostfound.project.common.Result;
import com.lostfound.project.dto.NoticeDetailVO;
import com.lostfound.project.dto.NoticeQuery;
import com.lostfound.project.dto.NoticeSaveRequest;
import com.lostfound.project.dto.NoticeStatsVO;
import com.lostfound.project.dto.NoticeVO;
import com.lostfound.project.exception.CustomException;
import com.lostfound.project.security.SecurityUtils;
import com.lostfound.project.security.annotation.RequireRole;
import com.lostfound.project.service.NoticeService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 招领处通知接口：失物招领处工作台维护 type=staff 的通知
 * （共用 NoticeService 与前台 NoticeEditDialog；上线同样全站广播）
 */
@Tag(name = "招领处-通知发布", description = "招领处通知列表 / 发布 / 置顶 / 上下线（仅 type=staff）")
@RestController
@RequestMapping("/staff/notice")
@RequiredArgsConstructor
@Validated
@RequireRole("staff")
public class StaffNoticeController {

    private final NoticeService noticeService;

    @Operation(summary = "通知分页", description = "固定 type=staff，招领处共用工作台可见全部招领处通知")
    @GetMapping("/page")
    public Result<Page<NoticeVO>> page(NoticeQuery query) {
        return Result.success(noticeService.staffPage(query));
    }

    @Operation(summary = "通知统计", description = "招领处通知口径的上线/下线/置顶计数")
    @GetMapping("/stats")
    public Result<NoticeStatsVO> stats() {
        return Result.success(noticeService.stats(true));
    }

    @Operation(summary = "通知详情", description = "含完整富文本正文，编辑回显用")
    @GetMapping("/{id}")
    public Result<NoticeDetailVO> detail(@PathVariable Long id) {
        return Result.success(noticeService.detail(id));
    }

    @Operation(summary = "发布通知", description = "类型固定为招领处通知；publish=true 保存后立即上线广播，首页公告条与消息中心可见")
    @PostMapping
    public Result<NoticeDetailVO> create(@Valid @RequestBody NoticeSaveRequest request) {
        return Result.success("通知已保存", noticeService.create(request, currentUserId(), true));
    }

    @Operation(summary = "更新通知", description = "仅可更新招领处通知；publish=true 且当前下线时顺带上线并广播")
    @PutMapping("/{id}")
    public Result<NoticeDetailVO> update(@PathVariable Long id, @Valid @RequestBody NoticeSaveRequest request) {
        return Result.success("通知已更新", noticeService.update(id, request, true));
    }

    @Operation(summary = "置顶/取消置顶", description = "置顶通知在首页公告条优先展示")
    @PutMapping("/{id}/top")
    public Result<Void> setTop(@PathVariable Long id, @RequestParam Integer isTop) {
        noticeService.setTop(id, isTop, true);
        return Result.success(isTop != null && isTop == 1 ? "已置顶" : "已取消置顶", null);
    }

    @Operation(summary = "上线", description = "上线并全站广播 NOTICE 站内信（在线用户 WS 实时收到）")
    @PutMapping("/{id}/online")
    public Result<Void> online(@PathVariable Long id) {
        noticeService.online(id, true);
        return Result.success("通知已上线，全站通知已发送", null);
    }

    @Operation(summary = "下线", description = "首页公告条与详情页即刻不可见")
    @PutMapping("/{id}/offline")
    public Result<Void> offline(@PathVariable Long id) {
        noticeService.offline(id, true);
        return Result.success("通知已下线，前台不再展示", null);
    }

    @Operation(summary = "删除通知", description = "逻辑删除")
    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        noticeService.delete(id, true);
        return Result.success("通知已删除", null);
    }

    private Long currentUserId() {
        Long userId = SecurityUtils.getCurrentUserId();
        if (userId == null) {
            throw new CustomException("401", "请先登录");
        }
        return userId;
    }
}
