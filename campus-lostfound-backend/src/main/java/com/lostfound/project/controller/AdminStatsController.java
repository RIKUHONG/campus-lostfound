package com.lostfound.project.controller;

import com.lostfound.project.common.Result;
import com.lostfound.project.dto.AdminDashboardQuery;
import com.lostfound.project.dto.AdminDashboardVO;
import com.lostfound.project.security.annotation.RequireRole;
import com.lostfound.project.service.StatsService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;

/**
 * 管理端全局看板接口（admin 专属，全平台真实聚合，无任何写死数据）
 */
@Tag(name = "管理端-数据看板", description = "发布趋势 / 认领转化漏斗 / 分类分布 / 高发地点 TOP10 / 找回指标 / "
        + "在库与逾期预警 / 感谢墙热度 / AI 识别统计，筛选联动 + 月度报表导出")
@RestController
@RequestMapping("/admin/stats")
@RequiredArgsConstructor
@RequireRole("admin")
public class AdminStatsController {

    private static final String XLSX_MIME = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";

    private final StatsService statsService;

    @Operation(summary = "看板聚合数据", description = "时间范围 30d 近30天（按日）/ quarter 近3月（按7日）/ half 近半年（按月），"
            + "与分类（大类归并子类）/地点（校区归并子级）可组合，联动全部 8 类图表")
    @GetMapping("/dashboard")
    public Result<AdminDashboardVO> dashboard(AdminDashboardQuery query) {
        return Result.success(statsService.adminDashboard(query));
    }

    @Operation(summary = "月度报表 Excel 导出", description = "近 N 个月（1-12，缺省 6）逐月拾获/寻物发布量、认领申请量、"
            + "归还完成量与找回率汇总（含合计行），SXSSF 流式生成 xlsx，文件名带日期")
    @GetMapping("/report/export")
    public ResponseEntity<byte[]> exportReport(
            @Parameter(description = "统计月数（1-12），缺省 6") @RequestParam(defaultValue = "6") Integer months) {
        byte[] body = statsService.monthlyReport(months == null ? 6 : months);
        String fileName = "平台月度报表_" + LocalDate.now() + ".xlsx";
        String encoded = URLEncoder.encode(fileName, StandardCharsets.UTF_8).replace("+", "%20");
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=\"" + encoded + "\"; filename*=UTF-8''" + encoded)
                .contentType(MediaType.parseMediaType(XLSX_MIME))
                .contentLength(body.length)
                .body(body);
    }
}
