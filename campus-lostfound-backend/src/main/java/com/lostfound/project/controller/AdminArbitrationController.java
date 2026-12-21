package com.lostfound.project.controller;

import com.lostfound.project.common.Result;
import com.lostfound.project.dto.ArbitrationActionRequest;
import com.lostfound.project.dto.ClaimArbitrationDTO;
import com.lostfound.project.dto.ClaimPageVO;
import com.lostfound.project.dto.ClaimQuery;
import com.lostfound.project.exception.CustomException;
import com.lostfound.project.security.SecurityUtils;
import com.lostfound.project.security.annotation.RequireRole;
import com.lostfound.project.service.ClaimService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 管理端认领仲裁（admin 专属）：争议列表 + 完整证据链 + 强制判定/关闭双方
 */
@Tag(name = "管理端-认领仲裁", description = "争议认领列表 / 证据链详情 / 强制判定归属 / 关闭双方（留痕 + 通知双方）")
@RestController
@RequestMapping("/admin/arbitration")
@RequiredArgsConstructor
@Validated
@RequireRole("admin")
public class AdminArbitrationController {

    private final ClaimService claimService;

    @Operation(summary = "仲裁认领列表", description = "状态筛选（null 全部）+ disputeOnly 含争议中与已仲裁；"
            + "返回分页数据、各状态计数与争议口径计数（open/resolved/total），争议中置顶")
    @GetMapping("/claims")
    public Result<ClaimPageVO> claims(ClaimQuery query) {
        return Result.success(claimService.arbitrationList(query));
    }

    @Operation(summary = "仲裁证据链详情", description = "双方描述 / 物品登记（图片+AI 特征）/ AI 比对建议 / "
            + "审核记录与证件核验留痕 / 双确认时间 / 历史仲裁留痕 / 同物品全部申请人（判定候选）+ 可执行动作上下文")
    @GetMapping("/claims/{id}")
    public Result<ClaimArbitrationDTO> detail(@PathVariable Long id) {
        return Result.success(claimService.arbitrationDetail(id));
    }

    @Operation(summary = "执行仲裁动作", description = "action=award 强制判定归属（targetClaimId 指定该物品任一申请人，"
            + "触发通过联动）/ close 关闭双方（说明必填）；说明写入 claim.arb_record 留痕，争议单置已仲裁并站内信通知双方")
    @PutMapping("/claims/{id}/action")
    public Result<Void> action(@PathVariable Long id, @Valid @RequestBody ArbitrationActionRequest request) {
        claimService.arbitrate(id, request, currentUserId());
        return Result.success("award".equals(request.getAction())
                ? "已判定归属，联动结果与仲裁说明已通知双方" : "已关闭双方申请，仲裁说明已通知双方", null);
    }

    private Long currentUserId() {
        Long userId = SecurityUtils.getCurrentUserId();
        if (userId == null) {
            throw new CustomException("401", "请先登录");
        }
        return userId;
    }
}
