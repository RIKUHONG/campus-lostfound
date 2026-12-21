package com.lostfound.project.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.lostfound.project.common.ItemStatus;
import com.lostfound.project.common.NotifyType;
import com.lostfound.project.dto.AuditActionRequest;
import com.lostfound.project.dto.ItemAuditDTO;
import com.lostfound.project.dto.ItemAuditDetailDTO;
import com.lostfound.project.dto.ItemAuditQuery;
import com.lostfound.project.dto.VisionResult;
import com.lostfound.project.entity.Category;
import com.lostfound.project.entity.DepotItem;
import com.lostfound.project.entity.FoundItem;
import com.lostfound.project.entity.Location;
import com.lostfound.project.entity.LostItem;
import com.lostfound.project.entity.User;
import com.lostfound.project.exception.CustomException;
import com.lostfound.project.mapper.DepotItemMapper;
import com.lostfound.project.mapper.FoundItemMapper;
import com.lostfound.project.mapper.LostItemMapper;
import com.lostfound.project.mapper.UserMapper;
import com.lostfound.project.service.AuditService;
import com.lostfound.project.service.CategoryService;
import com.lostfound.project.service.LocationService;
import com.lostfound.project.service.MatchService;
import com.lostfound.project.service.NotificationService;
import com.lostfound.project.utils.JsonUtils;
import com.lostfound.project.utils.SensitiveWords;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.IntFunction;
import java.util.stream.Collectors;

/**
 * 管理端内容审核与信息生命周期实现
 * 审核动作用条件更新保证状态机原子性（并发双审时后到者收到"已被处理"提示）；
 * 审核结果经 NotificationService 落库并 WebSocket 实时推送；pass 触发 MatchService.autoMatchAsync
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AuditServiceImpl implements AuditService {

    public static final String TYPE_FOUND = "found";
    public static final String TYPE_LOST = "lost";
    private static final String ACTION_PASS = "pass";
    private static final String ACTION_REJECT = "reject";
    private static final String ACTION_TAKEDOWN = "takedown";

    private final FoundItemMapper foundItemMapper;
    private final LostItemMapper lostItemMapper;
    private final DepotItemMapper depotItemMapper;
    private final UserMapper userMapper;
    private final CategoryService categoryService;
    private final LocationService locationService;
    private final MatchService matchService;
    private final NotificationService notificationService;

    // ==================== 生命周期分页 ====================

    @Override
    public Page<ItemAuditDTO> page(String type, ItemAuditQuery query) {
        int pageNum = query.getPageNum() == null || query.getPageNum() < 1 ? 1 : query.getPageNum();
        int pageSize = query.getPageSize() == null || query.getPageSize() < 1 ? 10 : Math.min(query.getPageSize(), 50);
        String keyword = StringUtils.hasText(query.getKeyword()) ? query.getKeyword().trim() : null;
        DictData dict = loadDictData();

        if (TYPE_LOST.equals(type)) {
            return pageLost(query, pageNum, pageSize, keyword, dict);
        }
        return pageFound(query, pageNum, pageSize, keyword, dict);
    }

    private Page<ItemAuditDTO> pageFound(ItemAuditQuery query, int pageNum, int pageSize, String keyword, DictData dict) {
        // 待审核队列先进先审，其余场景按最新提交倒序
        boolean auditing = query.getStatus() != null && query.getStatus() == ItemStatus.FOUND_AUDITING;
        Page<FoundItem> page = foundItemMapper.selectPage(new Page<>(pageNum, pageSize),
                Wrappers.<FoundItem>lambdaQuery()
                        .eq(query.getStatus() != null, FoundItem::getStatus, query.getStatus())
                        .eq(StringUtils.hasText(query.getSource()), FoundItem::getSource, query.getSource())
                        .in(query.getCategoryId() != null, FoundItem::getCategoryId, dict.expandCategory(query.getCategoryId()))
                        .in(query.getLocationId() != null, FoundItem::getLocationId, dict.expandLocation(query.getLocationId()))
                        .ge(query.getBeginDate() != null, FoundItem::getCreateTime, startOfDay(query.getBeginDate()))
                        .le(query.getEndDate() != null, FoundItem::getCreateTime, endOfDay(query.getEndDate()))
                        .and(keyword != null, w -> w.like(FoundItem::getTitle, keyword)
                                .or().like(FoundItem::getDescription, keyword)
                                .or().like(FoundItem::getLocationDetail, keyword))
                        .orderBy(auditing, auditing, FoundItem::getCreateTime)
                        .orderByDesc(FoundItem::getId));

        List<Long> userIds = collectUserIds(page.getRecords().stream().map(FoundItem::getUserId).toList(),
                page.getRecords().stream().map(FoundItem::getAuditUserId).toList());
        Map<Long, User> users = loadUsers(userIds);

        List<ItemAuditDTO> rows = page.getRecords().stream()
                .map(item -> buildFoundRow(item, dict, users))
                .collect(Collectors.toList());
        return new Page<ItemAuditDTO>(page.getCurrent(), page.getSize(), page.getTotal()).setRecords(rows);
    }

    private Page<ItemAuditDTO> pageLost(ItemAuditQuery query, int pageNum, int pageSize, String keyword, DictData dict) {
        boolean auditing = query.getStatus() != null && query.getStatus() == ItemStatus.LOST_AUDITING;
        Page<LostItem> page = lostItemMapper.selectPage(new Page<>(pageNum, pageSize),
                Wrappers.<LostItem>lambdaQuery()
                        .eq(query.getStatus() != null, LostItem::getStatus, query.getStatus())
                        .in(query.getCategoryId() != null, LostItem::getCategoryId, dict.expandCategory(query.getCategoryId()))
                        .in(query.getLocationId() != null, LostItem::getLocationId, dict.expandLocation(query.getLocationId()))
                        .ge(query.getBeginDate() != null, LostItem::getCreateTime, startOfDay(query.getBeginDate()))
                        .le(query.getEndDate() != null, LostItem::getCreateTime, endOfDay(query.getEndDate()))
                        .and(keyword != null, w -> w.like(LostItem::getTitle, keyword)
                                .or().like(LostItem::getDescription, keyword)
                                .or().like(LostItem::getLocationDetail, keyword))
                        .orderBy(auditing, auditing, LostItem::getCreateTime)
                        .orderByDesc(LostItem::getId));

        List<Long> userIds = collectUserIds(page.getRecords().stream().map(LostItem::getUserId).toList(),
                page.getRecords().stream().map(LostItem::getAuditUserId).toList());
        Map<Long, User> users = loadUsers(userIds);

        List<ItemAuditDTO> rows = page.getRecords().stream()
                .map(item -> buildLostRow(item, dict, users))
                .collect(Collectors.toList());
        return new Page<ItemAuditDTO>(page.getCurrent(), page.getSize(), page.getTotal()).setRecords(rows);
    }

    // ==================== 状态计数 ====================

    @Override
    public Map<String, List<StatusCount>> counts() {
        Map<String, List<StatusCount>> result = new HashMap<>();
        result.put(TYPE_FOUND, foundItemMapper.selectMaps(new QueryWrapper<FoundItem>()
                        .select("status", "COUNT(*) AS cnt").groupBy("status")).stream()
                .map(this::toStatusCount).collect(Collectors.toList()));
        result.put(TYPE_LOST, lostItemMapper.selectMaps(new QueryWrapper<LostItem>()
                        .select("status", "COUNT(*) AS cnt").groupBy("status")).stream()
                .map(this::toStatusCount).collect(Collectors.toList()));
        return result;
    }

    private StatusCount toStatusCount(Map<String, Object> row) {
        Object status = row.get("status");
        Object count = row.get("cnt");
        return new StatusCount(status == null ? null : Integer.valueOf(String.valueOf(status)),
                count == null ? 0L : Long.valueOf(String.valueOf(count)));
    }

    // ==================== 详情预览 ====================

    @Override
    public ItemAuditDetailDTO detail(String type, Long id) {
        DictData dict = loadDictData();
        if (TYPE_LOST.equals(type)) {
            LostItem item = lostItemMapper.selectById(id);
            if (item == null) {
                throw new CustomException("404", "寻物信息不存在或已删除");
            }
            ItemAuditDetailDTO dto = new ItemAuditDetailDTO();
            fillLostBase(dto, item, dict, loadUsers(collectUserIds(
                    Collections.singletonList(item.getUserId()), Collections.singletonList(item.getAuditUserId()))));
            fillDetail(dto, item.getTitle(), item.getDescription(), item.getImages(), item.getAiFeatures(), null);
            return dto;
        }
        FoundItem item = foundItemMapper.selectById(id);
        if (item == null) {
            throw new CustomException("404", "招领信息不存在或已删除");
        }
        ItemAuditDetailDTO dto = new ItemAuditDetailDTO();
        fillFoundBase(dto, item, dict, loadUsers(collectUserIds(
                Collections.singletonList(item.getUserId()), Collections.singletonList(item.getAuditUserId()))));
        fillDetail(dto, item.getTitle(), item.getDescription(), item.getImages(), item.getAiFeatures(), item.getDepotItemId());
        if (item.getDepotItemId() != null) {
            DepotItem depotItem = depotItemMapper.selectById(item.getDepotItemId());
            if (depotItem != null) {
                dto.setDepotNo(depotItem.getDepotNo());
            }
        }
        return dto;
    }

    private void fillDetail(ItemAuditDetailDTO dto, String title, String description, String images, String aiFeatures, Long depotItemId) {
        dto.setDescription(description);
        dto.setImages(JsonUtils.parseStringList(images));
        dto.setAiFeatures(JsonUtils.parse(aiFeatures, VisionResult.class));
        dto.setDepotItemId(depotItemId);
        // 详情预览的命中词覆盖标题 + 描述（描述可能含但未通过发布的命中由人工判断，这里只做展示辅助）
        LinkedHashSet<String> merged = new LinkedHashSet<>(dto.getSensitiveHits() == null ? List.of() : dto.getSensitiveHits());
        merged.addAll(SensitiveWords.findAll(description));
        dto.setSensitiveHits(new ArrayList<>(merged));
    }

    // ==================== 审核动作 ====================

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void audit(String type, Long id, AuditActionRequest request, Long auditUserId) {
        if (auditUserId == null) {
            throw new CustomException("401", "请先登录");
        }
        String action = request.getAction() == null ? "" : request.getAction().trim();
        String reason = StringUtils.hasText(request.getReason()) ? request.getReason().trim() : null;
        if (!ACTION_PASS.equals(action) && !ACTION_REJECT.equals(action) && !ACTION_TAKEDOWN.equals(action)) {
            throw new CustomException("非法的审核动作：" + action);
        }
        if ((ACTION_REJECT.equals(action) || ACTION_TAKEDOWN.equals(action))
                && (reason == null || reason.length() < 2 || reason.length() > 200)) {
            throw new CustomException(ACTION_REJECT.equals(action) ? "驳回理由必填（2-200 字）" : "下架原因必填（2-200 字）");
        }

        if (TYPE_LOST.equals(type)) {
            auditLost(id, action, reason, auditUserId);
        } else {
            auditFound(id, action, reason, auditUserId);
        }
    }

    private void auditFound(Long id, String action, String reason, Long auditUserId) {
        FoundItem item = foundItemMapper.selectById(id);
        if (item == null) {
            throw new CustomException("404", "招领信息不存在或已删除");
        }
        switch (action) {
            case ACTION_PASS -> {
                requireStatus(item.getStatus(), ItemStatus.FOUND_AUDITING, "仅待审核信息可通过审核");
                conditionalUpdateFound(id, ItemStatus.FOUND_AUDITING,
                        u -> u.set(FoundItem::getStatus, ItemStatus.FOUND_OPEN)
                                .set(FoundItem::getAuditUserId, auditUserId)
                                .set(FoundItem::getAuditTime, LocalDateTime.now())
                                .set(FoundItem::getRejectReason, null)
                                .set(FoundItem::getCloseReason, null));
                notifyPublisher(item.getUserId(), "招领信息审核通过",
                        "您发布的招领信息「" + item.getTitle() + "」已审核通过，现已在招领大厅展示。",
                        TYPE_FOUND, item.getId());
                matchService.autoMatchAsync(item.getId(), TYPE_FOUND);
                log.info("审核通过招领：id={}，审核人={}", id, auditUserId);
            }
            case ACTION_REJECT -> {
                requireStatus(item.getStatus(), ItemStatus.FOUND_AUDITING, "仅待审核信息可驳回");
                conditionalUpdateFound(id, ItemStatus.FOUND_AUDITING,
                        u -> u.set(FoundItem::getStatus, ItemStatus.FOUND_CLOSED)
                                .set(FoundItem::getAuditUserId, auditUserId)
                                .set(FoundItem::getAuditTime, LocalDateTime.now())
                                .set(FoundItem::getRejectReason, reason)
                                .set(FoundItem::getCloseReason, null));
                notifyPublisher(item.getUserId(), "招领信息未通过审核",
                        "您发布的招领信息「" + item.getTitle() + "」未通过审核，已被关闭。驳回理由：" + reason
                                + "。可调整内容后重新提交。",
                        TYPE_FOUND, item.getId());
                log.info("驳回招领：id={}，审核人={}，理由：{}", id, auditUserId, reason);
            }
            default -> {
                if (item.getStatus() != ItemStatus.FOUND_OPEN && item.getStatus() != ItemStatus.FOUND_CLAIMING) {
                    throw new CustomException("仅招领中/待认领状态的信息可违规下架");
                }
                Set<Integer> allowed = Set.of(ItemStatus.FOUND_OPEN, ItemStatus.FOUND_CLAIMING);
                int rows = foundItemMapper.update(null, Wrappers.<FoundItem>lambdaUpdate()
                        .eq(FoundItem::getId, id)
                        .in(FoundItem::getStatus, allowed)
                        .set(FoundItem::getStatus, ItemStatus.FOUND_CLOSED)
                        .set(FoundItem::getCloseReason, reason)
                        .set(FoundItem::getAuditUserId, auditUserId)
                        .set(FoundItem::getAuditTime, LocalDateTime.now())
                        .set(FoundItem::getRejectReason, null)
                        .set(FoundItem::getUpdateTime, LocalDateTime.now()));
                if (rows == 0) {
                    throw new CustomException("该信息状态已变化，请刷新后重试");
                }
                notifyPublisher(item.getUserId(), "招领信息已下架",
                        "您发布的招领信息「" + item.getTitle() + "」因违规已被平台下架。原因：" + reason,
                        TYPE_FOUND, item.getId());
                log.info("违规下架招领：id={}，操作人={}，原因：{}", id, auditUserId, reason);
            }
        }
    }

    private void auditLost(Long id, String action, String reason, Long auditUserId) {
        LostItem item = lostItemMapper.selectById(id);
        if (item == null) {
            throw new CustomException("404", "寻物信息不存在或已删除");
        }
        switch (action) {
            case ACTION_PASS -> {
                requireStatus(item.getStatus(), ItemStatus.LOST_AUDITING, "仅待审核信息可通过审核");
                conditionalUpdateLost(id, ItemStatus.LOST_AUDITING,
                        u -> u.set(LostItem::getStatus, ItemStatus.LOST_SEARCHING)
                                .set(LostItem::getAuditUserId, auditUserId)
                                .set(LostItem::getAuditTime, LocalDateTime.now())
                                .set(LostItem::getRejectReason, null)
                                .set(LostItem::getCloseReason, null));
                notifyPublisher(item.getUserId(), "寻物启事审核通过",
                        "您发布的寻物启事「" + item.getTitle() + "」已审核通过，现已在寻物大厅展示。",
                        TYPE_LOST, item.getId());
                matchService.autoMatchAsync(item.getId(), TYPE_LOST);
                log.info("审核通过寻物：id={}，审核人={}", id, auditUserId);
            }
            case ACTION_REJECT -> {
                requireStatus(item.getStatus(), ItemStatus.LOST_AUDITING, "仅待审核信息可驳回");
                conditionalUpdateLost(id, ItemStatus.LOST_AUDITING,
                        u -> u.set(LostItem::getStatus, ItemStatus.LOST_CLOSED)
                                .set(LostItem::getAuditUserId, auditUserId)
                                .set(LostItem::getAuditTime, LocalDateTime.now())
                                .set(LostItem::getRejectReason, reason)
                                .set(LostItem::getCloseReason, null));
                notifyPublisher(item.getUserId(), "寻物启事未通过审核",
                        "您发布的寻物启事「" + item.getTitle() + "」未通过审核，已被关闭。驳回理由：" + reason
                                + "。可调整内容后重新提交。",
                        TYPE_LOST, item.getId());
                log.info("驳回寻物：id={}，审核人={}，理由：{}", id, auditUserId, reason);
            }
            default -> {
                requireStatus(item.getStatus(), ItemStatus.LOST_SEARCHING, "仅寻找中的信息可违规下架");
                conditionalUpdateLost(id, ItemStatus.LOST_SEARCHING,
                        u -> u.set(LostItem::getStatus, ItemStatus.LOST_CLOSED)
                                .set(LostItem::getCloseReason, reason)
                                .set(LostItem::getAuditUserId, auditUserId)
                                .set(LostItem::getAuditTime, LocalDateTime.now())
                                .set(LostItem::getRejectReason, null));
                notifyPublisher(item.getUserId(), "寻物启事已下架",
                        "您发布的寻物启事「" + item.getTitle() + "」因违规已被平台下架。原因：" + reason,
                        TYPE_LOST, item.getId());
                log.info("违规下架寻物：id={}，操作人={}，原因：{}", id, auditUserId, reason);
            }
        }
    }

    private void conditionalUpdateFound(Long id, int expectStatus, Consumer<LambdaUpdateWrapper<FoundItem>> setter) {
        LambdaUpdateWrapper<FoundItem> wrapper =
                Wrappers.<FoundItem>lambdaUpdate().eq(FoundItem::getId, id).eq(FoundItem::getStatus, expectStatus);
        setter.accept(wrapper);
        wrapper.set(FoundItem::getUpdateTime, LocalDateTime.now());
        if (foundItemMapper.update(null, wrapper) == 0) {
            throw new CustomException("该信息已被其他审核员处理，请刷新队列");
        }
    }

    private void conditionalUpdateLost(Long id, int expectStatus, Consumer<LambdaUpdateWrapper<LostItem>> setter) {
        LambdaUpdateWrapper<LostItem> wrapper =
                Wrappers.<LostItem>lambdaUpdate().eq(LostItem::getId, id).eq(LostItem::getStatus, expectStatus);
        setter.accept(wrapper);
        wrapper.set(LostItem::getUpdateTime, LocalDateTime.now());
        if (lostItemMapper.update(null, wrapper) == 0) {
            throw new CustomException("该信息已被其他审核员处理，请刷新队列");
        }
    }

    private void requireStatus(int actual, int expected, String message) {
        if (actual != expected) {
            throw new CustomException(message);
        }
    }

    private void notifyPublisher(Long userId, String title, String content, String bizType, Long bizId) {
        if (userId == null) {
            return;
        }
        notificationService.send(userId, NotifyType.AUDIT, title, content, bizType, bizId);
    }

    // ==================== 行组装与字典 ====================

    private ItemAuditDTO buildFoundRow(FoundItem item, DictData dict, Map<Long, User> users) {
        ItemAuditDTO dto = new ItemAuditDTO();
        fillFoundBase(dto, item, dict, users);
        return dto;
    }

    private ItemAuditDTO buildLostRow(LostItem item, DictData dict, Map<Long, User> users) {
        ItemAuditDTO dto = new ItemAuditDTO();
        fillLostBase(dto, item, dict, users);
        return dto;
    }

    private void fillFoundBase(ItemAuditDTO dto, FoundItem item, DictData dict, Map<Long, User> users) {
        fillCommon(dto, TYPE_FOUND, item.getId(), item.getTitle(), item.getCategoryId(), item.getLocationId(),
                item.getLocationDetail(), item.getStatus(), ItemStatus::foundLabel, item.getImages(),
                item.getCreateTime(), item.getViewCount(), item.getRejectReason(), item.getCloseReason(),
                item.getAuditUserId(), item.getAuditTime(), item.getUserId(), dict, users);
        dto.setSource(item.getSource());
        dto.setItemTime(item.getPickupTime());
    }

    private void fillLostBase(ItemAuditDTO dto, LostItem item, DictData dict, Map<Long, User> users) {
        fillCommon(dto, TYPE_LOST, item.getId(), item.getTitle(), item.getCategoryId(), item.getLocationId(),
                item.getLocationDetail(), item.getStatus(), ItemStatus::lostLabel, item.getImages(),
                item.getCreateTime(), item.getViewCount(), item.getRejectReason(), item.getCloseReason(),
                item.getAuditUserId(), item.getAuditTime(), item.getUserId(), dict, users);
        dto.setSource(null);
        dto.setItemTime(item.getLostTime());
    }

    private void fillCommon(ItemAuditDTO dto, String type, Long id, String title, Long categoryId, Long locationId,
                            String locationDetail, Integer status, IntFunction<String> statusLabel,
                            String images, LocalDateTime createTime, Integer viewCount, String rejectReason,
                            String closeReason, Long auditUserId, LocalDateTime auditTime, Long publisherId,
                            DictData dict, Map<Long, User> users) {
        dto.setType(type);
        dto.setId(id);
        dto.setTitle(title);
        dto.setCategoryId(categoryId);
        dto.setCategoryName(dict.categoryPaths().get(categoryId));
        dto.setLocationId(locationId);
        dto.setLocationName(locationId == null ? null : dict.locationPaths().get(locationId));
        dto.setLocationDetail(locationDetail);
        dto.setStatus(status);
        dto.setStatusLabel(status == null ? null : statusLabel.apply(status));
        dto.setSensitive(dict.sensitiveIds().contains(categoryId));
        List<String> imageList = JsonUtils.parseStringList(images);
        dto.setCoverImage(imageList.isEmpty() ? null : imageList.get(0));
        dto.setImageCount(imageList.size());
        dto.setCreateTime(createTime);
        dto.setViewCount(viewCount);
        dto.setRejectReason(rejectReason);
        dto.setCloseReason(closeReason);
        dto.setAuditUserId(auditUserId);
        dto.setAuditTime(auditTime);
        User auditor = auditUserId == null ? null : users.get(auditUserId);
        dto.setAuditUserName(auditor == null ? null : auditor.getNickname());
        dto.setSensitiveHits(SensitiveWords.findAll(title));
        User publisher = publisherId == null ? null : users.get(publisherId);
        if (publisher != null) {
            ItemAuditDTO.Publisher summary = new ItemAuditDTO.Publisher();
            summary.setUserId(publisher.getId());
            summary.setNickname(publisher.getNickname());
            summary.setAvatar(publisher.getAvatar());
            summary.setRole(publisher.getRole());
            dto.setPublisher(summary);
        }
    }

    private List<Long> collectUserIds(List<Long> publisherIds, List<Long> auditorIds) {
        Set<Long> ids = new LinkedHashSet<>();
        publisherIds.stream().filter(Objects::nonNull).forEach(ids::add);
        auditorIds.stream().filter(Objects::nonNull).forEach(ids::add);
        return new ArrayList<>(ids);
    }

    private Map<Long, User> loadUsers(List<Long> userIds) {
        if (userIds.isEmpty()) {
            return Collections.emptyMap();
        }
        return userMapper.selectBatchIds(userIds).stream()
                .collect(Collectors.toMap(User::getId, u -> u, (a, b) -> a));
    }

    /**
     * 分类/地点字典一次加载：全路径、证件卡类集合、父子展开（大类归并子类 / 校区归并建筑）
     */
    private DictData loadDictData() {
        List<Category> categories = categoryService.list();
        Map<Long, Category> categoryById = categories.stream()
                .collect(Collectors.toMap(Category::getId, c -> c, (a, b) -> a));
        Map<Long, String> categoryPaths = new HashMap<>();
        Set<Long> sensitiveIds = categories.stream()
                .filter(c -> c.getSensitive() != null && c.getSensitive() == 1)
                .map(Category::getId).collect(Collectors.toSet());
        Map<Long, List<Long>> categoryChildren = new HashMap<>();
        for (Category category : categories) {
            Category parent = category.getParentId() == null || category.getParentId() == 0
                    ? null : categoryById.get(category.getParentId());
            categoryPaths.put(category.getId(), parent == null ? category.getName()
                    : parent.getName() + "-" + category.getName());
            if (parent != null) {
                if (sensitiveIds.contains(parent.getId())) {
                    sensitiveIds.add(category.getId());
                }
                categoryChildren.computeIfAbsent(parent.getId(), k -> new ArrayList<>()).add(category.getId());
            }
        }

        List<Location> locations = locationService.list();
        Map<Long, Location> locationById = locations.stream()
                .collect(Collectors.toMap(Location::getId, l -> l, (a, b) -> a));
        Map<Long, String> locationPaths = new HashMap<>();
        Map<Long, List<Long>> locationChildren = new HashMap<>();
        for (Location location : locations) {
            Location parent = location.getParentId() == null || location.getParentId() == 0
                    ? null : locationById.get(location.getParentId());
            locationPaths.put(location.getId(), parent == null ? location.getName()
                    : parent.getName() + "/" + location.getName());
            if (parent != null) {
                locationChildren.computeIfAbsent(parent.getId(), k -> new ArrayList<>()).add(location.getId());
            }
        }
        return new DictData(categoryPaths, sensitiveIds, categoryChildren, locationPaths, locationChildren);
    }

    private LocalDateTime startOfDay(LocalDate date) {
        return date == null ? null : date.atStartOfDay();
    }

    private LocalDateTime endOfDay(LocalDate date) {
        return date == null ? null : date.atTime(LocalTime.MAX);
    }

    private record DictData(Map<Long, String> categoryPaths, Set<Long> sensitiveIds,
                            Map<Long, List<Long>> categoryChildren,
                            Map<Long, String> locationPaths, Map<Long, List<Long>> locationChildren) {

        /**
         * 分类筛选展开：大类归并全部子类与自身，子类精确匹配；无效 id 返回仅自身的集合
         */
        private Set<Long> expandCategory(Long categoryId) {
            if (categoryId == null) {
                return null;
            }
            Set<Long> ids = new HashSet<>();
            ids.add(categoryId);
            ids.addAll(categoryChildren.getOrDefault(categoryId, List.of()));
            return ids;
        }

        private Set<Long> expandLocation(Long locationId) {
            if (locationId == null) {
                return null;
            }
            Set<Long> ids = new HashSet<>();
            ids.add(locationId);
            ids.addAll(locationChildren.getOrDefault(locationId, List.of()));
            return ids;
        }
    }
}
