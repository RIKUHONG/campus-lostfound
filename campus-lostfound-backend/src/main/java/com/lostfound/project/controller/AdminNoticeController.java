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
 * 管理端公告管理接口：全类型（platform/staff）全状态管理，
 * 上线即全站站内信 + WebSocket 广播；发布人从登录态获取
 */
@Tag(name = "管理端-公告管理", description = "公告 CRUD / 置顶 / 上线广播 / 下线隐藏")
@RestController
@RequestMapping("/admin/notice")
@RequiredArgsConstructor
@Validated
@RequireRole("admin")
public class AdminNoticeController {

    private final NoticeService noticeService;

    @Operation(summary = "公告分页", description = "关键词/类型/状态组合筛选，置顶优先、最近更新在前")
    @GetMapping("/page")
    public Result<Page<NoticeVO>> page(NoticeQuery query) {
        return Result.success(noticeService.adminPage(query));
    }

    @Operation(summary = "公告统计", description = "总数/上线/下线/置顶/两类型计数（列表分段与侧栏数据源）")
    @GetMapping("/stats")
    public Result<NoticeStatsVO> stats() {
        return Result.success(noticeService.stats(false));
    }

    @Operation(summary = "公告详情", description = "含完整富文本正文，编辑回显用")
    @GetMapping("/{id}")
    public Result<NoticeDetailVO> detail(@PathVariable Long id) {
        return Result.success(noticeService.detail(id));
    }

    @Operation(summary = "新建公告", description = "正文经 Jsoup 白名单清洗；publish=true 保存后立即上线并全站广播")
    @PostMapping
    public Result<NoticeDetailVO> create(@Valid @RequestBody NoticeSaveRequest request) {
        return Result.success("公告已保存", noticeService.create(request, currentUserId(), false));
    }

    @Operation(summary = "更新公告", description = "仅更新内容与置顶；类型可变更；publish=true 且当前下线时顺带上线并广播")
    @PutMapping("/{id}")
    public Result<NoticeDetailVO> update(@PathVariable Long id, @Valid @RequestBody NoticeSaveRequest request) {
        return Result.success("公告已更新", noticeService.update(id, request, false));
    }

    @Operation(summary = "置顶/取消置顶", description = "置顶公告在首页公告条与公告列表优先展示")
    @PutMapping("/{id}/top")
    public Result<Void> setTop(@PathVariable Long id, @RequestParam Integer isTop) {
        noticeService.setTop(id, isTop, false);
        return Result.success(isTop != null && isTop == 1 ? "已置顶" : "已取消置顶", null);
    }

    @Operation(summary = "上线", description = "status→1 并对全站启用账号广播 NOTICE 站内信（在线用户 WS 实时收到）")
    @PutMapping("/{id}/online")
    public Result<Void> online(@PathVariable Long id) {
        noticeService.online(id, false);
        return Result.success("公告已上线，全站通知已发送", null);
    }

    @Operation(summary = "下线", description = "前台公告条/详情即刻不可见；已发送的站内信不撤回")
    @PutMapping("/{id}/offline")
    public Result<Void> offline(@PathVariable Long id) {
        noticeService.offline(id, false);
        return Result.success("公告已下线，前台不再展示", null);
    }

    @Operation(summary = "删除公告", description = "逻辑删除，前后台列表即刻不可见")
    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        noticeService.delete(id, false);
        return Result.success("公告已删除", null);
    }

    private Long currentUserId() {
        Long userId = SecurityUtils.getCurrentUserId();
        if (userId == null) {
            throw new CustomException("401", "请先登录");
        }
        return userId;
    }
}
