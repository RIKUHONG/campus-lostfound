package com.lostfound.project.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.lostfound.project.common.NotifyType;
import com.lostfound.project.dto.NoticeDetailVO;
import com.lostfound.project.dto.NoticeQuery;
import com.lostfound.project.dto.NoticeSaveRequest;
import com.lostfound.project.dto.NoticeStatsVO;
import com.lostfound.project.dto.NoticeVO;
import com.lostfound.project.entity.Notice;
import com.lostfound.project.entity.User;
import com.lostfound.project.exception.CustomException;
import com.lostfound.project.mapper.NoticeMapper;
import com.lostfound.project.mapper.UserMapper;
import com.lostfound.project.service.NotificationService;
import com.lostfound.project.service.NoticeService;
import com.lostfound.project.utils.HtmlUtils;
import com.lostfound.project.utils.SensitiveWords;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.LinkedHashSet;
import java.util.stream.Collectors;

/**
 * 公告/招领处通知实现：
 * 正文先 Jsoup 白名单清洗再落库（存储侧防 XSS），列表只回纯文本摘要；
 * 上线动作与全站广播同事务（先落 notification 再 WS 推送，推送失败不影响落库）；
 * 下线/删除仅改变可见性，不回收历史站内信
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class NoticeServiceImpl implements NoticeService {

    public static final String TYPE_PLATFORM = "platform";
    public static final String TYPE_STAFF = "staff";

    private static final DateTimeFormatter TIME_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final int TITLE_MAX = 100;
    /** 站内信正文上限与 notification.content 列宽对齐 */
    private static final int NOTIFY_CONTENT_MAX = 200;

    private final NoticeMapper noticeMapper;
    private final UserMapper userMapper;
    private final NotificationService notificationService;

    // ==================== 管理端 / 招领处列表 ====================

    @Override
    public Page<NoticeVO> adminPage(NoticeQuery query) {
        return pageOf(query, null);
    }

    @Override
    public Page<NoticeVO> staffPage(NoticeQuery query) {
        return pageOf(query, TYPE_STAFF);
    }

    private Page<NoticeVO> pageOf(NoticeQuery query, String forcedType) {
        NoticeQuery q = query == null ? new NoticeQuery() : query;
        Page<Notice> page = noticeMapper.selectPage(new Page<>(pageNumOf(q.getPageNum()), pageSizeOf(q.getPageSize())),
                Wrappers.<Notice>lambdaQuery()
                        .eq(StringUtils.hasText(forcedType), Notice::getType, forcedType)
                        .eq(StringUtils.hasText(q.getType()) && forcedType == null, Notice::getType, q.getType())
                        .eq(q.getStatus() != null, Notice::getStatus, q.getStatus())
                        .like(StringUtils.hasText(q.getKeyword()), Notice::getTitle, trim(q.getKeyword()))
                        .orderByDesc(Notice::getIsTop)
                        .orderByDesc(Notice::getUpdateTime));
        Page<NoticeVO> result = new Page<>(page.getCurrent(), page.getSize(), page.getTotal());
        result.setRecords(assembleRows(page.getRecords()));
        return result;
    }

    @Override
    public NoticeDetailVO detail(Long id) {
        return toDetail(requireNotice(id));
    }

    @Override
    public NoticeStatsVO stats(boolean staffScope) {
        NoticeStatsVO vo = new NoticeStatsVO();
        vo.setTotal(0L);
        vo.setOnline(0L);
        vo.setOffline(0L);
        vo.setTop(0L);
        vo.setPlatform(0L);
        vo.setStaff(0L);
        if (staffScope) {
            vo.setTotal(noticeMapper.selectCount(Wrappers.<Notice>lambdaQuery().eq(Notice::getType, TYPE_STAFF)));
            vo.setOnline(noticeMapper.selectCount(Wrappers.<Notice>lambdaQuery()
                    .eq(Notice::getType, TYPE_STAFF).eq(Notice::getStatus, 1)));
            vo.setOffline(noticeMapper.selectCount(Wrappers.<Notice>lambdaQuery()
                    .eq(Notice::getType, TYPE_STAFF).eq(Notice::getStatus, 0)));
            vo.setTop(noticeMapper.selectCount(Wrappers.<Notice>lambdaQuery()
                    .eq(Notice::getType, TYPE_STAFF).eq(Notice::getIsTop, 1)));
            vo.setStaff(vo.getTotal());
            return vo;
        }
        noticeMapper.selectMaps(Wrappers.<Notice>query()
                        .select("status", "is_top", "type", "COUNT(*) AS cnt")
                        .groupBy("status", "is_top", "type"))
                .forEach(row -> {
                    long cnt = Long.parseLong(String.valueOf(row.get("cnt")));
                    vo.setTotal(vo.getTotal() + cnt);
                    if ("1".equals(String.valueOf(row.get("status")))) {
                        vo.setOnline(vo.getOnline() + cnt);
                    } else {
                        vo.setOffline(vo.getOffline() + cnt);
                    }
                    if ("1".equals(String.valueOf(row.get("is_top")))) {
                        vo.setTop(vo.getTop() + cnt);
                    }
                    if (TYPE_PLATFORM.equals(row.get("type"))) {
                        vo.setPlatform(vo.getPlatform() + cnt);
                    } else if (TYPE_STAFF.equals(row.get("type"))) {
                        vo.setStaff(vo.getStaff() + cnt);
                    }
                });
        return vo;
    }

    // ==================== 写操作 ====================

    @Override
    public NoticeDetailVO create(NoticeSaveRequest request, Long publisherId, boolean staffScope) {
        requireLogin(publisherId);
        Notice notice = new Notice();
        notice.setPublisherId(publisherId);
        applySave(notice, request, staffScope);
        notice.setStatus(0);
        notice.setPublishTime(null);
        notice.setDeleted(0);
        noticeMapper.insert(notice);
        log.info("[Notice] 公告已保存：id={}，type={}，publisher={}，publish={}",
                notice.getId(), notice.getType(), publisherId, Boolean.TRUE.equals(request.getPublish()));
        if (Boolean.TRUE.equals(request.getPublish())) {
            online(notice.getId(), staffScope);
        }
        return detail(notice.getId());
    }

    @Override
    public NoticeDetailVO update(Long id, NoticeSaveRequest request, boolean staffScope) {
        Notice notice = requireNotice(id);
        requireStaffScope(notice, staffScope);
        applySave(notice, request, staffScope);
        noticeMapper.updateById(notice);
        log.info("[Notice] 公告已更新：id={}", id);
        if (Boolean.TRUE.equals(request.getPublish()) && (notice.getStatus() == null || notice.getStatus() != 1)) {
            online(id, staffScope);
        }
        return detail(id);
    }

    /** 填充标题/清洗后正文/类型/置顶，并做敏感词与空内容校验 */
    private void applySave(Notice notice, NoticeSaveRequest request, boolean staffScope) {
        String title = request.getTitle() == null ? "" : request.getTitle().trim();
        if (title.isEmpty() || title.length() > TITLE_MAX) {
            throw new CustomException("标题需 1-" + TITLE_MAX + " 字");
        }
        String content = HtmlUtils.sanitize(request.getContent());
        if (HtmlUtils.plainText(content).isEmpty()) {
            throw new CustomException("正文不能为空（当前正文未包含任何可见文字）");
        }
        String hitWord = SensitiveWords.findFirst(title, HtmlUtils.plainText(content));
        if (hitWord != null) {
            throw new CustomException("内容包含违禁词「" + hitWord + "」，请修改后重试");
        }
        String type = staffScope ? TYPE_STAFF : resolveType(request.getType());
        notice.setTitle(title);
        notice.setContent(content);
        notice.setType(type);
        notice.setIsTop(Integer.valueOf(1).equals(request.getIsTop()) ? 1 : 0);
    }

    private String resolveType(String type) {
        if (!StringUtils.hasText(type)) {
            return TYPE_PLATFORM;
        }
        if (TYPE_PLATFORM.equals(type) || TYPE_STAFF.equals(type)) {
            return type;
        }
        throw new CustomException("公告类型仅支持 platform / staff");
    }

    @Override
    public void setTop(Long id, Integer isTop, boolean staffScope) {
        Notice notice = requireNotice(id);
        requireStaffScope(notice, staffScope);
        notice.setIsTop(Integer.valueOf(1).equals(isTop) ? 1 : 0);
        noticeMapper.updateById(notice);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void online(Long id, boolean staffScope) {
        Notice notice = requireNotice(id);
        requireStaffScope(notice, staffScope);
        if (notice.getStatus() != null && notice.getStatus() == 1) {
            throw new CustomException("公告已处于上线状态");
        }
        notice.setStatus(1);
        notice.setPublishTime(LocalDateTime.now().withNano(0));
        noticeMapper.updateById(notice);
        broadcast(notice);
    }

    @Override
    public void offline(Long id, boolean staffScope) {
        Notice notice = requireNotice(id);
        requireStaffScope(notice, staffScope);
        if (notice.getStatus() == null || notice.getStatus() != 1) {
            throw new CustomException("公告已处于下线状态");
        }
        notice.setStatus(0);
        noticeMapper.updateById(notice);
        log.info("[Notice] 公告已下线，前台即刻不可见：id={}", id);
    }

    @Override
    public void delete(Long id, boolean staffScope) {
        Notice notice = requireNotice(id);
        requireStaffScope(notice, staffScope);
        noticeMapper.deleteById(id);
        log.info("[Notice] 公告已删除（逻辑删除，前台与后台列表即刻不可见）：id={}", id);
    }

    /**
     * 全站广播：对全部启用账号逐条落 NOTICE 站内信并尝试 WS 推送
     * （NotificationService 内部：先落库、事务提交后推送，离线用户仅落库）
     */
    private void broadcast(Notice notice) {
        List<Long> userIds = userMapper.selectObjs(Wrappers.<User>query()
                        .select("id")
                        .eq("status", 1))
                .stream().map(id -> Long.valueOf(String.valueOf(id))).toList();
        String summary = HtmlUtils.summary(notice.getContent(), NOTIFY_CONTENT_MAX);
        String title = (TYPE_STAFF.equals(notice.getType()) ? "【招领处通知】" : "【平台公告】") + notice.getTitle();
        for (Long userId : userIds) {
            notificationService.send(userId, NotifyType.NOTICE, title, summary, "notice", notice.getId());
        }
        log.info("[Notice] 公告上线广播完成：noticeId={}，通知 {} 个账号", notice.getId(), userIds.size());
    }

    // ==================== 前台公开查询 ====================

    @Override
    public Page<NoticeVO> publicPage(String type, Integer pageNum, Integer pageSize) {
        Page<Notice> page = noticeMapper.selectPage(new Page<>(pageNumOf(pageNum), pageSizeOf(pageSize)),
                Wrappers.<Notice>lambdaQuery()
                        .eq(Notice::getStatus, 1)
                        .eq(StringUtils.hasText(type), Notice::getType, type)
                        .orderByDesc(Notice::getIsTop)
                        .orderByDesc(Notice::getPublishTime)
                        .orderByDesc(Notice::getId));
        Page<NoticeVO> result = new Page<>(page.getCurrent(), page.getSize(), page.getTotal());
        result.setRecords(assembleRows(page.getRecords()));
        return result;
    }

    @Override
    public NoticeDetailVO publicDetail(Long id) {
        Notice notice = noticeMapper.selectById(id);
        if (notice == null || notice.getStatus() == null || notice.getStatus() != 1) {
            throw new CustomException("404", "公告不存在或已下线");
        }
        return toDetail(notice);
    }

    // ==================== 行组装 ====================

    private List<NoticeVO> assembleRows(List<Notice> rows) {
        if (rows == null || rows.isEmpty()) {
            return List.of();
        }
        Set<Long> publisherIds = rows.stream().map(Notice::getPublisherId)
                .filter(id -> id != null && id > 0).collect(Collectors.toCollection(LinkedHashSet::new));
        Map<Long, User> users = publisherIds.isEmpty() ? Map.of()
                : userMapper.selectBatchIds(publisherIds).stream()
                        .collect(Collectors.toMap(User::getId, u -> u, (a, b) -> a));
        return rows.stream().map(notice -> NoticeVO.builder()
                .id(notice.getId())
                .title(notice.getTitle())
                .summary(HtmlUtils.summary(notice.getContent()))
                .type(notice.getType())
                .typeLabel(typeLabel(notice.getType()))
                .top(notice.getIsTop() != null && notice.getIsTop() == 1)
                .status(notice.getStatus())
                .publishTime(format(notice.getPublishTime()))
                .updateTime(format(notice.getUpdateTime()))
                .createTime(format(notice.getCreateTime()))
                .publisher(userBrief(notice.getPublisherId(), users))
                .build()).toList();
    }

    private NoticeDetailVO toDetail(Notice notice) {
        return NoticeDetailVO.builder()
                .id(notice.getId())
                .title(notice.getTitle())
                .content(notice.getContent())
                .summary(HtmlUtils.summary(notice.getContent()))
                .type(notice.getType())
                .typeLabel(typeLabel(notice.getType()))
                .top(notice.getIsTop() != null && notice.getIsTop() == 1)
                .status(notice.getStatus())
                .publishTime(format(notice.getPublishTime()))
                .createTime(format(notice.getCreateTime()))
                .updateTime(format(notice.getUpdateTime()))
                .publisher(publisherBrief(notice.getPublisherId()))
                .build();
    }

    private NoticeVO.UserBrief publisherBrief(Long publisherId) {
        if (publisherId == null || publisherId <= 0) {
            return NoticeVO.UserBrief.builder().build();
        }
        User user = userMapper.selectById(publisherId);
        if (user == null) {
            return NoticeVO.UserBrief.builder().userId(publisherId).build();
        }
        return NoticeVO.UserBrief.builder()
                .userId(user.getId())
                .nickname(user.getNickname())
                .avatar(user.getAvatar())
                .role(user.getRole())
                .build();
    }

    private NoticeVO.UserBrief userBrief(Long publisherId, Map<Long, User> users) {
        User user = users.get(publisherId);
        if (user == null) {
            return NoticeVO.UserBrief.builder().userId(publisherId).build();
        }
        return NoticeVO.UserBrief.builder()
                .userId(user.getId())
                .nickname(user.getNickname())
                .avatar(user.getAvatar())
                .role(user.getRole())
                .build();
    }

    private String typeLabel(String type) {
        return TYPE_STAFF.equals(type) ? "招领处通知" : "平台公告";
    }

    private String format(LocalDateTime time) {
        return time == null ? null : TIME_FORMAT.format(time);
    }

    private Notice requireNotice(Long id) {
        Notice notice = noticeMapper.selectById(id);
        if (notice == null) {
            throw new CustomException("404", "公告不存在或已删除");
        }
        return notice;
    }

    /** 招领处工作台仅允许操作 type=staff 的通知 */
    private void requireStaffScope(Notice notice, boolean staffScope) {
        if (staffScope && !TYPE_STAFF.equals(notice.getType())) {
            throw new CustomException("403", "招领处工作台仅可管理招领处通知");
        }
    }

    private void requireLogin(Long userId) {
        if (userId == null) {
            throw new CustomException("401", "请先登录");
        }
    }

    private String trim(String text) {
        return text == null ? null : text.trim();
    }

    private int pageNumOf(Integer pageNum) {
        return pageNum == null || pageNum < 1 ? 1 : pageNum;
    }

    private int pageSizeOf(Integer pageSize) {
        return pageSize == null || pageSize < 1 ? 10 : Math.min(pageSize, 50);
    }
}
