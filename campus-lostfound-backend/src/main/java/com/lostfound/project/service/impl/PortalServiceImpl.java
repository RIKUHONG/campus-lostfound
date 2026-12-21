package com.lostfound.project.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.lostfound.project.dto.FoundItemDTO;
import com.lostfound.project.dto.ItemHallQuery;
import com.lostfound.project.dto.LostItemDTO;
import com.lostfound.project.dto.PortalHomeVO;
import com.lostfound.project.dto.ThanksVO;
import com.lostfound.project.entity.Notice;
import com.lostfound.project.entity.User;
import com.lostfound.project.mapper.NoticeMapper;
import com.lostfound.project.mapper.UserMapper;
import com.lostfound.project.service.CategoryService;
import com.lostfound.project.service.FoundItemService;
import com.lostfound.project.service.LostItemService;
import com.lostfound.project.service.PortalService;
import com.lostfound.project.service.StatsService;
import com.lostfound.project.service.ThanksService;
import com.lostfound.project.utils.HtmlUtils;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * 门户首页聚合实现：列表区块复用大厅公开查询（脱敏口径一致），
 * 榜单与指标走 StatsService（三视角同源同口径）
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PortalServiceImpl implements PortalService {

    private static final int LATEST_FOUND = 8;
    private static final int LATEST_LOST = 6;
    private static final int THANKS_LIMIT = 3;

    /** TASK020 公告管理上线前的种子公告（notice 表无上线公告时幂等补一条） */
    private static final String SEED_NOTICE_TITLE = "关于证件卡类物品集中招领与线下核验的公告";
    private static final String SEED_NOTICE_CONTENT = """
            <p>近期失物招领处已集中登记多张校园卡、身份证等证件类物品。请丢失证件的师生尽快前往<b>各校区失物招领处</b>核验认领，认领时请携带本人有效证件，配合工作人员完成证件核验留痕登记。</p>\
            <p>平台内证件卡类信息均已脱敏展示，线上仅提供信息检索，实物认领需线下人工核验。长期无人认领的实物将按平台规则逾期上交处理。</p>\
            <p>如有疑问，可通过平台消息中心咨询，或前往失物招领处现场办理。</p>""";

    private final StatsService statsService;
    private final FoundItemService foundItemService;
    private final LostItemService lostItemService;
    private final CategoryService categoryService;
    private final ThanksService thanksService;
    private final NoticeMapper noticeMapper;
    private final UserMapper userMapper;

    @Override
    public PortalHomeVO portalHome() {
        ItemHallQuery foundQuery = new ItemHallQuery();
        foundQuery.setPageNum(1);
        foundQuery.setPageSize(LATEST_FOUND);
        ItemHallQuery lostQuery = new ItemHallQuery();
        lostQuery.setPageNum(1);
        lostQuery.setPageSize(LATEST_LOST);

        List<FoundItemDTO> latestFound = foundItemService.hallPage(foundQuery).getRecords();
        List<LostItemDTO> latestLost = lostItemService.hallPage(lostQuery).getRecords();
        return PortalHomeVO.builder()
                .stats(statsService.portalStats())
                .latestFound(latestFound)
                .latestLost(latestLost)
                .categories(categoryService.getTree(false))
                .thanksFeatured(featuredThanks())
                .notice(latestNotice())
                .build();
    }

    // ==================== 感谢墙精选（精选优先，不足补最新） ====================

    private List<ThanksVO> featuredThanks() {
        List<ThanksVO> featured = thanksService.wall(1, THANKS_LIMIT, true).getPage().getRecords();
        if (featured.size() >= THANKS_LIMIT) {
            return featured;
        }
        List<ThanksVO> latest = thanksService.wall(1, THANKS_LIMIT, null).getPage().getRecords();
        List<ThanksVO> merged = new ArrayList<>(featured);
        latest.stream()
                .filter(item -> featured.stream().noneMatch(f -> Objects.equals(f.getId(), item.getId())))
                .forEach(merged::add);
        return merged.size() > THANKS_LIMIT ? new ArrayList<>(merged.subList(0, THANKS_LIMIT)) : merged;
    }

    // ==================== 最新上线公告（无则补种子公告） ====================

    private PortalHomeVO.NoticeBrief latestNotice() {
        Notice notice = noticeMapper.selectOne(new QueryWrapper<Notice>()
                .eq("status", 1)
                .orderByDesc("is_top")
                .orderByDesc("publish_time")
                .orderByDesc("id")
                .last("LIMIT 1"));
        if (notice == null) {
            notice = seedNotice();
        }
        if (notice == null) {
            return null;
        }
        return PortalHomeVO.NoticeBrief.builder()
                .id(notice.getId())
                .title(notice.getTitle())
                .content(notice.getContent())
                .summary(plainSummary(notice.getContent()))
                .type(notice.getType())
                .top(notice.getIsTop() != null && notice.getIsTop() == 1)
                .publishTime(notice.getPublishTime() != null ? notice.getPublishTime() : notice.getCreateTime())
                .build();
    }

    /** 种子公告幂等落库：并发插入失败时仅本次返回未落库对象，不影响首页展示 */
    private Notice seedNotice() {
        Notice notice = new Notice();
        notice.setTitle(SEED_NOTICE_TITLE);
        notice.setContent(SEED_NOTICE_CONTENT);
        notice.setType("platform");
        notice.setPublisherId(defaultPublisherId());
        notice.setIsTop(1);
        notice.setStatus(1);
        notice.setPublishTime(LocalDateTime.now().withNano(0));
        notice.setDeleted(0);
        try {
            noticeMapper.insert(notice);
        } catch (Exception e) {
            log.warn("[Portal] 种子公告写入失败（可能已由并发请求写入）：{}", e.getMessage());
        }
        return notice;
    }

    private Long defaultPublisherId() {
        User admin = userMapper.selectOne(new QueryWrapper<User>()
                .eq("role", "admin")
                .eq("status", 1)
                .orderByAsc("id")
                .last("LIMIT 1"));
        return admin == null ? 0L : admin.getId();
    }

    /** 富文本转纯文本摘要（Jsoup 提取，截断 120 字，与公告模块共用 HtmlUtils） */
    private String plainSummary(String html) {
        return html == null || html.isBlank() ? null : HtmlUtils.summary(html, 120);
    }
}
