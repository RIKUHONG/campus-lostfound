package com.lostfound.project.controller;

import com.lostfound.project.common.Result;
import com.lostfound.project.dto.VisionRecognizeRequest;
import com.lostfound.project.dto.VisionRecognizeResponse;
import com.lostfound.project.security.SecurityUtils;
import com.lostfound.project.service.VisionService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 多模态视觉识别（链路 A）：物品照片 -> 结构化特征 + 分类映射
 * 发布招领 / 发布寻物 / staff 台账入库三处复用同一识别链路
 */
@Slf4j
@Tag(name = "AI 视觉识别", description = "物品照片识别（真实调用视觉模型，全量落库）")
@RestController
@RequestMapping("/ai/vision")
@RequiredArgsConstructor
@Validated
public class VisionController {

    private final VisionService visionService;

    @Operation(summary = "识别物品照片", description = "fileUrl 支持 /uploads 本地路径与公网图片直链；单次耗时通常 5~20 秒")
    @PostMapping("/recognize")
    public Result<VisionRecognizeResponse> recognize(@Valid @RequestBody VisionRecognizeRequest request) {
        return Result.success("识别完成", visionService.recognize(request, SecurityUtils.getCurrentUserId()));
    }
}
