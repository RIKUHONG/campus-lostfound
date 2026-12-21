package com.lostfound.project.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.lostfound.project.dto.ArbitrationActionRequest;
import com.lostfound.project.dto.ClaimAiAdvice;
import com.lostfound.project.dto.ClaimArbitrationDTO;
import com.lostfound.project.dto.ClaimAuditRequest;
import com.lostfound.project.dto.ClaimCreateRequest;
import com.lostfound.project.dto.ClaimPageVO;
import com.lostfound.project.dto.ClaimReviewDTO;
import com.lostfound.project.dto.ClaimSaveResult;
import com.lostfound.project.dto.ClaimQuery;
import com.lostfound.project.dto.ReturnConfirmResult;
import com.lostfound.project.entity.Claim;

/**
 * 认领申请与审核服务（防冒领核心）
 * 状态机：0 待验证 → 1 验证通过 / 2 已拒绝 → 3 已归还（TASK013 双确认）；被抢先 → 4 已关闭
 * 联动：验证通过 → found_item 置待认领 + 同物品其余待验证申请自动关闭并站内信通知
 */
public interface ClaimService extends IService<Claim> {

    /**
     * 提交认领申请：校验招领状态 ∈ {招领中, 待认领}、禁止自认领、同人同物无待验证申请、
     * 已存在通过申请拦截、敏感词过滤；可关联本人寻找中的寻物启事
     */
    ClaimSaveResult create(ClaimCreateRequest request, Long applicantId);

    /**
     * 我发起的认领申请（认领中心"我发起的"时间线数据源）
     */
    ClaimPageVO mine(ClaimQuery query, Long userId);

    /**
     * 我收到的认领审核队列（我发布的招领收到的申请；证件卡类仅可查看，审核权在招领处）
     */
    ClaimPageVO received(ClaimQuery query, Long userId);

    /**
     * staff 审核队列（招领处代管 + 证件卡类全部认领；sensitiveOnly 仅看证件类）
     */
    ClaimPageVO staffQueue(ClaimQuery query, Long staffId);

    /**
     * 认领审核三栏对照详情（申请人描述 / 物品登记描述+图片 / AI 识别特征 + 审核上下文），
     * 视角感知：证件卡类原文仅 staff 可见，AI 建议仅审核方可见
     */
    ClaimReviewDTO review(Long id, Long viewerId, boolean staffView, boolean adminView);

    /**
     * 审核认领申请：通过/拒绝均必填理由；乐观判断（status 仍为 0 才可审，否则返回"该申请已被处理"）；
     * 证件卡类仅 staff 可审且必须携带核验留痕；通过触发招领待认领 + 其余待验证自动关闭 + 站内信通知
     */
    void audit(Long id, ClaimAuditRequest request, Long auditorId, boolean staffView);

    /**
     * 生成/复用 AI 辅助比对建议（仅审核方：拾获者本人或 staff；计入 chat 限流，失败返回不可用不抛错）
     */
    ClaimAiAdvice requestAiAdvice(Long claimId, Long auditorId, boolean staffView);

    /**
     * 争议标记：被拒绝申请人将 dispute 置 1（TASK020 仲裁列表消费）
     */
    void markDispute(Long id, Long userId);

    /**
     * 双确认一：拾获方（found.user_id）或 staff 确认已交还，记 handover_time；
     * 认领方调用被拒（403 语义）；两时间均非空时触发归还联动
     */
    ReturnConfirmResult handover(Long id, Long operatorId, boolean staffView);

    /**
     * 双确认二：申请人确认已收到，记 receive_time；仅申请人本人可确认；
     * 两时间均非空时触发归还联动（同一事务）
     */
    ReturnConfirmResult receive(Long id, Long userId);

    /**
     * 证件核验留痕记录（staff 端核验记录页，credential_check 非空的认领）
     */
    ClaimPageVO credentialRecords(ClaimQuery query);

    /**
     * 管理端仲裁列表（全平台认领；disputeOnly 含争议中与已仲裁，争议中置顶，
     * 看板漏斗层带 status 直达本列表）
     */
    ClaimPageVO arbitrationList(ClaimQuery query);

    /**
     * 仲裁工作台详情：双方描述 / 物品登记 / AI 建议 / 审核记录 / 核验留痕 /
     * 历史仲裁留痕完整证据链 + 同物品全部申请人（判定归属候选），admin 视角返回原文
     */
    ClaimArbitrationDTO arbitrationDetail(Long id);

    /**
     * 执行仲裁动作（admin）：award 强制判定归属（指定某申请人，触发通过联动：
     * 物品转待认领、其余待验证自动关闭）/ close 关闭双方（说明必填，物品回招领中）；
     * 说明写入 arb_record 留痕（操作人/时间/结论），争议单置已仲裁并站内信通知双方
     */
    void arbitrate(Long id, ArbitrationActionRequest request, Long adminId);
}
