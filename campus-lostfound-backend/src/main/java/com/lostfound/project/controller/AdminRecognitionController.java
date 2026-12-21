package com.lostfound.project.controller;

import com.lostfound.project.common.Result;
import com.lostfound.project.dto.RecognitionPageVO;
import com.lostfound.project.dto.RecognitionQuery;
import com.lostfound.project.security.annotation.RequireRole;
import com.lostfound.project.service.RecognitionAdminService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 管理端 AI 识别统计（admin 专属）：识别记录列表 + 全量统计与近 7 日趋势
 */
@Tag(name = "管理端-AI识别统计", description = "识别记录（原图/模型/耗时/状态）+ 总次数/成功率/平均耗时/近7日趋势")
@RestController
@RequestMapping("/admin/recognition")
@RequiredArgsConstructor
@Validated
@RequireRole("admin")
public class AdminRecognitionController {

    private final RecognitionAdminService recognitionAdminService;

    @Operation(summary = "识别记录与统计", description = "状态/业务类型/模型筛选分页记录；"
            + "统计（总次数/成功率/平均耗时/今日调用/近 7 日趋势）口径恒为全量真实数据")
    @GetMapping("/page")
    public Result<RecognitionPageVO> page(RecognitionQuery query) {
        return Result.success(recognitionAdminService.page(query));
    }
}
