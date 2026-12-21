package com.lostfound.project.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.lostfound.project.common.ClaimStatus;
import com.lostfound.project.common.DepotStatus;
import com.lostfound.project.common.ItemStatus;
import com.lostfound.project.common.NotifyType;
import com.lostfound.project.dto.ArbRecordEntry;
import com.lostfound.project.dto.ArbitrationActionRequest;
import com.lostfound.project.dto.ClaimAiAdvice;
import com.lostfound.project.dto.ClaimArbitrationDTO;
import com.lostfound.project.dto.ClaimAuditRequest;
import com.lostfound.project.dto.ClaimCreateRequest;
import com.lostfound.project.dto.ClaimDTO;
import com.lostfound.project.dto.ClaimPageVO;
import com.lostfound.project.dto.ClaimQuery;
import com.lostfound.project.dto.ClaimReviewDTO;
import com.lostfound.project.dto.ClaimSaveResult;
import com.lostfound.project.dto.CredentialCheck;
import com.lostfound.project.dto.ReturnConfirmResult;
import com.lostfound.project.dto.VisionResult;
import com.lostfound.project.entity.Category;
import com.lostfound.project.entity.Claim;
import com.lostfound.project.entity.DepotItem;
import com.lostfound.project.entity.FoundItem;
import com.lostfound.project.entity.Location;
import com.lostfound.project.entity.LostItem;
import com.lostfound.project.entity.Thanks;
import com.lostfound.project.entity.User;
import com.lostfound.project.entity.UserProfile;
import com.lostfound.project.exception.CustomException;
import com.lostfound.project.mapper.ClaimMapper;
import com.lostfound.project.mapper.DepotItemMapper;
import com.lostfound.project.mapper.FoundItemMapper;
import com.lostfound.project.mapper.LostItemMapper;
import com.lostfound.project.mapper.ThanksMapper;
import com.lostfound.project.mapper.UserMapper;
import com.lostfound.project.service.CategoryService;
import com.lostfound.project.service.ClaimAiService;
import com.lostfound.project.service.ClaimService;
import com.lostfound.project.service.LocationService;
import com.lostfound.project.service.NotificationService;
import com.lostfound.project.service.UserProfileService;
import com.lostfound.project.utils.JsonUtils;
import com.lostfound.project.utils.SensitiveUtils;
import com.lostfound.project.utils.SensitiveWords;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 认领申请与审核实现（防冒领核心）
 * 并发控制：审核通过以 found_item 行锁（FOR UPDATE）串行化同一物品上的并发审核，
 * 配合"已存在通过申请则拒绝新申请"的入口约束，保证同物品至多一条验证通过记录；
 * 通知走 NotificationService（先落库，提交后 WebSocket 推送）
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ClaimServiceImpl extends ServiceImpl<ClaimMapper, Claim> implements ClaimService {

    private static final String BIZ_TYPE_CLAIM = "claim";
    private static final String SOURCE_STAFF = "staff";
    private static final String ACTION_PASS = "pass";
    private static final String ACTION_REJECT = "reject";
    private static final String VERIFY_TYPE_FEATURE = "feature";
    private static final String VERIFY_TYPE_CREDENTIAL = "credential";
    private static final String VERIFY_TYPE_ARBITRATION = "arbitration";
    private static final String ACTION_AWARD = "award";
    private static final String ACTION_CLOSE_ARB = "close";
    private static final String CLOSE_REASON_ARB_AWARDED = "仲裁判定归属他人，申请自动关闭";
    private static final String CLOSE_REASON_ARB_REVOKE = "仲裁改判：原通过申请关闭";
    private static final String CLOSE_REASON_PREEMPTED = "已被他人认领，申请自动关闭";
    private static final String SENSITIVE_TIP = "证件卡类认领需由失物招领处核验，请携带本人有效证件到失物招领处办理";
    private static final String DENIED_SENSITIVE = "证件类需由失物招领处核验";
    private static final String DENIED_DEPOT = "该物品由失物招领处代管，认领由招领处统一审核";
    private static final String DENIED_NOT_OWNER = "仅拾获者本人可审核该认领申请";
    private static final DateTimeFormatter CLAIM_NO_DATE = DateTimeFormatter.ofPattern("yyyyMMdd");
    private static final DateTimeFormatter ARB_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final int DESCRIPTION_BRIEF_LIMIT = 200;

    private final ClaimMapper claimMapper;
    private final FoundItemMapper foundItemMapper;
    private final LostItemMapper lostItemMapper;
    private final DepotItemMapper depotItemMapper;
    private final ThanksMapper thanksMapper;
    private final UserMapper userMapper;
    private final UserProfileService userProfileService;
    private final CategoryService categoryService;
    private final LocationService locationService;
    private final NotificationService notificationService;
    private final ClaimAiService claimAiService;

    // ==================== 提交申请 ====================

    @Override
    public ClaimSaveResult create(ClaimCreateRequest request, Long applicantId) {
        requireLogin(applicantId);
        String featureDesc = request.getFeatureDesc().trim();
        String hitWord = SensitiveWords.findFirst(featureDesc);
        if (hitWord != null) {
            throw new CustomException("特征描述包含违禁词「" + hitWord + "」，请修改后重试");
        }

        FoundItem found = foundItemMapper.selectById(request.getFoundItemId());
        if (found == null) {
            throw new CustomException("404", "招领信息不存在或已删除");
        }
        Integer foundStatus = found.getStatus();
        if (foundStatus == null || (foundStatus != ItemStatus.FOUND_OPEN
                && foundStatus != ItemStatus.FOUND_CLAIMING)) {
            throw new CustomException("该招领信息当前为「" + ItemStatus.foundLabel(foundStatus)
                    + "」状态，不可申请认领");
        }
        if (applicantId.equals(found.getUserId())) {
            throw new CustomException("不能认领自己发布的招领物品");
        }
        if (claimMapper.selectCount(Wrappers.<Claim>lambdaQuery()
                .eq(Claim::getFoundItemId, found.getId())
                .eq(Claim::getApplicantUserId, applicantId)
                .eq(Claim::getStatus, ClaimStatus.PENDING)) > 0) {
            throw new CustomException("您对该物品已有一条待验证的认领申请，请等待审核结果");
        }
        if (claimMapper.selectCount(Wrappers.<Claim>lambdaQuery()
                .eq(Claim::getFoundItemId, found.getId())
                .eq(Claim::getStatus, ClaimStatus.VERIFIED)) > 0) {
            throw new CustomException("该物品已有通过的认领申请，正在等待归还确认");
        }
        LostItem lost = validateLost(request.getLostItemId(), applicantId);

        boolean sensitive = categoryService.isSensitive(found.getCategoryId());
        Claim claim = new Claim();
        claim.setFoundItemId(found.getId());
        claim.setLostItemId(lost == null ? null : lost.getId());
        claim.setApplicantUserId(applicantId);
        claim.setFeatureDesc(featureDesc);
        claim.setStatus(ClaimStatus.PENDING);
        claim.setDispute(0);
        claim.setDeleted(0);
        insertWithClaimNo(claim);

        notifyCreate(claim, found, sensitive);
        log.info("[Claim] 认领申请已提交：claimId={}，claimNo={}，foundId={}，applicant={}，敏感类={}",
                claim.getId(), claim.getClaimNo(), found.getId(), applicantId, sensitive);
        return ClaimSaveResult.builder()
                .id(claim.getId())
                .claimNo(claim.getClaimNo())
                .status(ClaimStatus.PENDING)
                .statusLabel(ClaimStatus.label(ClaimStatus.PENDING))
                .sensitive(sensitive)
                .sensitiveTip(sensitive ? SENSITIVE_TIP : null)
                .build();
    }

    /** 认领单号：CL + 日期 + 6 位当日序号；唯一键冲突时自增重试 */
    private void insertWithClaimNo(Claim claim) {
        String date = LocalDate.now().format(CLAIM_NO_DATE);
        for (int attempt = 1; attempt <= 5; attempt++) {
            long seq = claimMapper.selectCount(Wrappers.<Claim>lambdaQuery()
                    .likeRight(Claim::getClaimNo, "CL" + date)) + attempt;
            claim.setClaimNo("CL" + date + String.format("%06d", seq));
            try {
                claimMapper.insert(claim);
                return;
            } catch (DuplicateKeyException e) {
                log.warn("[Claim] 认领单号冲突，重新生成：{}", claim.getClaimNo());
            }
        }
        claim.setClaimNo("CL" + date + String.format("%06d", System.currentTimeMillis() % 1000000));
        claimMapper.insert(claim);
    }

    private LostItem validateLost(Long lostItemId, Long applicantId) {
        if (lostItemId == null) {
            return null;
        }
        LostItem lost = lostItemMapper.selectById(lostItemId);
        if (lost == null || !applicantId.equals(lost.getUserId())) {
            throw new CustomException("404", "关联的寻物启事不存在或不属于当前账号");
        }
        if (lost.getStatus() == null || lost.getStatus() != ItemStatus.LOST_SEARCHING) {
            throw new CustomException("仅寻找中的寻物启事可关联认领申请");
        }
        return lost;
    }

    private void notifyCreate(Claim claim, FoundItem found, boolean sensitive) {
        String title = displayTitle(found.getTitle(), sensitive, false);
        User applicant = userMapper.selectById(claim.getApplicantUserId());
        String applicantName = applicant == null ? "用户" : applicant.getNickname();
        notificationService.send(found.getUserId(), NotifyType.CLAIM, "收到新的认领申请",
                "您发布的招领信息「" + title + "」收到来自 " + applicantName
                        + " 的认领申请，独有特征描述待您核验。", BIZ_TYPE_CLAIM, claim.getId());
        notificationService.send(claim.getApplicantUserId(), NotifyType.CLAIM, "认领申请已提交",
                "认领申请已提交（单号 " + claim.getClaimNo() + "），请耐心等待核验。"
                        + (sensitive ? SENSITIVE_TIP : "审核通过后请在认领中心完成归还双确认。"),
                BIZ_TYPE_CLAIM, claim.getId());
    }

    // ==================== 列表（我发起的 / 我收到的 / staff 队列） ====================

    @Override
    public ClaimPageVO mine(ClaimQuery query, Long userId) {
        requireLogin(userId);
        Page<Claim> page = claimMapper.selectPage(pageOf(query), Wrappers.<Claim>lambdaQuery()
                .eq(Claim::getApplicantUserId, userId)
                .eq(query.getStatus() != null, Claim::getStatus, query.getStatus())
                .orderBy(pendingFirst(query), true, Claim::getCreateTime)
                .orderByDesc(Claim::getId));
        Map<Integer, Long> counts = new HashMap<>();
        claimMapper.selectMaps(Wrappers.<Claim>query().select("status", "COUNT(*) AS cnt")
                        .eq("applicant_user_id", userId).groupBy("status"))
                .forEach(row -> counts.put(intOf(row.get("status")), longOf(row.get("cnt"))));
        return pageVO(page, counts, assembleRows(page.getRecords(), false, false, userId));
    }

    @Override
    public ClaimPageVO received(ClaimQuery query, Long userId) {
        requireLogin(userId);
        Set<Long> foundIds = myFoundIds(userId);
        if (foundIds.isEmpty()) {
            return emptyVO();
        }
        Page<Claim> page = claimMapper.selectPage(pageOf(query), Wrappers.<Claim>lambdaQuery()
                .in(Claim::getFoundItemId, foundIds)
                .eq(query.getStatus() != null, Claim::getStatus, query.getStatus())
                .orderBy(pendingFirst(query), true, Claim::getCreateTime)
                .orderByDesc(Claim::getId));
        Map<Integer, Long> counts = new HashMap<>();
        claimMapper.selectMaps(Wrappers.<Claim>query().select("status", "COUNT(*) AS cnt")
                        .in("found_item_id", foundIds).groupBy("status"))
                .forEach(row -> counts.put(intOf(row.get("status")), longOf(row.get("cnt"))));
        return pageVO(page, counts, assembleRows(page.getRecords(), true, false, userId));
    }

    @Override
    public ClaimPageVO staffQueue(ClaimQuery query, Long staffId) {
        Set<Long> foundIds = staffScopeFoundIds(Boolean.TRUE.equals(query.getSensitiveOnly()));
        if (foundIds.isEmpty()) {
            return emptyVO();
        }
        Page<Claim> page = claimMapper.selectPage(pageOf(query), Wrappers.<Claim>lambdaQuery()
                .in(Claim::getFoundItemId, foundIds)
                .eq(query.getStatus() != null, Claim::getStatus, query.getStatus())
                .orderBy(pendingFirst(query), true, Claim::getCreateTime)
                .orderByDesc(Claim::getId));
        Map<Integer, Long> counts = new HashMap<>();
        claimMapper.selectMaps(Wrappers.<Claim>query().select("status", "COUNT(*) AS cnt")
                        .in("found_item_id", foundIds).groupBy("status"))
                .forEach(row -> counts.put(intOf(row.get("status")), longOf(row.get("cnt"))));
        return pageVO(page, counts, assembleRows(page.getRecords(), true, true, staffId));
    }

    @Override
    public ClaimPageVO credentialRecords(ClaimQuery query) {
        Page<Claim> page = claimMapper.selectPage(pageOf(query), Wrappers.<Claim>lambdaQuery()
                .eq(query.getStatus() != null, Claim::getStatus, query.getStatus())
                .isNotNull(Claim::getCredentialCheck)
                .orderByDesc(Claim::getVerifyTime)
                .orderByDesc(Claim::getId));
        Map<Integer, Long> counts = new HashMap<>();
        claimMapper.selectMaps(Wrappers.<Claim>query().select("status", "COUNT(*) AS cnt")
                        .isNotNull("credential_check").groupBy("status"))
                .forEach(row -> counts.put(intOf(row.get("status")), longOf(row.get("cnt"))));
        return pageVO(page, counts, assembleRows(page.getRecords(), false, true, null));
    }

    @Override
    public ClaimPageVO arbitrationList(ClaimQuery query) {
        boolean disputeExact = query.getDispute() != null;
        boolean disputeOnly = !disputeExact && Boolean.TRUE.equals(query.getDisputeOnly());
        Page<Claim> page = claimMapper.selectPage(pageOf(query), Wrappers.<Claim>query()
                .eq(query.getStatus() != null, "status", query.getStatus())
                .eq(disputeExact, "dispute", query.getDispute())
                .in(disputeOnly, "dispute", ClaimStatus.DISPUTE_OPEN, ClaimStatus.DISPUTE_RESOLVED)
                // 争议中置顶、已仲裁次之，其余认领按原口径排后
                .orderByAsc("CASE WHEN dispute = 1 THEN 0 WHEN dispute = 2 THEN 1 ELSE 2 END")
                .orderBy(true, pendingFirst(query), "create_time")
                .orderByDesc("id"));
        Map<Integer, Long> counts = new HashMap<>();
        claimMapper.selectMaps(Wrappers.<Claim>query().select("status", "COUNT(*) AS cnt")
                        .eq(disputeExact, "dispute", query.getDispute())
                        .in(disputeOnly, "dispute", ClaimStatus.DISPUTE_OPEN, ClaimStatus.DISPUTE_RESOLVED)
                        .groupBy("status"))
                .forEach(row -> counts.put(intOf(row.get("status")), longOf(row.get("cnt"))));
        ClaimPageVO vo = pageVO(page, counts, assembleRows(page.getRecords(), true, true, null));
        vo.setDisputeCounts(disputeCounts());
        return vo;
    }

    /** 争议口径全量计数（open 争议中 / resolved 已仲裁 / total 合计），不受列表筛选影响 */
    private Map<String, Long> disputeCounts() {
        long open = claimMapper.selectCount(Wrappers.<Claim>lambdaQuery()
                .eq(Claim::getDispute, ClaimStatus.DISPUTE_OPEN));
        long resolved = claimMapper.selectCount(Wrappers.<Claim>lambdaQuery()
                .eq(Claim::getDispute, ClaimStatus.DISPUTE_RESOLVED));
        Map<String, Long> counts = new HashMap<>();
        counts.put("open", open);
        counts.put("resolved", resolved);
        counts.put("total", open + resolved);
        return counts;
    }

    // ==================== 三栏对照详情 ====================

    @Override
    public ClaimReviewDTO review(Long id, Long viewerId, boolean staffView, boolean adminView) {
        requireLogin(viewerId);
        Claim claim = requireClaim(id);
        FoundItem found = foundItemMapper.selectById(claim.getFoundItemId());
        if (found == null) {
            throw new CustomException("404", "招领信息不存在或已删除");
        }
        boolean isApplicant = viewerId.equals(claim.getApplicantUserId());
        boolean isOwner = viewerId.equals(found.getUserId());
        if (!(isApplicant || isOwner || staffView || adminView)) {
            throw new CustomException("403", "无权查看该认领申请");
        }

        ClaimDict dict = loadDict();
        boolean sensitive = dict.sensitiveIds().contains(found.getCategoryId());
        boolean auditorView = isOwner || staffView || adminView;
        Map<Long, User> users = loadUsers(userIdsOf(List.of(claim)));

        ClaimReviewDTO dto = new ClaimReviewDTO();
        dto.setId(claim.getId());
        dto.setClaimNo(claim.getClaimNo());
        dto.setStatus(claim.getStatus());
        dto.setStatusLabel(ClaimStatus.label(claim.getStatus()));
        dto.setCreateTime(claim.getCreateTime());
        dto.setDispute(claim.getDispute());
        dto.setFeatureDesc(claim.getFeatureDesc());
        dto.setApplicant(applicantVO(claim.getApplicantUserId(), users, staffView
                ? userProfileService.mapByUserIds(List.of(claim.getApplicantUserId()))
                : Map.of(), staffView));
        dto.setLostItem(lostEvidence(claim.getLostItemId()));
        dto.setFoundItem(foundEvidence(found, dict, sensitive, staffView, auditorView));
        dto.setAiAdvice(auditorView ? ClaimAiAdvice.of(JsonUtils.parseTree(claim.getAiAdvice())) : null);
        dto.setAudit(auditContext(claim, found, sensitive, viewerId, staffView, users));
        // 验证通过进入约定归还阶段：向拾获方（owner/staff/admin）提供申请人档案中的领取地址与脱敏电话
        if (auditorView && claim.getStatus() != null && claim.getStatus() == ClaimStatus.VERIFIED) {
            dto.setHandoverContact(handoverContact(claim.getApplicantUserId()));
        }
        return dto;
    }

    private ClaimReviewDTO.HandoverContactVO handoverContact(Long applicantUserId) {
        UserProfile profile = userProfileService.mapByUserIds(List.of(applicantUserId)).get(applicantUserId);
        if (profile == null) {
            return null;
        }
        ClaimReviewDTO.HandoverContactVO vo = new ClaimReviewDTO.HandoverContactVO();
        vo.setAddress(StringUtils.hasText(profile.getAddress()) ? profile.getAddress().trim() : null);
        vo.setContactPhone(StringUtils.hasText(profile.getContactPhone())
                ? SensitiveUtils.maskCard(profile.getContactPhone().trim()) : null);
        vo.setDepartment(profile.getDepartment());
        return vo;
    }

    private ClaimReviewDTO.LostEvidenceVO lostEvidence(Long lostItemId) {
        if (lostItemId == null) {
            return null;
        }
        LostItem lost = lostItemMapper.selectById(lostItemId);
        if (lost == null) {
            return null;
        }
        ClaimReviewDTO.LostEvidenceVO vo = new ClaimReviewDTO.LostEvidenceVO();
        vo.setId(lost.getId());
        vo.setTitle(lost.getTitle());
        vo.setLostTime(lost.getLostTime());
        vo.setLocationName(lost.getLocationId() == null ? null
                : locationService.buildFullPath(lost.getLocationId()));
        vo.setDescription(brief(lost.getDescription()));
        return vo;
    }

    private ClaimReviewDTO.FoundEvidenceVO foundEvidence(FoundItem found, ClaimDict dict,
                                                         boolean sensitive, boolean staffView,
                                                         boolean originalImagesAllowed) {
        ClaimReviewDTO.FoundEvidenceVO vo = new ClaimReviewDTO.FoundEvidenceVO();
        boolean protectSensitive = sensitive && !originalImagesAllowed;
        vo.setId(found.getId());
        vo.setTitle(protectSensitive
                ? SensitiveUtils.publicCredentialTitle(dict.categoryPaths().get(found.getCategoryId()), false)
                : displayTitle(found.getTitle(), sensitive, staffView));
        vo.setDescription(protectSensitive ? SensitiveUtils.CREDENTIAL_PUBLIC_DESCRIPTION
                : displayTitle(found.getDescription(), sensitive, staffView));
        vo.setImages(SensitiveUtils.imagesForDisplay(JsonUtils.parseStringList(found.getImages()),
                sensitive, originalImagesAllowed));
        vo.setCategoryName(dict.categoryPaths().get(found.getCategoryId()));
        vo.setSensitive(sensitive);
        vo.setStatus(found.getStatus());
        vo.setStatusLabel(ItemStatus.foundLabel(found.getStatus()));
        vo.setSource(found.getSource());
        vo.setPickupTime(found.getPickupTime());
        vo.setLocationName(found.getLocationId() == null ? null
                : dict.locationPaths().get(found.getLocationId()));
        vo.setLocationDetail(displayTitle(found.getLocationDetail(), sensitive, staffView));
        vo.setAiFeatures(protectSensitive ? null : JsonUtils.parse(found.getAiFeatures(), VisionResult.class));
        if (SOURCE_STAFF.equals(found.getSource())) {
            vo.setKeeperHint("已交至失物招领处，请到招领处柜台核验并办理认领");
        }
        return vo;
    }

    private ClaimReviewDTO.AuditContextVO auditContext(Claim claim, FoundItem found, boolean sensitive,
                                                       Long viewerId, boolean staffView, Map<Long, User> users) {
        AuditRole role = resolveAuditRole(found, sensitive, staffView, viewerId);
        boolean pending = claim.getStatus() != null && claim.getStatus() == ClaimStatus.PENDING;
        boolean canAudit = !role.isNone() && pending;

        ClaimReviewDTO.AuditContextVO ctx = new ClaimReviewDTO.AuditContextVO();
        ctx.setCanAudit(canAudit);
        ctx.setAuditRole(role.role());
        ctx.setCredentialRequired(sensitive);
        if (!canAudit) {
            ctx.setDeniedReason(role.isNone() ? role.deniedReason()
                    : "该申请已完成审核（" + ClaimStatus.label(claim.getStatus()) + "）");
        }
        ctx.setVerifyTime(claim.getVerifyTime());
        ctx.setVerifierName(verifierName(claim.getVerifierUserId(), users));
        ctx.setVerifyType(claim.getVerifyType());
        ctx.setVerifyTypeLabel(verifyTypeLabel(claim.getVerifyType()));
        ctx.setAuditReason(unifiedAuditReason(claim));
        if (staffView && StringUtils.hasText(claim.getCredentialCheck())) {
            ctx.setCredentialCheck(CredentialCheck.of(JsonUtils.parseTree(claim.getCredentialCheck())));
        }
        ctx.setHandoverTime(claim.getHandoverTime());
        ctx.setReceiveTime(claim.getReceiveTime());
        boolean verifying = claim.getStatus() != null && claim.getStatus() == ClaimStatus.VERIFIED;
        boolean finderSide = staffView || viewerId.equals(found.getUserId());
        boolean applicantSide = viewerId.equals(claim.getApplicantUserId());
        ctx.setCanHandover(verifying && claim.getHandoverTime() == null && finderSide);
        ctx.setCanReceive(verifying && claim.getReceiveTime() == null && applicantSide);
        ctx.setThankedByMe(thankedByMe(claim.getId(), viewerId));
        ctx.setPendingCount(pendingCountOf(claim.getFoundItemId()));
        return ctx;
    }

    // ==================== 审核 ====================

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void audit(Long id, ClaimAuditRequest request, Long auditorId, boolean staffView) {
        requireLogin(auditorId);
        String action = request.getAction() == null ? "" : request.getAction().trim();
        boolean pass = ACTION_PASS.equals(action);
        boolean reject = ACTION_REJECT.equals(action);
        if (!pass && !reject) {
            throw new CustomException("非法的审核动作：" + action);
        }
        String reason = request.getReason() == null ? "" : request.getReason().trim();
        if (reason.length() < 2 || reason.length() > 200) {
            throw new CustomException("审核理由必填（2-200 字）");
        }

        Claim claim = requireClaim(id);
        if (claim.getStatus() == null || claim.getStatus() != ClaimStatus.PENDING) {
            throw new CustomException("该申请已被处理（" + ClaimStatus.label(claim.getStatus()) + "）");
        }
        // 行锁串行化同一招领上的并发审核（双审/抢先关闭竞争）
        FoundItem found = lockFound(claim.getFoundItemId());
        ClaimDict dict = loadDict();
        boolean sensitive = dict.sensitiveIds().contains(found.getCategoryId());

        AuditRole role = resolveAuditRole(found, sensitive, staffView, auditorId);
        if (role.isNone()) {
            throw new CustomException("403", role.deniedReason());
        }

        String credentialJson = null;
        if (sensitive) {
            ClaimAuditRequest.CredentialMark mark = request.getCredential();
            if (mark == null || !StringUtils.hasText(mark.getStudentNo())
                    || !StringUtils.hasText(mark.getName()) || mark.getConsistent() == null) {
                throw new CustomException("证件类核验必须填写学号/工号、姓名与卡面一致性结论");
            }
            if (pass && !Boolean.TRUE.equals(mark.getConsistent())) {
                throw new CustomException("报称信息与卡面不一致，不能通过核验，请改为拒绝并说明理由");
            }
            User verifier = userMapper.selectById(auditorId);
            credentialJson = JsonUtils.toJson(CredentialCheck.build(auditorId,
                    verifier == null ? null : verifier.getNickname(), mark));
        }
        String verifyType = sensitive ? VERIFY_TYPE_CREDENTIAL : VERIFY_TYPE_FEATURE;

        if (pass) {
            auditPass(claim, found, sensitive, reason, auditorId, verifyType, credentialJson);
        } else {
            auditReject(claim, found, sensitive, reason, auditorId, verifyType, credentialJson);
        }
    }

    private void auditPass(Claim claim, FoundItem found, boolean sensitive, String reason, Long auditorId,
                           String verifyType, String credentialJson) {
        // 抢先防护：入口已拦截"存在通过申请后新增申请"，此处行锁下二次确认，双保险
        if (claimMapper.selectCount(Wrappers.<Claim>lambdaQuery()
                .eq(Claim::getFoundItemId, found.getId())
                .eq(Claim::getStatus, ClaimStatus.VERIFIED)
                .ne(Claim::getId, claim.getId())) > 0) {
            throw new CustomException("该物品已有其他申请通过验证，请拒绝本申请或等待其归还流程结束");
        }
        // 乐观判断：status 仍为 0 才可审
        if (claimMapper.update(null, Wrappers.<Claim>lambdaUpdate()
                .eq(Claim::getId, claim.getId())
                .eq(Claim::getStatus, ClaimStatus.PENDING)
                .set(Claim::getStatus, ClaimStatus.VERIFIED)
                .set(Claim::getVerifierUserId, auditorId)
                .set(Claim::getVerifyTime, LocalDateTime.now())
                .set(Claim::getVerifyType, verifyType)
                .set(Claim::getAuditReason, reason)
                .set(Claim::getRejectReason, null)
                .set(Claim::getCredentialCheck, credentialJson)
                .set(Claim::getUpdateTime, LocalDateTime.now())) == 0) {
            throw new CustomException("该申请已被处理，请刷新列表");
        }
        // 招领 → 待认领（存在验证通过申请，等待双确认归还）
        if (found.getStatus() != null && found.getStatus() == ItemStatus.FOUND_OPEN) {
            foundItemMapper.update(null, Wrappers.<FoundItem>lambdaUpdate()
                    .eq(FoundItem::getId, found.getId())
                    .eq(FoundItem::getStatus, ItemStatus.FOUND_OPEN)
                    .set(FoundItem::getStatus, ItemStatus.FOUND_CLAIMING)
                    .set(FoundItem::getUpdateTime, LocalDateTime.now()));
        }
        // 同招领其余待验证申请自动关闭（原因"已被他人认领"）
        List<Claim> others = claimMapper.selectList(Wrappers.<Claim>lambdaQuery()
                .eq(Claim::getFoundItemId, found.getId())
                .eq(Claim::getStatus, ClaimStatus.PENDING)
                .ne(Claim::getId, claim.getId()));
        if (!others.isEmpty()) {
            claimMapper.update(null, Wrappers.<Claim>lambdaUpdate()
                    .eq(Claim::getFoundItemId, found.getId())
                    .eq(Claim::getStatus, ClaimStatus.PENDING)
                    .ne(Claim::getId, claim.getId())
                    .set(Claim::getStatus, ClaimStatus.CLOSED)
                    .set(Claim::getRejectReason, CLOSE_REASON_PREEMPTED)
                    .set(Claim::getUpdateTime, LocalDateTime.now()));
        }

        String title = displayTitle(found.getTitle(), sensitive, false);
        notificationService.send(claim.getApplicantUserId(), NotifyType.CLAIM, "认领验证已通过",
                "您对「" + title + "」的认领申请已通过验证。核验意见：" + reason
                        + "。请与对方约定归还，并在认领中心完成交还双确认。", BIZ_TYPE_CLAIM, claim.getId());
        for (Claim other : others) {
            notificationService.send(other.getApplicantUserId(), NotifyType.CLAIM, "认领申请已关闭",
                    "您申请认领的「" + title + "」已有其他申请人先行通过验证，您的申请已自动关闭（"
                            + CLOSE_REASON_PREEMPTED + "）。", BIZ_TYPE_CLAIM, other.getId());
        }
        // staff 核验通过时同步告知拾获者（证件类代管/拾获人不掌握审核进展）
        if (!auditorId.equals(found.getUserId())) {
            notificationService.send(found.getUserId(), NotifyType.CLAIM, "拾获物品认领已核验通过",
                    "您拾获的「" + title + "」认领申请已由失物招领处核验通过，请配合申请人完成归还。",
                    BIZ_TYPE_CLAIM, claim.getId());
        }
        log.info("[Claim] 认领审核通过：claimId={}，foundId={}→待认领，auditor={}，自动关闭其余待验证 {} 条",
                claim.getId(), found.getId(), auditorId, others.size());
    }

    private void auditReject(Claim claim, FoundItem found, boolean sensitive, String reason, Long auditorId,
                             String verifyType, String credentialJson) {
        if (claimMapper.update(null, Wrappers.<Claim>lambdaUpdate()
                .eq(Claim::getId, claim.getId())
                .eq(Claim::getStatus, ClaimStatus.PENDING)
                .set(Claim::getStatus, ClaimStatus.REJECTED)
                .set(Claim::getRejectReason, reason)
                .set(Claim::getVerifierUserId, auditorId)
                .set(Claim::getVerifyTime, LocalDateTime.now())
                .set(Claim::getVerifyType, verifyType)
                .set(Claim::getCredentialCheck, credentialJson)
                .set(Claim::getUpdateTime, LocalDateTime.now())) == 0) {
            throw new CustomException("该申请已被处理，请刷新列表");
        }
        String title = displayTitle(found.getTitle(), sensitive, false);
        notificationService.send(claim.getApplicantUserId(), NotifyType.CLAIM, "认领验证未通过",
                "您对「" + title + "」的认领申请未通过验证。理由：" + reason
                        + "。可补充独有特征描述后重新申请，对结果有异议可在认领中心发起争议。",
                BIZ_TYPE_CLAIM, claim.getId());
        log.info("[Claim] 认领审核拒绝：claimId={}，foundId={}，auditor={}，理由：{}",
                claim.getId(), found.getId(), auditorId, reason);
    }

    // ==================== AI 建议 / 争议 / 辅助 ====================

    @Override
    public ClaimAiAdvice requestAiAdvice(Long claimId, Long auditorId, boolean staffView) {
        requireLogin(auditorId);
        Claim claim = requireClaim(claimId);
        FoundItem found = foundItemMapper.selectById(claim.getFoundItemId());
        if (found == null) {
            throw new CustomException("404", "招领信息不存在或已删除");
        }
        boolean sensitive = categoryService.isSensitive(found.getCategoryId());
        AuditRole role = resolveAuditRole(found, sensitive, staffView, auditorId);
        if (role.isNone()) {
            throw new CustomException("403", role.deniedReason());
        }
        LostItem lost = claim.getLostItemId() == null ? null : lostItemMapper.selectById(claim.getLostItemId());
        return claimAiService.advise(claim, found, lost, auditorId);
    }

    @Override
    public void markDispute(Long id, Long userId) {
        requireLogin(userId);
        Claim claim = requireClaim(id);
        if (!userId.equals(claim.getApplicantUserId())) {
            throw new CustomException("403", "仅申请人本人可发起争议");
        }
        if (claim.getStatus() == null || claim.getStatus() != ClaimStatus.REJECTED) {
            throw new CustomException("仅被拒绝的认领申请可发起争议");
        }
        if (claim.getDispute() != null && claim.getDispute() == 1) {
            throw new CustomException("该申请已处于争议处理中，请等待平台仲裁");
        }
        if (claimMapper.update(null, Wrappers.<Claim>lambdaUpdate()
                .eq(Claim::getId, claim.getId())
                .eq(Claim::getStatus, ClaimStatus.REJECTED)
                .eq(Claim::getDispute, 0)
                .set(Claim::getDispute, 1)
                .set(Claim::getUpdateTime, LocalDateTime.now())) == 0) {
            throw new CustomException("该申请已被处理，请刷新后重试");
        }
        FoundItem found = foundItemMapper.selectById(claim.getFoundItemId());
        if (found != null) {
            notificationService.send(found.getUserId(), NotifyType.CLAIM, "认领审核争议提醒",
                    "申请人对「" + displayTitle(found.getTitle(),
                            categoryService.isSensitive(found.getCategoryId()), false)
                            + "」的认领审核结果发起争议，平台仲裁流程将介入，请留意站内通知。",
                    BIZ_TYPE_CLAIM, claim.getId());
        }
        log.info("[Claim] 争议标记：claimId={}，applicant={}，TASK020 仲裁列表消费", claim.getId(), userId);
    }

    // ==================== 管理端仲裁 ====================

    @Override
    public ClaimArbitrationDTO arbitrationDetail(Long id) {
        Claim claim = requireClaim(id);
        FoundItem found = foundItemMapper.selectById(claim.getFoundItemId());
        if (found == null) {
            throw new CustomException("404", "招领信息不存在或已删除");
        }
        ClaimDict dict = loadDict();
        boolean sensitive = dict.sensitiveIds().contains(found.getCategoryId());

        // 同物品全部认领申请（判定归属候选对象），按提交时间正序还原竞争现场
        List<Claim> peerClaims = claimMapper.selectList(Wrappers.<Claim>lambdaQuery()
                .eq(Claim::getFoundItemId, found.getId())
                .orderByAsc(Claim::getCreateTime)
                .orderByAsc(Claim::getId));

        Set<Long> userIds = new LinkedHashSet<>();
        peerClaims.forEach(peer -> userIds.add(peer.getApplicantUserId()));
        userIds.add(found.getUserId());
        userIds.add(claim.getVerifierUserId());
        Map<Long, User> users = loadUsers(new ArrayList<>(userIds));
        Map<Long, UserProfile> profiles = userProfileService.mapByUserIds(
                peerClaims.stream().map(Claim::getApplicantUserId).toList());

        ClaimArbitrationDTO dto = new ClaimArbitrationDTO();
        dto.setId(claim.getId());
        dto.setClaimNo(claim.getClaimNo());
        dto.setStatus(claim.getStatus());
        dto.setStatusLabel(ClaimStatus.label(firstNonNull(claim.getStatus(), 0)));
        dto.setDispute(claim.getDispute());
        dto.setDisputeLabel(claim.getDispute() == null
                ? ClaimStatus.disputeLabel(ClaimStatus.DISPUTE_NONE)
                : ClaimStatus.disputeLabel(claim.getDispute()));
        dto.setCreateTime(claim.getCreateTime());
        dto.setApplicant(applicantVO(claim.getApplicantUserId(), users, profiles, true));
        dto.setOwner(applicantVO(found.getUserId(), users,
                userProfileService.mapByUserIds(List.of(found.getUserId())), true));
        dto.setFeatureDesc(claim.getFeatureDesc());
        dto.setLostItem(lostEvidence(claim.getLostItemId()));
        dto.setFoundItem(foundEvidence(found, dict, sensitive, true, true));
        dto.setAiAdvice(ClaimAiAdvice.of(JsonUtils.parseTree(claim.getAiAdvice())));

        ClaimArbitrationDTO.AuditTrailVO trail = new ClaimArbitrationDTO.AuditTrailVO();
        trail.setVerifyTime(claim.getVerifyTime());
        trail.setVerifierName(verifierName(claim.getVerifierUserId(), users));
        trail.setVerifyType(claim.getVerifyType());
        trail.setVerifyTypeLabel(verifyTypeLabel(claim.getVerifyType()));
        trail.setAuditReason(unifiedAuditReason(claim));
        if (StringUtils.hasText(claim.getCredentialCheck())) {
            trail.setCredentialCheck(CredentialCheck.of(JsonUtils.parseTree(claim.getCredentialCheck())));
        }
        trail.setHandoverTime(claim.getHandoverTime());
        trail.setReceiveTime(claim.getReceiveTime());
        dto.setAudit(trail);

        dto.setArbRecords(JsonUtils.parseList(claim.getArbRecord(), ArbRecordEntry.class));
        dto.setPeers(peerClaims.stream().map(peer -> {
            ClaimArbitrationDTO.PeerClaimVO vo = new ClaimArbitrationDTO.PeerClaimVO();
            vo.setId(peer.getId());
            vo.setClaimNo(peer.getClaimNo());
            vo.setStatus(peer.getStatus());
            vo.setStatusLabel(ClaimStatus.label(firstNonNull(peer.getStatus(), 0)));
            vo.setDispute(peer.getDispute());
            vo.setDisputeLabel(peer.getDispute() == null
                    ? ClaimStatus.disputeLabel(ClaimStatus.DISPUTE_NONE)
                    : ClaimStatus.disputeLabel(peer.getDispute()));
            vo.setCreateTime(peer.getCreateTime());
            vo.setVerifyTime(peer.getVerifyTime());
            vo.setFeatureDesc(peer.getFeatureDesc());
            vo.setApplicant(applicantVO(peer.getApplicantUserId(), users, profiles, true));
            vo.setCurrent(peer.getId().equals(claim.getId()));
            vo.setAwardable(peer.getStatus() != null && (peer.getStatus() == ClaimStatus.PENDING
                    || peer.getStatus() == ClaimStatus.REJECTED || peer.getStatus() == ClaimStatus.CLOSED));
            return vo;
        }).toList());

        boolean foundOpen = found.getStatus() != null && (found.getStatus() == ItemStatus.FOUND_OPEN
                || found.getStatus() == ItemStatus.FOUND_CLAIMING);
        boolean disputeOpen = Objects.equals(claim.getDispute(), ClaimStatus.DISPUTE_OPEN);
        dto.setCanAward(foundOpen && disputeOpen);
        dto.setCanClose(foundOpen && disputeOpen);
        if (!disputeOpen) {
            dto.setDeniedReason(Objects.equals(claim.getDispute(), ClaimStatus.DISPUTE_RESOLVED)
                    ? "该争议已仲裁，仅可查看证据链与留痕" : "该申请未发起争议，不能执行仲裁");
        } else if (!foundOpen) {
            dto.setDeniedReason("招领信息已" + ItemStatus.foundLabel(found.getStatus())
                    + "，该争议仅可查看证据链与留痕");
        }
        return dto;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void arbitrate(Long id, ArbitrationActionRequest request, Long adminId) {
        requireLogin(adminId);
        String action = request.getAction() == null ? "" : request.getAction().trim();
        boolean award = ACTION_AWARD.equals(action);
        boolean close = ACTION_CLOSE_ARB.equals(action);
        if (!award && !close) {
            throw new CustomException("非法的仲裁动作：" + action);
        }
        String reason = request.getReason() == null ? "" : request.getReason().trim();
        if (reason.length() < 2 || reason.length() > 200) {
            throw new CustomException("仲裁说明必填（2-200 字）");
        }

        Claim claim = requireClaim(id);
        // 行锁串行化同一物品上的并发仲裁/审核，防双仲裁与审核竞争
        FoundItem found = lockFound(claim.getFoundItemId());
        // 等待物品锁期间另一仲裁可能已完成；FOR UPDATE 使用当前读，不能复用事务快照中的旧争议标记。
        claim = lockClaim(id);
        if (!Objects.equals(claim.getDispute(), ClaimStatus.DISPUTE_OPEN)) {
            throw new CustomException("409", Objects.equals(claim.getDispute(), ClaimStatus.DISPUTE_RESOLVED)
                    ? "该争议已仲裁，请刷新后查看处理结果" : "该申请未发起争议，不能执行仲裁");
        }
        if (!Objects.equals(found.getStatus(), ItemStatus.FOUND_OPEN)
                && !Objects.equals(found.getStatus(), ItemStatus.FOUND_CLAIMING)) {
            throw new CustomException("409", "该招领信息当前不可仲裁，请刷新后重试");
        }
        boolean sensitive = categoryService.isSensitive(found.getCategoryId());
        String title = displayTitle(found.getTitle(), sensitive, false);

        if (award) {
            arbitrateAward(claim, found, request.getTargetClaimId(), title, reason, adminId);
        } else {
            arbitrateClose(claim, found, title, reason, adminId);
        }
        // 该物品全部争议单置已仲裁（留痕已随动作写入）
        resolveDisputes(found.getId());
    }

    /**
     * 强制判定归属：目标单（待验证/已拒绝/已关闭）置验证通过并走通过联动——
     * 物品转待认领、原通过申请（改判场景）与其余待验证申请关闭并通知
     */
    private void arbitrateAward(Claim claim, FoundItem found, Long targetClaimId,
                                String title, String reason, Long adminId) {
        if (targetClaimId == null) {
            throw new CustomException("判定归属必须指定认领申请人");
        }
        Claim target = requireClaim(targetClaimId);
        validateTarget(target, found);

        String targetName = displayName(target.getApplicantUserId());
        ArbRecordEntry entry = buildArbEntry(ACTION_AWARD, reason, adminId, target);

        // 改判场景：目标之外存在验证通过申请 → 关闭并清理双确认进度
        List<Claim> verifiedOthers = claimMapper.selectList(Wrappers.<Claim>lambdaQuery()
                .eq(Claim::getFoundItemId, found.getId())
                .eq(Claim::getStatus, ClaimStatus.VERIFIED)
                .ne(Claim::getId, target.getId()));
        for (Claim displaced : verifiedOthers) {
            closeClaimForArbitration(displaced.getId(), CLOSE_REASON_ARB_REVOKE);
            appendArbRecord(displaced.getId(), buildArbEntry(ACTION_CLOSE_ARB,
                    "仲裁改判：本单原通过验证，改判给 " + targetName, adminId, null));
            notificationService.send(displaced.getApplicantUserId(), NotifyType.CLAIM, "仲裁改判：认领申请已关闭",
                    "「" + title + "」原通过验证的认领申请经平台仲裁改判关闭。仲裁说明：" + reason
                            + "。如有疑问可在认领中心查看时间线。", BIZ_TYPE_CLAIM, displaced.getId());
        }

        if (claimMapper.update(null, Wrappers.<Claim>lambdaUpdate()
                .eq(Claim::getId, target.getId())
                .in(Claim::getStatus, ClaimStatus.PENDING, ClaimStatus.REJECTED, ClaimStatus.CLOSED)
                .set(Claim::getStatus, ClaimStatus.VERIFIED)
                .set(Claim::getVerifierUserId, adminId)
                .set(Claim::getVerifyTime, LocalDateTime.now())
                .set(Claim::getVerifyType, VERIFY_TYPE_ARBITRATION)
                .set(Claim::getAuditReason, "仲裁判定归属：" + reason)
                .set(Claim::getRejectReason, null)
                .set(Claim::getHandoverTime, null)
                .set(Claim::getReceiveTime, null)
                .set(Claim::getUpdateTime, LocalDateTime.now())) == 0) {
            throw new CustomException("目标申请状态已变化，请刷新后重试");
        }
        // 物品 → 待认领（存在验证通过申请，等待双确认）
        if (found.getStatus() != null && found.getStatus() == ItemStatus.FOUND_OPEN) {
            foundItemMapper.update(null, Wrappers.<FoundItem>lambdaUpdate()
                    .eq(FoundItem::getId, found.getId())
                    .eq(FoundItem::getStatus, ItemStatus.FOUND_OPEN)
                    .set(FoundItem::getStatus, ItemStatus.FOUND_CLAIMING)
                    .set(FoundItem::getUpdateTime, LocalDateTime.now()));
        }
        // 其余待验证申请自动关闭
        List<Claim> pendingOthers = claimMapper.selectList(Wrappers.<Claim>lambdaQuery()
                .eq(Claim::getFoundItemId, found.getId())
                .eq(Claim::getStatus, ClaimStatus.PENDING)
                .ne(Claim::getId, target.getId()));
        for (Claim pending : pendingOthers) {
            closeClaimForArbitration(pending.getId(), CLOSE_REASON_ARB_AWARDED);
            appendArbRecord(pending.getId(), buildArbEntry(ACTION_CLOSE_ARB,
                    "判定归属他人，申请自动关闭（归属 " + targetName + "）", adminId, null));
            notificationService.send(pending.getApplicantUserId(), NotifyType.CLAIM, "认领申请已关闭",
                    "您申请认领的「" + title + "」经平台仲裁判定归属他人，您的申请已关闭。仲裁说明：" + reason,
                    BIZ_TYPE_CLAIM, pending.getId());
        }

        appendArbRecord(claim.getId(), entry);
        if (!target.getId().equals(claim.getId())) {
            appendArbRecord(target.getId(), entry);
        }
        // 站内信通知双方（目标申请人 + 拾获方）；争议单非目标时单独告知处理结果
        notificationService.send(target.getApplicantUserId(), NotifyType.CLAIM, "仲裁判定：您为物品认领人",
                "平台已仲裁判定「" + title + "」归属您（单号 " + target.getClaimNo() + "）。仲裁说明：" + reason
                        + "。请与对方约定归还，并在认领中心完成交还双确认。", BIZ_TYPE_CLAIM, target.getId());
        notificationService.send(found.getUserId(), NotifyType.CLAIM, "认领争议仲裁结果",
                "「" + title + "」认领争议已仲裁：判定 " + targetName + " 为认领人。仲裁说明：" + reason
                        + "。请配合申请人完成归还。", BIZ_TYPE_CLAIM, claim.getId());
        if (!claim.getApplicantUserId().equals(target.getApplicantUserId())) {
            notificationService.send(claim.getApplicantUserId(), NotifyType.CLAIM, "争议处理结果",
                    "您对「" + title + "」认领审核结果的争议已处理完毕：物品判定给另一位申请人（"
                            + targetName + "）。仲裁说明：" + reason + "。", BIZ_TYPE_CLAIM, claim.getId());
        }
        log.info("[Arbitration] 判定归属：claimId={}，target={}，foundId={}，改判关闭 {} 单，联动关闭待验证 {} 单",
                claim.getId(), target.getId(), found.getId(), verifiedOthers.size(), pendingOthers.size());
    }

    /** 关闭双方：关闭进行中申请及尚待仲裁的拒绝申请，物品回到招领中重新开放认领。 */
    private void arbitrateClose(Claim claim, FoundItem found, String title, String reason, Long adminId) {
        List<Claim> openClaims = claimMapper.selectList(Wrappers.<Claim>lambdaQuery()
                .eq(Claim::getFoundItemId, found.getId())
                .and(scope -> scope.in(Claim::getStatus, ClaimStatus.PENDING, ClaimStatus.VERIFIED)
                        .or(disputed -> disputed.eq(Claim::getDispute, ClaimStatus.DISPUTE_OPEN)
                                .eq(Claim::getStatus, ClaimStatus.REJECTED)))
                .last("FOR UPDATE"));
        if (openClaims.isEmpty()) {
            throw new CustomException("409", "当前没有待处理的认领争议，请刷新后重试");
        }
        ArbRecordEntry entry = buildArbEntry(ACTION_CLOSE_ARB, reason, adminId, null);
        for (Claim open : openClaims) {
            closeClaimForArbitration(open.getId(), "平台仲裁关闭：" + reason);
            appendArbRecord(open.getId(), entry);
            notificationService.send(open.getApplicantUserId(), NotifyType.CLAIM, "仲裁结果：认领申请已关闭",
                    "「" + title + "」认领争议已由平台仲裁处理：该物品下的认领申请已全部关闭。仲裁说明：" + reason
                            + "。如有新线索可重新申请认领。", BIZ_TYPE_CLAIM, open.getId());
        }
        // 已无验证通过申请 → 物品回到招领中（大厅继续展示，可重新申请）
        if (found.getStatus() != null && found.getStatus() == ItemStatus.FOUND_CLAIMING) {
            foundItemMapper.update(null, Wrappers.<FoundItem>lambdaUpdate()
                    .eq(FoundItem::getId, found.getId())
                    .eq(FoundItem::getStatus, ItemStatus.FOUND_CLAIMING)
                    .set(FoundItem::getStatus, ItemStatus.FOUND_OPEN)
                    .set(FoundItem::getUpdateTime, LocalDateTime.now()));
        }
        notificationService.send(found.getUserId(), NotifyType.CLAIM, "认领争议仲裁结果",
                "「" + title + "」认领争议已仲裁：全部认领申请已关闭，物品重新开放认领。仲裁说明：" + reason,
                BIZ_TYPE_CLAIM, claim.getId());
        log.info("[Arbitration] 关闭双方：claimId={}，foundId={}，关闭 {} 单",
                claim.getId(), found.getId(), openClaims.size());
    }

    private void validateTarget(Claim target, FoundItem found) {
        if (target == null) {
            throw new CustomException("404", "目标认领申请不存在或已删除");
        }
        if (!found.getId().equals(target.getFoundItemId())) {
            throw new CustomException("只能指定该物品的认领申请人进行判定");
        }
        if (target.getStatus() != null && target.getStatus() == ClaimStatus.VERIFIED) {
            throw new CustomException("该申请已是验证通过状态，无需仲裁判定");
        }
        if (target.getStatus() != null && target.getStatus() == ClaimStatus.RETURNED) {
            throw new CustomException("该申请已完成归还，无法改判");
        }
    }

    private void closeClaimForArbitration(Long claimId, String reason) {
        claimMapper.update(null, Wrappers.<Claim>lambdaUpdate()
                .eq(Claim::getId, claimId)
                .in(Claim::getStatus, ClaimStatus.PENDING, ClaimStatus.VERIFIED, ClaimStatus.REJECTED)
                .set(Claim::getStatus, ClaimStatus.CLOSED)
                .set(Claim::getRejectReason, reason)
                .set(Claim::getHandoverTime, null)
                .set(Claim::getReceiveTime, null)
                .set(Claim::getUpdateTime, LocalDateTime.now()));
    }

    private void resolveDisputes(Long foundItemId) {
        claimMapper.update(null, Wrappers.<Claim>lambdaUpdate()
                .eq(Claim::getFoundItemId, foundItemId)
                .eq(Claim::getDispute, ClaimStatus.DISPUTE_OPEN)
                .set(Claim::getDispute, ClaimStatus.DISPUTE_RESOLVED)
                .set(Claim::getUpdateTime, LocalDateTime.now()));
    }

    private void appendArbRecord(Long claimId, ArbRecordEntry entry) {
        // 每次追加前回读最新留痕，同一事务内多次追加不互相覆盖
        Claim fresh = claimMapper.selectById(claimId);
        List<ArbRecordEntry> records = new ArrayList<>(
                JsonUtils.parseList(fresh == null ? null : fresh.getArbRecord(), ArbRecordEntry.class));
        records.add(entry);
        claimMapper.update(null, Wrappers.<Claim>lambdaUpdate()
                .eq(Claim::getId, claimId)
                .set(Claim::getArbRecord, JsonUtils.toJson(records))
                .set(Claim::getUpdateTime, LocalDateTime.now()));
    }

    private ArbRecordEntry buildArbEntry(String result, String note, Long adminId, Claim target) {
        User admin = userMapper.selectById(adminId);
        ArbRecordEntry.ArbRecordEntryBuilder builder = ArbRecordEntry.builder()
                .result(result)
                .resultLabel(ACTION_AWARD.equals(result) ? "判定归属" : "关闭双方")
                .note(note)
                .operatorId(adminId)
                .operatorName(admin == null ? null : admin.getNickname())
                .time(LocalDateTime.now().format(ARB_TIME));
        if (target != null) {
            builder.targetClaimId(target.getId())
                    .targetClaimNo(target.getClaimNo())
                    .targetApplicant(displayName(target.getApplicantUserId()));
        }
        return builder.build();
    }

    private String displayName(Long userId) {
        User user = userId == null ? null : userMapper.selectById(userId);
        return user == null ? "用户" : user.getNickname();
    }

    // ==================== 双确认归还 ====================

    @Override
    @Transactional(rollbackFor = Exception.class)
    public ReturnConfirmResult handover(Long id, Long operatorId, boolean staffView) {
        requireLogin(operatorId);
        Claim claim = requireClaim(id);
        requireVerifying(claim);
        FoundItem found = foundItemMapper.selectById(claim.getFoundItemId());
        if (found == null) {
            throw new CustomException("404", "招领信息不存在或已删除");
        }
        if (!staffView && !operatorId.equals(found.getUserId())) {
            throw new CustomException("403", "仅拾获方或失物招领处可确认交还，认领方请在收到物品后确认收到");
        }
        if (claim.getHandoverTime() != null) {
            throw new CustomException("您已确认过交还，等待认领方确认收到即可完成归还");
        }
        if (claimMapper.update(null, Wrappers.<Claim>lambdaUpdate()
                .eq(Claim::getId, claim.getId())
                .eq(Claim::getStatus, ClaimStatus.VERIFIED)
                .isNull(Claim::getHandoverTime)
                .set(Claim::getHandoverTime, LocalDateTime.now())
                .set(Claim::getUpdateTime, LocalDateTime.now())) == 0) {
            throw new CustomException("确认状态已变化，请刷新后重试");
        }
        boolean returned = claim.getReceiveTime() != null;
        if (returned) {
            finalizeReturn(claim, found);
        } else {
            String title = displayTitle(found.getTitle(), categoryService.isSensitive(found.getCategoryId()), false);
            notificationService.send(claim.getApplicantUserId(), NotifyType.RETURN, "拾获方已确认交还",
                    "「" + title + "」拾获方已确认交还，请在现场收到物品后于认领中心点击\"确认收到\"，"
                            + "双方确认完成后归还流程结束。", BIZ_TYPE_CLAIM, claim.getId());
        }
        log.info("[Claim] 交还确认：claimId={}，operator={}，staff={}，双确认完成={}",
                claim.getId(), operatorId, staffView, returned);
        return confirmResult(claim.getId(), returned);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public ReturnConfirmResult receive(Long id, Long userId) {
        requireLogin(userId);
        Claim claim = requireClaim(id);
        requireVerifying(claim);
        if (!userId.equals(claim.getApplicantUserId())) {
            throw new CustomException("403", "仅认领申请人本人可确认收到物品");
        }
        if (claim.getReceiveTime() != null) {
            throw new CustomException("您已确认过收到，等待拾获方确认交还即可完成归还");
        }
        if (claimMapper.update(null, Wrappers.<Claim>lambdaUpdate()
                .eq(Claim::getId, claim.getId())
                .eq(Claim::getStatus, ClaimStatus.VERIFIED)
                .isNull(Claim::getReceiveTime)
                .set(Claim::getReceiveTime, LocalDateTime.now())
                .set(Claim::getUpdateTime, LocalDateTime.now())) == 0) {
            throw new CustomException("确认状态已变化，请刷新后重试");
        }
        FoundItem found = foundItemMapper.selectById(claim.getFoundItemId());
        if (found == null) {
            throw new CustomException("404", "招领信息不存在或已删除");
        }
        boolean returned = claim.getHandoverTime() != null;
        if (returned) {
            finalizeReturn(claim, found);
        } else {
            String title = displayTitle(found.getTitle(), categoryService.isSensitive(found.getCategoryId()), false);
            notificationService.send(found.getUserId(), NotifyType.RETURN, "认领方已确认收到",
                    "「" + title + "」认领方已确认收到物品，请在交还物品后于认领中心点击\"确认交还\"，"
                            + "双方确认完成后归还流程结束。", BIZ_TYPE_CLAIM, claim.getId());
        }
        log.info("[Claim] 收到确认：claimId={}，applicant={}，双确认完成={}",
                claim.getId(), userId, returned);
        return confirmResult(claim.getId(), returned);
    }

    private void requireVerifying(Claim claim) {
        if (claim.getStatus() == null || claim.getStatus() != ClaimStatus.VERIFIED) {
            throw new CustomException("当前申请状态为「" + ClaimStatus.label(firstNonNull(claim.getStatus(), 0))
                    + "」，双确认仅在验证通过后进行");
        }
    }

    /**
     * 双确认完成联动（同一事务）：claim=已归还、found=已归还、关联 lost=已找到（回写 matched_found_id）、
     * 台账存在则=已领出（记 outbound_time 与 claim_id）；整体失败回滚
     */
    private void finalizeReturn(Claim claim, FoundItem found) {
        if (claimMapper.update(null, Wrappers.<Claim>lambdaUpdate()
                .eq(Claim::getId, claim.getId())
                .eq(Claim::getStatus, ClaimStatus.VERIFIED)
                .set(Claim::getStatus, ClaimStatus.RETURNED)
                .set(Claim::getUpdateTime, LocalDateTime.now())) == 0) {
            throw new CustomException("归还状态已变化，请刷新后重试");
        }
        foundItemMapper.update(null, Wrappers.<FoundItem>lambdaUpdate()
                .eq(FoundItem::getId, found.getId())
                .in(FoundItem::getStatus, ItemStatus.FOUND_OPEN, ItemStatus.FOUND_CLAIMING)
                .set(FoundItem::getStatus, ItemStatus.FOUND_RETURNED)
                .set(FoundItem::getUpdateTime, LocalDateTime.now()));
        if (claim.getLostItemId() != null) {
            lostItemMapper.update(null, Wrappers.<LostItem>lambdaUpdate()
                    .eq(LostItem::getId, claim.getLostItemId())
                    .eq(LostItem::getStatus, ItemStatus.LOST_SEARCHING)
                    .set(LostItem::getStatus, ItemStatus.LOST_FOUND)
                    .set(LostItem::getMatchedFoundId, found.getId())
                    .set(LostItem::getUpdateTime, LocalDateTime.now()));
        }
        if (found.getDepotItemId() != null) {
            depotItemMapper.update(null, Wrappers.<DepotItem>lambdaUpdate()
                    .eq(DepotItem::getId, found.getDepotItemId())
                    .eq(DepotItem::getStatus, DepotStatus.IN_STOCK)
                    .set(DepotItem::getStatus, DepotStatus.OUTBOUND)
                    .set(DepotItem::getOutboundTime, LocalDateTime.now())
                    .set(DepotItem::getClaimId, claim.getId())
                    .set(DepotItem::getUpdateTime, LocalDateTime.now()));
        }

        boolean sensitive = categoryService.isSensitive(found.getCategoryId());
        String title = displayTitle(found.getTitle(), sensitive, false);
        notificationService.send(claim.getApplicantUserId(), NotifyType.RETURN, "归还流程已完成",
                "「" + title + "」双方确认完成，归还流程结束。可对拾获方发表感谢评价，"
                        + "优质感谢将有机会登上感谢墙。", BIZ_TYPE_CLAIM, claim.getId());
        notificationService.send(found.getUserId(), NotifyType.RETURN, "归还流程已完成",
                "「" + title + "」认领方已确认收到，感谢你的拾金不昧。可对失主发表感谢评价，"
                        + "优质感谢将有机会登上感谢墙。", BIZ_TYPE_CLAIM, claim.getId());
        log.info("[Claim] 双确认完成：claimId={}，foundId={}→已归还，lostId={}，depotItemId={}",
                claim.getId(), found.getId(), claim.getLostItemId(), found.getDepotItemId());
    }

    private ReturnConfirmResult confirmResult(Long claimId, boolean returned) {
        Claim latest = claimMapper.selectById(claimId);
        return ReturnConfirmResult.builder()
                .claimId(claimId)
                .status(latest == null ? null : latest.getStatus())
                .statusLabel(latest == null ? null : ClaimStatus.label(latest.getStatus()))
                .handoverTime(latest == null ? null : latest.getHandoverTime())
                .receiveTime(latest == null ? null : latest.getReceiveTime())
                .returned(returned)
                .build();
    }

    private int firstNonNull(Integer value, int fallback) {
        return value == null ? fallback : value;
    }

    /** 当前登录人已发表感谢的单据集合（列表"写感谢"入口控制） */
    private Set<Long> thankedClaimIdsOf(List<Claim> claims, Long viewerId) {
        if (viewerId == null || claims.isEmpty()) {
            return Set.of();
        }
        return thanksMapper.selectList(Wrappers.<Thanks>lambdaQuery()
                        .select(Thanks::getClaimId)
                        .eq(Thanks::getFromUserId, viewerId)
                        .in(Thanks::getClaimId, claims.stream().map(Claim::getId).toList()))
                .stream().map(Thanks::getClaimId).collect(Collectors.toSet());
    }

    private boolean thankedByMe(Long claimId, Long viewerId) {
        if (viewerId == null) {
            return false;
        }
        return thanksMapper.selectCount(Wrappers.<Thanks>lambdaQuery()
                .eq(Thanks::getClaimId, claimId)
                .eq(Thanks::getFromUserId, viewerId)) > 0;
    }

    // ==================== 行组装 ====================

    private List<ClaimDTO> assembleRows(List<Claim> claims, boolean auditorView, boolean staffView, Long viewerId) {
        if (claims.isEmpty()) {
            return List.of();
        }
        ClaimDict dict = loadDict();
        Map<Long, FoundItem> foundMap = batch(claims.stream().map(Claim::getFoundItemId).collect(Collectors.toSet()),
                ids -> foundItemMapper.selectBatchIds(ids).stream()
                        .collect(Collectors.toMap(FoundItem::getId, f -> f, (a, b) -> a)));
        Map<Long, LostItem> lostMap = batch(claims.stream().map(Claim::getLostItemId)
                        .filter(Objects::nonNull).collect(Collectors.toSet()),
                ids -> lostItemMapper.selectBatchIds(ids).stream()
                        .collect(Collectors.toMap(LostItem::getId, l -> l, (a, b) -> a)));
        Map<Long, User> users = loadUsers(userIdsOf(claims));
        Map<Long, UserProfile> profiles = staffView
                ? userProfileService.mapByUserIds(claims.stream().map(Claim::getApplicantUserId).toList())
                : Map.of();
        Map<Long, Long> pendingCounts = pendingCountsByFound(
                claims.stream().map(Claim::getFoundItemId).collect(Collectors.toSet()));
        Set<Long> thankedClaimIds = thankedClaimIdsOf(claims, viewerId);

        return claims.stream().map(claim -> {
            FoundItem found = foundMap.get(claim.getFoundItemId());
            boolean sensitive = found != null && dict.sensitiveIds().contains(found.getCategoryId());
            ClaimDTO dto = new ClaimDTO();
            dto.setId(claim.getId());
            dto.setClaimNo(claim.getClaimNo());
            dto.setStatus(claim.getStatus());
            dto.setStatusLabel(ClaimStatus.label(claim.getStatus()));
            dto.setFeatureDesc(claim.getFeatureDesc());
            dto.setAuditReason(unifiedAuditReason(claim));
            dto.setDispute(claim.getDispute());
            dto.setCreateTime(claim.getCreateTime());
            dto.setVerifyTime(claim.getVerifyTime());
            dto.setVerifyType(claim.getVerifyType());
            dto.setVerifyTypeLabel(verifyTypeLabel(claim.getVerifyType()));
            dto.setVerifierName(verifierName(claim.getVerifierUserId(), users));
            boolean credentialChecked = StringUtils.hasText(claim.getCredentialCheck());
            dto.setCredentialVerified(credentialChecked);
            if (credentialChecked && staffView) {
                dto.setCredentialCheck(CredentialCheck.of(JsonUtils.parseTree(claim.getCredentialCheck())));
            }
            dto.setHandoverTime(claim.getHandoverTime());
            dto.setReceiveTime(claim.getReceiveTime());
            dto.setThankedByMe(thankedClaimIds.contains(claim.getId()));
            dto.setPendingCount(pendingCounts.getOrDefault(claim.getFoundItemId(), 0L).intValue());
            if (auditorView) {
                dto.setAiAdvice(ClaimAiAdvice.of(JsonUtils.parseTree(claim.getAiAdvice())));
            }
            dto.setApplicant(applicantVO(claim.getApplicantUserId(), users, profiles, staffView));
            dto.setFoundItem(foundBrief(found, dict, sensitive, staffView, auditorView || staffView));
            Long lostItemId = claim.getLostItemId();
            dto.setLostItem(lostBrief(lostItemId == null ? null : lostMap.get(lostItemId)));
            return dto;
        }).toList();
    }

    private ClaimDTO.ApplicantVO applicantVO(Long applicantId, Map<Long, User> users,
                                             Map<Long, UserProfile> profiles, boolean staffView) {
        User user = users.get(applicantId);
        ClaimDTO.ApplicantVO vo = new ClaimDTO.ApplicantVO();
        vo.setUserId(applicantId);
        if (user != null) {
            vo.setNickname(user.getNickname());
            vo.setAvatar(user.getAvatar());
            vo.setRole(user.getRole());
        }
        if (staffView) {
            UserProfile profile = profiles.get(applicantId);
            if (profile != null) {
                vo.setStudentNo(profile.getStudentNo());
                vo.setDepartment(profile.getDepartment());
            }
        }
        return vo;
    }

    private ClaimDTO.FoundBriefVO foundBrief(FoundItem found, ClaimDict dict,
                                             boolean sensitive, boolean staffView,
                                             boolean originalImagesAllowed) {
        if (found == null) {
            return null;
        }
        ClaimDTO.FoundBriefVO vo = new ClaimDTO.FoundBriefVO();
        vo.setId(found.getId());
        vo.setTitle(sensitive && !originalImagesAllowed
                ? SensitiveUtils.publicCredentialTitle(dict.categoryPaths().get(found.getCategoryId()), false)
                : displayTitle(found.getTitle(), sensitive, staffView));
        List<String> images = SensitiveUtils.imagesForDisplay(JsonUtils.parseStringList(found.getImages()),
                sensitive, originalImagesAllowed);
        vo.setCoverImage(images.isEmpty() ? null : images.get(0));
        vo.setImageCount(images.size());
        vo.setCategoryName(dict.categoryPaths().get(found.getCategoryId()));
        vo.setSensitive(sensitive);
        vo.setStatus(found.getStatus());
        vo.setStatusLabel(ItemStatus.foundLabel(found.getStatus()));
        vo.setSource(found.getSource());
        vo.setPickupTime(found.getPickupTime());
        vo.setLocationName(found.getLocationId() == null ? null
                : dict.locationPaths().get(found.getLocationId()));
        return vo;
    }

    private ClaimDTO.LostBriefVO lostBrief(LostItem lost) {
        if (lost == null) {
            return null;
        }
        ClaimDTO.LostBriefVO vo = new ClaimDTO.LostBriefVO();
        vo.setId(lost.getId());
        vo.setTitle(lost.getTitle());
        vo.setLostTime(lost.getLostTime());
        vo.setStatus(lost.getStatus());
        vo.setStatusLabel(ItemStatus.lostLabel(lost.getStatus()));
        return vo;
    }

    // ==================== 权限与工具 ====================

    /**
     * 审核权归属唯一事实源：证件卡类 → 仅 staff；招领处代管 → 仅 staff；其余 → 拾获者本人
     */
    private AuditRole resolveAuditRole(FoundItem found, boolean sensitive, boolean staffView, Long viewerId) {
        if (sensitive) {
            return staffView ? AuditRole.staff() : AuditRole.none(DENIED_SENSITIVE);
        }
        if (SOURCE_STAFF.equals(found.getSource())) {
            return staffView ? AuditRole.staff() : AuditRole.none(DENIED_DEPOT);
        }
        if (viewerId != null && viewerId.equals(found.getUserId())) {
            return AuditRole.owner();
        }
        return AuditRole.none(DENIED_NOT_OWNER);
    }

    private FoundItem lockFound(Long foundItemId) {
        List<FoundItem> rows = foundItemMapper.selectList(Wrappers.<FoundItem>lambdaQuery()
                .eq(FoundItem::getId, foundItemId).last("FOR UPDATE"));
        FoundItem found = rows.isEmpty() ? null : rows.get(0);
        if (found == null) {
            throw new CustomException("404", "招领信息不存在或已删除");
        }
        if (found.getStatus() != null && (found.getStatus() == ItemStatus.FOUND_RETURNED
                || found.getStatus() == ItemStatus.FOUND_CLOSED)) {
            throw new CustomException("招领信息已" + ItemStatus.foundLabel(found.getStatus())
                    + "，无法审核认领申请");
        }
        return found;
    }

    private Claim requireClaim(Long id) {
        Claim claim = claimMapper.selectById(id);
        if (claim == null) {
            throw new CustomException("404", "认领申请不存在或已删除");
        }
        return claim;
    }

    private Claim lockClaim(Long id) {
        List<Claim> rows = claimMapper.selectList(Wrappers.<Claim>lambdaQuery()
                .eq(Claim::getId, id).last("FOR UPDATE"));
        if (rows.isEmpty()) {
            throw new CustomException("404", "认领申请不存在或已删除");
        }
        return rows.getFirst();
    }

    private void requireLogin(Long userId) {
        if (userId == null) {
            throw new CustomException("401", "请先登录");
        }
    }

    private Set<Long> myFoundIds(Long userId) {
        return foundItemMapper.selectList(Wrappers.<FoundItem>lambdaQuery()
                        .select(FoundItem::getId).eq(FoundItem::getUserId, userId)).stream()
                .map(FoundItem::getId).collect(Collectors.toSet());
    }

    /** staff 审核队列数据范围：招领处代管（source=staff）全部 + 证件卡类（任意来源） */
    private Set<Long> staffScopeFoundIds(boolean sensitiveOnly) {
        ClaimDict dict = loadDict();
        Set<Long> sensitiveIds = dict.sensitiveIds();
        if (sensitiveOnly) {
            return sensitiveIds.isEmpty() ? Set.of()
                    : foundItemMapper.selectList(Wrappers.<FoundItem>lambdaQuery()
                            .select(FoundItem::getId).in(FoundItem::getCategoryId, sensitiveIds)).stream()
                    .map(FoundItem::getId).collect(Collectors.toSet());
        }
        if (sensitiveIds.isEmpty()) {
            return foundItemMapper.selectList(Wrappers.<FoundItem>lambdaQuery()
                    .select(FoundItem::getId).eq(FoundItem::getSource, SOURCE_STAFF)).stream()
                    .map(FoundItem::getId).collect(Collectors.toSet());
        }
        return foundItemMapper.selectList(Wrappers.<FoundItem>lambdaQuery()
                        .select(FoundItem::getId)
                        .and(w -> w.eq(FoundItem::getSource, SOURCE_STAFF)
                                .or().in(FoundItem::getCategoryId, sensitiveIds))).stream()
                .map(FoundItem::getId).collect(Collectors.toSet());
    }

    private Map<Long, Long> pendingCountsByFound(Set<Long> foundIds) {
        if (foundIds.isEmpty()) {
            return Map.of();
        }
        Map<Long, Long> counts = new HashMap<>();
        claimMapper.selectMaps(Wrappers.<Claim>query()
                        .select("found_item_id", "COUNT(*) AS cnt")
                        .in("found_item_id", foundIds)
                        .eq("status", ClaimStatus.PENDING)
                        .groupBy("found_item_id"))
                .forEach(row -> counts.put(longOf(row.get("found_item_id")), longOf(row.get("cnt"))));
        return counts;
    }

    /** 单条场景的待验证竞争数（详情页角标；查询本身已含当前待验证中的本条） */
    private Integer pendingCountOf(Long foundItemId) {
        return claimMapper.selectCount(Wrappers.<Claim>lambdaQuery()
                .eq(Claim::getFoundItemId, foundItemId)
                .eq(Claim::getStatus, ClaimStatus.PENDING)).intValue();
    }

    private <T> Map<Long, T> batch(Set<Long> ids, Function<Collection<Long>, Map<Long, T>> loader) {
        Set<Long> distinct = ids.stream().filter(Objects::nonNull).collect(Collectors.toCollection(LinkedHashSet::new));
        return distinct.isEmpty() ? Map.of() : loader.apply(distinct);
    }

    private Map<Long, User> loadUsers(List<Long> userIds) {
        Set<Long> ids = userIds.stream().filter(Objects::nonNull).collect(Collectors.toCollection(LinkedHashSet::new));
        if (ids.isEmpty()) {
            return Map.of();
        }
        return userMapper.selectBatchIds(ids).stream()
                .collect(Collectors.toMap(User::getId, u -> u, (a, b) -> a));
    }

    private List<Long> userIdsOf(List<Claim> claims) {
        Set<Long> ids = new LinkedHashSet<>();
        claims.stream().map(Claim::getApplicantUserId).filter(Objects::nonNull).forEach(ids::add);
        claims.stream().map(Claim::getVerifierUserId).filter(Objects::nonNull).forEach(ids::add);
        return new ArrayList<>(ids);
    }

    private String verifierName(Long verifierUserId, Map<Long, User> users) {
        User verifier = verifierUserId == null ? null : users.get(verifierUserId);
        return verifier == null ? null : verifier.getNickname();
    }

    /** 审核理由归一：拒绝/已关闭读 reject_reason，通过/已归还读 audit_reason（时间线直读） */
    private String unifiedAuditReason(Claim claim) {
        if (claim.getStatus() == null) {
            return null;
        }
        if (claim.getStatus() == ClaimStatus.REJECTED || claim.getStatus() == ClaimStatus.CLOSED) {
            return claim.getRejectReason();
        }
        if (claim.getStatus() == ClaimStatus.VERIFIED || claim.getStatus() == ClaimStatus.RETURNED) {
            return claim.getAuditReason();
        }
        return null;
    }

    private String verifyTypeLabel(String verifyType) {
        if (VERIFY_TYPE_CREDENTIAL.equals(verifyType)) {
            return "证件核验";
        }
        if (VERIFY_TYPE_FEATURE.equals(verifyType)) {
            return "特征描述核验";
        }
        if (VERIFY_TYPE_ARBITRATION.equals(verifyType)) {
            return "平台仲裁";
        }
        return verifyType;
    }

    /** 证件卡类标题/描述对非 staff 展示侧脱敏（库中存原文） */
    private String displayTitle(String text, boolean sensitive, boolean staffView) {
        if (text == null) {
            return null;
        }
        return sensitive && !staffView ? SensitiveUtils.maskText(text) : text;
    }

    private String brief(String text) {
        if (!StringUtils.hasText(text)) {
            return null;
        }
        String value = text.trim();
        return value.length() > DESCRIPTION_BRIEF_LIMIT
                ? value.substring(0, DESCRIPTION_BRIEF_LIMIT) + "…" : value;
    }

    private ClaimDict loadDict() {
        List<Category> categories = categoryService.list();
        Map<Long, Category> categoryById = categories.stream()
                .collect(Collectors.toMap(Category::getId, c -> c, (a, b) -> a));
        Map<Long, String> categoryPaths = new HashMap<>();
        Set<Long> sensitiveIds = categories.stream()
                .filter(c -> c.getSensitive() != null && c.getSensitive() == 1)
                .map(Category::getId).collect(Collectors.toSet());
        for (Category category : categories) {
            Category parent = category.getParentId() == null || category.getParentId() == 0
                    ? null : categoryById.get(category.getParentId());
            categoryPaths.put(category.getId(), parent == null ? category.getName()
                    : parent.getName() + "-" + category.getName());
            if (parent != null && sensitiveIds.contains(parent.getId())) {
                sensitiveIds.add(category.getId());
            }
        }
        List<Location> locations = locationService.list();
        Map<Long, Location> locationById = locations.stream()
                .collect(Collectors.toMap(Location::getId, l -> l, (a, b) -> a));
        Map<Long, String> locationPaths = new HashMap<>();
        for (Location location : locations) {
            Location parent = location.getParentId() == null || location.getParentId() == 0
                    ? null : locationById.get(location.getParentId());
            locationPaths.put(location.getId(), parent == null ? location.getName()
                    : parent.getName() + "/" + location.getName());
        }
        return new ClaimDict(categoryPaths, sensitiveIds, locationPaths);
    }

    private Page<Claim> pageOf(ClaimQuery query) {
        int num = query.getPageNum() == null || query.getPageNum() < 1 ? 1 : query.getPageNum();
        int size = query.getPageSize() == null || query.getPageSize() < 1 ? 10 : Math.min(query.getPageSize(), 50);
        return new Page<>(num, size);
    }

    /** 待验证 tab 先进先审（按提交时间正序），其余场景最新优先 */
    private boolean pendingFirst(ClaimQuery query) {
        return query.getStatus() != null && query.getStatus() == ClaimStatus.PENDING;
    }

    private ClaimPageVO pageVO(Page<Claim> page, Map<Integer, Long> counts, List<ClaimDTO> rows) {
        ClaimPageVO vo = new ClaimPageVO();
        vo.setPage(new Page<ClaimDTO>(page.getCurrent(), page.getSize(), page.getTotal()).setRecords(rows));
        vo.setStatusCounts(counts);
        return vo;
    }

    private ClaimPageVO emptyVO() {
        ClaimPageVO vo = new ClaimPageVO();
        vo.setPage(new Page<ClaimDTO>(1, 10, 0).setRecords(Collections.emptyList()));
        vo.setStatusCounts(Map.of());
        return vo;
    }

    private int intOf(Object value) {
        return value == null ? 0 : Integer.parseInt(String.valueOf(value));
    }

    private long longOf(Object value) {
        return value == null ? 0L : Long.parseLong(String.valueOf(value));
    }

    private record AuditRole(String role, String deniedReason) {

        static AuditRole owner() {
            return new AuditRole("owner", null);
        }

        static AuditRole staff() {
            return new AuditRole("staff", null);
        }

        static AuditRole none(String deniedReason) {
            return new AuditRole("none", deniedReason);
        }

        boolean isNone() {
            return "none".equals(role);
        }
    }

    private record ClaimDict(Map<Long, String> categoryPaths, Set<Long> sensitiveIds,
                             Map<Long, String> locationPaths) {
    }
}
