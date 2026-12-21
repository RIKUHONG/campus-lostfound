package com.lostfound.project.controller;

import com.lostfound.project.common.Result;
import com.lostfound.project.dto.StaffDashboardVO;
import com.lostfound.project.security.annotation.RequireRole;
import com.lostfound.project.service.StatsService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 招领处看板接口（staff 专属，数据范围：招领处代管实物台账）
 */
@Tag(name = "招领处-数据看板", description = "在库规模 / 出入库对比 / 类别分布 / 近6月趋势 / 逾期预警，真实聚合一次返回")
@RestController
@RequestMapping("/staff/stats")
@RequiredArgsConstructor
@RequireRole("staff")
public class StaffStatsController {

    private final StatsService statsService;

    @Operation(summary = "看板聚合数据", description = "时间范围 month 本月（按日）/ quarter 近3月（按7日）/ half 近半年（按月）联动全部图表")
    @GetMapping("/dashboard")
    public Result<StaffDashboardVO> dashboard(
            @Parameter(description = "时间范围：month / quarter / half，缺省 month")
            @RequestParam(defaultValue = "month") String range) {
        return Result.success(statsService.staffDashboard(range));
    }
}
