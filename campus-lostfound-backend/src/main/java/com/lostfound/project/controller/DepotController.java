package com.lostfound.project.controller;

import com.lostfound.project.common.Result;
import com.lostfound.project.dto.DepotClaimQuery;
import com.lostfound.project.dto.DepotInboundRequest;
import com.lostfound.project.dto.DepotOutboundRequest;
import com.lostfound.project.dto.DepotOutboundResult;
import com.lostfound.project.dto.DepotPageVO;
import com.lostfound.project.dto.DepotQuery;
import com.lostfound.project.dto.DepotSaveResult;
import com.lostfound.project.exception.CustomException;
import com.lostfound.project.security.SecurityUtils;
import com.lostfound.project.security.annotation.RequireRole;
import com.lostfound.project.service.DepotService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;

/**
 * 实物台账管理接口（staff 专用：入库 / 三态台账 / 领出登记 / 逾期处理 / Excel 导出）
 */
@Tag(name = "实物台账管理", description = "staff 实物入库登记 / 在库·领出·逾期三态台账 / 领出登记 / 逾期扫描 / Excel 导出")
@RestController
@RequestMapping("/depot")
@RequiredArgsConstructor
@Validated
public class DepotController {

    private static final String XLSX_MIME = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";

    private final DepotService depotService;

    @Operation(summary = "实物入库登记", description = "生成台账编号（LF+日期+序号）并自动创建关联招领信息"
            + "（source=staff，状态待审核走内容审核）；台账在库；两表同一事务")
    @RequireRole("staff")
    @PostMapping("/inbound")
    public Result<DepotSaveResult> inbound(@Valid @RequestBody DepotInboundRequest request) {
        return Result.success("入库成功，招领信息已生成并进入审核", depotService.inbound(request, currentUserId()));
    }

    @Operation(summary = "台账分页", description = "在库（含逾期倒计时与可领出标记）/ 已领出 / 逾期上交三态，"
            + "支持类别（大类归并子类）/关键词/入库时间筛选；返回三态计数与逾期预警数")
    @RequireRole("staff")
    @GetMapping("/page")
    public Result<DepotPageVO> page(DepotQuery query) {
        return Result.success(depotService.page(query));
    }

    @Operation(summary = "领出登记", description = "仅在库且关联招领存在验证通过的认领申请时可办理；"
            + "claimId 可空（自动取验证通过申请）；记 outbound_time 并回写 claim_id")
    @RequireRole("staff")
    @PostMapping("/{id}/outbound")
    public Result<DepotOutboundResult> outbound(@PathVariable Long id,
                                                @RequestBody(required = false) DepotOutboundRequest request) {
        Long claimId = request == null ? null : request.getClaimId();
        return Result.success("领出登记完成，已记录领出时间", depotService.outbound(id, claimId, currentUserId()));
    }

    @Operation(summary = "逾期扫描（手动触发）", description = "与每日定时任务同逻辑：超期在库台账转逾期上交，"
            + "关联招领关闭（实物逾期上交，线下处理）并通知待验证申请人；返回本轮处理条数")
    @RequireRole("staff")
    @PostMapping("/overdue-scan")
    public Result<Integer> overdueScan() {
        int count = depotService.overdueScan();
        return Result.success(count > 0
                ? "扫描完成，本轮转逾期上交 " + count + " 条台账" : "扫描完成，暂无超期在库台账", count);
    }

    @Operation(summary = "台账 Excel 导出", description = "按当前筛选条件导出（编号/物品/类别/保管位置/入库/领出/状态/逾期剩余天数），"
            + "SXSSF 流式生成 xlsx，文件名带日期")
    @RequireRole("staff")
    @GetMapping("/export")
    public ResponseEntity<byte[]> export(DepotQuery query) {
        return xlsx("实物台账_" + LocalDate.now() + ".xlsx", depotService.exportLedger(query));
    }

    @Operation(summary = "认领记录 Excel 导出", description = "staff 数据范围（招领处代管 + 证件卡类）认领记录："
            + "认领单号/物品/申请人/描述摘要/状态/审核人/核验方式/时间")
    @RequireRole("staff")
    @GetMapping("/export/claims")
    public ResponseEntity<byte[]> exportClaims(DepotClaimQuery query) {
        return xlsx("认领记录_" + LocalDate.now() + ".xlsx", depotService.exportClaims(query));
    }

    private ResponseEntity<byte[]> xlsx(String fileName, byte[] body) {
        String encoded = URLEncoder.encode(fileName, StandardCharsets.UTF_8).replace("+", "%20");
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=\"" + encoded + "\"; filename*=UTF-8''" + encoded)
                .contentType(MediaType.parseMediaType(XLSX_MIME))
                .contentLength(body.length)
                .body(body);
    }

    private Long currentUserId() {
        Long userId = SecurityUtils.getCurrentUserId();
        if (userId == null) {
            throw new CustomException("401", "请先登录");
        }
        return userId;
    }
}
