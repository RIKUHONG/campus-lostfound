package com.lostfound.project.controller;

import com.lostfound.project.common.Result;
import com.lostfound.project.dto.AiDescribeRequest;
import com.lostfound.project.dto.AiDescribeResponse;
import com.lostfound.project.exception.CustomException;
import com.lostfound.project.security.SecurityUtils;
import com.lostfound.project.service.AiWritingService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * AI 帮写（发布中心描述扩写）：一句话要点 -> 规范描述，真实调用对话模型并计入 chat 限流
 */
@Tag(name = "AI 帮写", description = "发布描述扩写（真实调用对话模型，失败提示手动填写）")
@RestController
@RequestMapping("/ai/writing")
@RequiredArgsConstructor
@Validated
public class AiWritingController {

    private final AiWritingService aiWritingService;

    @Operation(summary = "要点扩写描述", description = "body: {type: found/lost, brief: 一句话要点}；单次耗时通常 3~10 秒")
    @PostMapping("/describe")
    public Result<AiDescribeResponse> describe(@Valid @RequestBody AiDescribeRequest request) {
        Long userId = SecurityUtils.getCurrentUserId();
        if (userId == null) {
            throw new CustomException("401", "请先登录");
        }
        return Result.success(aiWritingService.describe(request.getType(), request.getBrief(), userId));
    }
}
