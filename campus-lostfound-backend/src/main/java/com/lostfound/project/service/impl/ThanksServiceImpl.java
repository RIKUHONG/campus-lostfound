package com.lostfound.project.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.lostfound.project.common.ClaimStatus;
import com.lostfound.project.common.NotifyType;
import com.lostfound.project.dto.ThanksAdminQuery;
import com.lostfound.project.dto.ThanksAdminVO;
import com.lostfound.project.dto.ThanksCreateRequest;
import com.lostfound.project.dto.ThanksVO;
import com.lostfound.project.dto.ThanksWallVO;
import com.lostfound.project.entity.Claim;
import com.lostfound.project.entity.FoundItem;
import com.lostfound.project.entity.Thanks;
import com.lostfound.project.entity.User;
import com.lostfound.project.exception.CustomException;
import com.lostfound.project.mapper.ClaimMapper;
import com.lostfound.project.mapper.FoundItemMapper;
import com.lostfound.project.mapper.ThanksMapper;
import com.lostfound.project.mapper.UserMapper;
import com.lostfound.project.service.CategoryService;
import com.lostfound.project.service.NotificationService;
import com.lostfound.project.service.ThanksService;
import com.lostfound.project.utils.SensitiveUtils;
import com.lostfound.project.utils.SensitiveWords;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.LinkedHashSet;
import java.util.stream.Collectors;

import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;

/**
 * 感谢互评实现：方向按发起人身份推导（申请人→致拾获方，拾获者→致失主），
 * 每方向每单仅一次；证件卡类物品标题在展示侧统一脱敏
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ThanksServiceImpl extends ServiceImpl<ThanksMapper, Thanks> implements ThanksService {

    public static final String DIRECTION_TO_FINDER = "thanks_to_finder";
    public static final String DIRECTION_TO_OWNER = "thanks_to_owner";

    private static final String BIZ_TYPE_CLAIM = "claim";
    private static final int CONTENT_MIN = 2;
    private static final int CONTENT_MAX = 500;

    private final ClaimMapper claimMapper;
    private final FoundItemMapper foundItemMapper;
    private final UserMapper userMapper;
    private final CategoryService categoryService;
    private final NotificationService notificationService;

    @Override
    public ThanksVO create(ThanksCreateRequest request, Long fromUserId) {
        requireLogin(fromUserId);
        String content = request.getContent() == null ? "" : request.getContent().trim();
        if (content.length() < CONTENT_MIN || content.length() > CONTENT_MAX) {
            throw new CustomException("感谢内容需 " + CONTENT_MIN + "-" + CONTENT_MAX + " 字");
        }
        String hitWord = SensitiveWords.findFirst(content);
        if (hitWord != null) {
            throw new CustomException("感谢内容包含违禁词「" + hitWord + "」，请修改后重试");
        }

        Claim claim = claimMapper.selectById(request.getClaimId());
        if (claim == null) {
            throw new CustomException("404", "认领申请不存在或已删除");
        }
        if (claim.getStatus() == null || claim.getStatus() != ClaimStatus.RETURNED) {
            throw new CustomException("仅归还完成（双确认结束）后可发表感谢评价");
        }
        FoundItem found = foundItemMapper.selectById(claim.getFoundItemId());
        if (found == null) {
            throw new CustomException("404", "招领信息不存在或已删除");
        }

        boolean fromApplicant = fromUserId.equals(claim.getApplicantUserId());
        boolean fromFinder = fromUserId.equals(found.getUserId());
        if (!fromApplicant && !fromFinder) {
            throw new CustomException("403", "仅归还双方可发表感谢评价");
        }
        if (thanksMapper().selectCount(Wrappers.<Thanks>lambdaQuery()
                .eq(Thanks::getClaimId, claim.getId())
                .eq(Thanks::getFromUserId, fromUserId)) > 0) {
            throw new CustomException("该认领单您已评价过，每单每方向仅一次");
        }

        Thanks thanks = new Thanks();
        thanks.setClaimId(claim.getId());
        thanks.setFromUserId(fromUserId);
        thanks.setToUserId(fromApplicant ? found.getUserId() : claim.getApplicantUserId());
        thanks.setDirection(fromApplicant ? DIRECTION_TO_FINDER : DIRECTION_TO_OWNER);
        thanks.setContent(content);
        thanks.setRating(request.getRating());
        thanks.setFeatured(0);
        thanks.setHidden(0);
        thanks.setDeleted(0);
        save(thanks);

        notifyCounterpart(thanks, claim, found);
        log.info("[Thanks] 感谢评价已提交：thanksId={}，claimId={}，from={}，to={}，rating={}",
                thanks.getId(), claim.getId(), thanks.getFromUserId(), thanks.getToUserId(), thanks.getRating());
        return assembleRows(List.of(thanks)).get(0);
    }

    private void notifyCounterpart(Thanks thanks, Claim claim, FoundItem found) {
        boolean sensitive = categoryService.isSensitive(found.getCategoryId());
        String title = sensitive ? SensitiveUtils.publicCredentialTitle(
                categoryService.buildFullPath(found.getCategoryId()), false) : found.getTitle();
        User from = userMapper.selectById(thanks.getFromUserId());
        String fromName = from == null ? "用户" : from.getNickname();
        notificationService.send(thanks.getToUserId(), NotifyType.RETURN, "收到新的感谢评价",
                fromName + " 对「" + title + "」的归还向你送出 " + thanks.getRating() + " 星感谢："
                        + brief(thanks.getContent() == null ? "" : thanks.getContent()),
                BIZ_TYPE_CLAIM, claim.getId());
    }

    @Override
    public Page<ThanksVO> mine(Long userId, String direction, Integer pageNum, Integer pageSize) {
        requireLogin(userId);
        boolean received = "received".equalsIgnoreCase(direction);
        Page<Thanks> page = new Page<>(pageNumOf(pageNum), pageSizeOf(pageSize));
        Page<Thanks> result = page(page, Wrappers.<Thanks>lambdaQuery()
                .eq(received ? Thanks::getToUserId : Thanks::getFromUserId, userId)
                .orderByDesc(Thanks::getCreateTime)
                .orderByDesc(Thanks::getId));
        Page<ThanksVO> vo = new Page<>(result.getCurrent(), result.getSize(), result.getTotal());
        vo.setRecords(assembleRows(result.getRecords()));
        return vo;
    }

    @Override
    public ThanksWallVO wall(Integer pageNum, Integer pageSize, Boolean featuredOnly) {
        Page<Thanks> page = new Page<>(pageNumOf(pageNum), pageSizeOf(pageSize));
        Page<Thanks> result = page(page, Wrappers.<Thanks>lambdaQuery()
                .eq(Thanks::getHidden, 0)
                .eq(Boolean.TRUE.equals(featuredOnly), Thanks::getFeatured, 1)
                .orderByDesc(Thanks::getCreateTime)
                .orderByDesc(Thanks::getId));

        ThanksWallVO vo = new ThanksWallVO();
        Page<ThanksVO> voPage = new Page<>(result.getCurrent(), result.getSize(), result.getTotal());
        voPage.setRecords(assembleRows(result.getRecords()));
        vo.setPage(voPage);
        thanksMapper().selectMaps(Wrappers.<Thanks>query()
                        .select("COUNT(*) AS cnt", "ROUND(AVG(rating), 1) AS avgRating",
                                "SUM(CASE WHEN featured = 1 THEN 1 ELSE 0 END) AS featuredCnt")
                        .eq("hidden", 0))
                .stream().findFirst().ifPresent(row -> {
                    vo.setTotalCount(longOf(row.get("cnt")));
                    vo.setAvgRating(doubleOf(row.get("avgRating")));
                    vo.setFeaturedCount(longOf(row.get("featuredCnt")));
                });
        return vo;
    }

    // ==================== 管理端运营 ====================

    @Override
    public ThanksAdminVO adminPage(ThanksAdminQuery query) {
        String keyword = StringUtils.hasText(query.getKeyword()) ? query.getKeyword().trim() : null;
        // 条件值先求值（Wrapper 值参数总是被求值，Boolean 拆箱在缺省时会 NPE）
        Integer featuredFlag = query.getFeatured() == null ? null : (query.getFeatured() ? 1 : 0);
        Integer hiddenFlag = query.getHidden() == null ? null : (query.getHidden() ? 1 : 0);
        Page<Thanks> page = new Page<>(pageNumOf(query.getPageNum()), pageSizeOf(query.getPageSize()));
        Page<Thanks> result = page(page, Wrappers.<Thanks>lambdaQuery()
                .like(keyword != null, Thanks::getContent, keyword)
                .eq(StringUtils.hasText(query.getDirection()), Thanks::getDirection, query.getDirection())
                .eq(featuredFlag != null, Thanks::getFeatured, featuredFlag)
                .eq(hiddenFlag != null, Thanks::getHidden, hiddenFlag)
                .orderByDesc(Thanks::getFeatured)
                .orderByDesc(Thanks::getCreateTime)
                .orderByDesc(Thanks::getId));

        ThanksAdminVO vo = new ThanksAdminVO();
        Page<ThanksVO> voPage = new Page<>(result.getCurrent(), result.getSize(), result.getTotal());
        voPage.setRecords(assembleRows(result.getRecords()));
        vo.setPage(voPage);
        thanksMapper().selectMaps(Wrappers.<Thanks>query()
                        .select("COUNT(*) AS cnt", "ROUND(AVG(rating), 1) AS avgRating",
                                "SUM(CASE WHEN hidden = 1 THEN 1 ELSE 0 END) AS hiddenCnt",
                                "SUM(CASE WHEN featured = 1 THEN 1 ELSE 0 END) AS featuredCnt",
                                "SUM(CASE WHEN hidden = 0 THEN 1 ELSE 0 END) AS visibleCnt"))
                .stream().findFirst().ifPresent(row -> {
                    vo.setTotalCount(longOf(row.get("cnt")));
                    vo.setAvgRating(doubleOf(row.get("avgRating")));
                    vo.setHiddenCount(longOf(row.get("hiddenCnt")));
                    vo.setFeaturedCount(longOf(row.get("featuredCnt")));
                    vo.setVisibleCount(longOf(row.get("visibleCnt")));
                });
        return vo;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void setFeatured(Long id, boolean featured) {
        Thanks thanks = requireThanks(id);
        if (featured && thanks.getHidden() != null && thanks.getHidden() == 1) {
            throw new CustomException("已隐藏的感谢不可精选，请先恢复展示");
        }
        if (thanksMapper().update(null, Wrappers.<Thanks>lambdaUpdate()
                .eq(Thanks::getId, id)
                .set(Thanks::getFeatured, featured ? 1 : 0)
                .set(Thanks::getUpdateTime, LocalDateTime.now())) == 0) {
            throw new CustomException("操作失败，请刷新后重试");
        }
        if (featured) {
            notificationService.send(thanks.getFromUserId(), NotifyType.SYSTEM, "感谢入选精选",
                    "你发表的感谢评价被评为精选，已在首页精选区与感谢墙精选位展示，感谢你的暖心反馈。",
                    BIZ_TYPE_CLAIM, thanks.getClaimId());
        }
        log.info("[Thanks] 运营精选：thanksId={}，featured={}", id, featured);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void setHidden(Long id, boolean hidden) {
        Thanks thanks = requireThanks(id);
        if (thanksMapper().update(null, Wrappers.<Thanks>lambdaUpdate()
                .eq(Thanks::getId, id)
                .set(Thanks::getHidden, hidden ? 1 : 0)
                .set(Thanks::getUpdateTime, LocalDateTime.now())) == 0) {
            throw new CustomException("操作失败，请刷新后重试");
        }
        if (hidden) {
            // 隐藏连带取消精选，避免精选区引用违规内容
            thanksMapper().update(null, Wrappers.<Thanks>lambdaUpdate()
                    .eq(Thanks::getId, id)
                    .eq(Thanks::getFeatured, 1)
                    .set(Thanks::getFeatured, 0));
            notificationService.send(thanks.getFromUserId(), NotifyType.SYSTEM, "感谢已隐藏",
                    "你发表的感谢评价因内容不符合社区规范已从感谢墙隐藏，如有疑问请联系平台管理员。",
                    BIZ_TYPE_CLAIM, thanks.getClaimId());
        }
        log.info("[Thanks] 运营隐藏：thanksId={}，hidden={}", id, hidden);
    }

    private Thanks requireThanks(Long id) {
        Thanks thanks = thanksMapper().selectById(id);
        if (thanks == null) {
            throw new CustomException("404", "感谢评价不存在或已删除");
        }
        return thanks;
    }

    // ==================== 行组装 ====================

    private List<ThanksVO> assembleRows(List<Thanks> rows) {
        if (rows == null || rows.isEmpty()) {
            return List.of();
        }
        Set<Long> userIds = new LinkedHashSet<>();
        rows.forEach(t -> {
            userIds.add(t.getFromUserId());
            userIds.add(t.getToUserId());
        });
        Map<Long, User> users = userMapper.selectBatchIds(userIds).stream()
                .collect(Collectors.toMap(User::getId, u -> u, (a, b) -> a));

        Set<Long> claimIds = rows.stream().map(Thanks::getClaimId).collect(Collectors.toSet());
        Map<Long, Claim> claims = claimMapper.selectBatchIds(claimIds).stream()
                .collect(Collectors.toMap(Claim::getId, c -> c, (a, b) -> a));
        Set<Long> foundIds = claims.values().stream()
                .map(Claim::getFoundItemId).filter(Objects::nonNull).collect(Collectors.toSet());
        Map<Long, FoundItem> founds = foundIds.isEmpty() ? Map.of()
                : foundItemMapper.selectBatchIds(foundIds).stream()
                        .collect(Collectors.toMap(FoundItem::getId, f -> f, (a, b) -> a));

        return rows.stream().map(t -> {
            ThanksVO vo = new ThanksVO();
            vo.setId(t.getId());
            vo.setClaimId(t.getClaimId());
            vo.setDirection(t.getDirection());
            vo.setDirectionLabel(DIRECTION_TO_FINDER.equals(t.getDirection()) ? "致拾获方" : "致失主");
            vo.setContent(t.getContent());
            vo.setRating(t.getRating());
            vo.setFeatured(t.getFeatured() != null && t.getFeatured() == 1);
            vo.setHidden(t.getHidden() != null && t.getHidden() == 1);
            vo.setCreateTime(t.getCreateTime());
            vo.setFromUser(userVO(t.getFromUserId(), users));
            vo.setToUser(userVO(t.getToUserId(), users));
            vo.setClaim(claimVO(t.getClaimId(), claims, founds));
            return vo;
        }).toList();
    }

    private ThanksVO.UserBriefVO userVO(Long userId, Map<Long, User> users) {
        User user = users.get(userId);
        ThanksVO.UserBriefVO vo = new ThanksVO.UserBriefVO();
        vo.setUserId(userId);
        if (user != null) {
            vo.setNickname(user.getNickname());
            vo.setAvatar(user.getAvatar());
            vo.setRole(user.getRole());
        }
        return vo;
    }

    private ThanksVO.ClaimBriefVO claimVO(Long claimId, Map<Long, Claim> claims, Map<Long, FoundItem> founds) {
        Claim claim = claims.get(claimId);
        if (claim == null) {
            return null;
        }
        ThanksVO.ClaimBriefVO vo = new ThanksVO.ClaimBriefVO();
        vo.setClaimNo(claim.getClaimNo());
        FoundItem found = founds.get(claim.getFoundItemId());
        if (found != null) {
            vo.setFoundItemId(found.getId());
            vo.setFoundTitle(categoryService.isSensitive(found.getCategoryId())
                    ? SensitiveUtils.publicCredentialTitle(
                            categoryService.buildFullPath(found.getCategoryId()), false) : found.getTitle());
        }
        return vo;
    }

    private ThanksMapper thanksMapper() {
        return this.baseMapper;
    }

    private String brief(String text) {
        return text.length() > 60 ? text.substring(0, 60) + "…" : text;
    }

    private void requireLogin(Long userId) {
        if (userId == null) {
            throw new CustomException("401", "请先登录");
        }
    }

    private int pageNumOf(Integer pageNum) {
        return pageNum == null || pageNum < 1 ? 1 : pageNum;
    }

    private int pageSizeOf(Integer pageSize) {
        return pageSize == null || pageSize < 1 ? 12 : Math.min(pageSize, 50);
    }

    private long longOf(Object value) {
        return value == null ? 0L : Long.parseLong(String.valueOf(value));
    }

    private Double doubleOf(Object value) {
        return value == null ? null : Double.parseDouble(String.valueOf(value));
    }
}
