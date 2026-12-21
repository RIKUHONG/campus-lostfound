package com.lostfound.project.controller;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.lostfound.project.common.Result;
import com.lostfound.project.dto.NoticeDetailVO;
import com.lostfound.project.dto.NoticeVO;
import com.lostfound.project.service.NoticeService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 前台公告公开接口（未登录可浏览，仅返回上线公告）
 */
@Tag(name = "公告通知", description = "前台公告分页与详情（下线公告不可见，正文已 Jsoup 清洗）")
@RestController
@RequestMapping("/notice")
@RequiredArgsConstructor
public class NoticeController {

    private final NoticeService noticeService;

    @Operation(summary = "公告分页", description = "仅上线公告，置顶优先；type=platform/staff 可选过滤")
    @GetMapping("/public/page")
    public Result<Page<NoticeVO>> page(@RequestParam(required = false) String type,
                                       @RequestParam(required = false) Integer pageNum,
                                       @RequestParam(required = false) Integer pageSize) {
        return Result.success(noticeService.publicPage(type, pageNum, pageSize));
    }

    @Operation(summary = "公告详情", description = "富文本正文；下线/删除的公告返回 404 语义错误")
    @GetMapping("/public/{id}")
    public Result<NoticeDetailVO> detail(@PathVariable Long id) {
        return Result.success(noticeService.publicDetail(id));
    }
}
