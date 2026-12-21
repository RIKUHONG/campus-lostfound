package com.lostfound.project.controller;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.lostfound.project.common.Result;
import com.lostfound.project.dto.ThanksCreateRequest;
import com.lostfound.project.dto.ThanksVO;
import com.lostfound.project.dto.ThanksWallVO;
import com.lostfound.project.exception.CustomException;
import com.lostfound.project.security.SecurityUtils;
import com.lostfound.project.service.ThanksService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 感谢互评接口（归还完成后双方向各一次；感谢墙公开浏览）
 */
@Tag(name = "感谢评价", description = "发表感谢 / 我的感谢（发出·收到）/ 感谢墙时间流")
@RestController
@RequestMapping("/thanks")
@RequiredArgsConstructor
@Validated
public class ThanksController {

    private final ThanksService thanksService;

    @Operation(summary = "发表感谢评价", description = "仅归还完成（双确认结束）后可发；每方向每单仅一次；"
            + "方向由后端按发起人身份推导（申请人→致拾获方，拾获者→致失主）；内容过敏感词")
    @PostMapping
    public Result<ThanksVO> create(@Valid @RequestBody ThanksCreateRequest request) {
        return Result.success("感谢已送出，优质感谢将有机会登上感谢墙",
                thanksService.create(request, currentUserId()));
    }

    @Operation(summary = "我的感谢", description = "direction=sent 我发出的 / received 我收到的")
    @GetMapping("/mine")
    public Result<Page<ThanksVO>> mine(@RequestParam(defaultValue = "sent") String direction,
                                       @RequestParam(required = false) Integer pageNum,
                                       @RequestParam(required = false) Integer pageSize) {
        return Result.success(thanksService.mine(currentUserId(), direction, pageNum, pageSize));
    }

    @Operation(summary = "感谢墙时间流", description = "hidden=0 最新在前；featuredOnly=true 仅精选；"
            + "返回累计条数/平均星级/精选数次级统计（统计口径恒为全部）")
    @GetMapping("/wall")
    public Result<ThanksWallVO> wall(@RequestParam(required = false) Integer pageNum,
                                     @RequestParam(required = false) Integer pageSize,
                                     @RequestParam(required = false) Boolean featuredOnly) {
        return Result.success(thanksService.wall(pageNum, pageSize, featuredOnly));
    }

    private Long currentUserId() {
        Long userId = SecurityUtils.getCurrentUserId();
        if (userId == null) {
            throw new CustomException("401", "请先登录");
        }
        return userId;
    }
}
