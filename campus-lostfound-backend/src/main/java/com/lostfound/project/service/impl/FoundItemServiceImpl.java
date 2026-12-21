package com.lostfound.project.service.impl;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.lostfound.project.common.ItemStatus;
import com.lostfound.project.dto.FoundItemDTO;
import com.lostfound.project.dto.FoundItemDetailDTO;
import com.lostfound.project.dto.FoundItemSaveRequest;
import com.lostfound.project.dto.ItemHallQuery;
import com.lostfound.project.dto.ItemHallPage;
import com.lostfound.project.dto.ItemMineQuery;
import com.lostfound.project.dto.ItemSaveResult;
import com.lostfound.project.dto.VisionResult;
import com.lostfound.project.entity.Category;
import com.lostfound.project.entity.DepotItem;
import com.lostfound.project.entity.FoundItem;
import com.lostfound.project.entity.Location;
import com.lostfound.project.entity.User;
import com.lostfound.project.exception.CustomException;
import com.lostfound.project.mapper.DepotItemMapper;
import com.lostfound.project.mapper.FoundItemMapper;
import com.lostfound.project.mapper.UserMapper;
import com.lostfound.project.service.CategoryService;
import com.lostfound.project.service.FoundItemService;
import com.lostfound.project.service.LocationService;
import com.lostfound.project.utils.JsonUtils;
import com.lostfound.project.utils.SensitiveUtils;
import com.lostfound.project.utils.SensitiveWords;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.Duration;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 拾获招领信息服务实现（发布中心 + 招领大厅）
 * 证件卡类脱敏只发生在 DTO 组装（数据库存原文）；编辑重新提交后状态回待审核并清空审核留痕
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class FoundItemServiceImpl extends ServiceImpl<FoundItemMapper, FoundItem> implements FoundItemService {

    private static final String SENSITIVE_TIP = "证件信息将脱敏展示，请失主到失物招领处核验";
    private static final int MAX_IMAGES = 9;
    private static final int IMAGE_URL_MAX = 500;
    private static final String SOURCE_USER = "user";
    /** 相似推荐：取条数 / 时间窗口（天）/ 粗排候选上限 */
    private static final int SIMILAR_LIMIT = 6;
    private static final int SIMILAR_WINDOW_DAYS = 14;
    private static final int SIMILAR_CANDIDATE_LIMIT = 24;

    private final CategoryService categoryService;
    private final LocationService locationService;
    private final UserMapper userMapper;
    private final DepotItemMapper depotItemMapper;

    @Override
    public ItemSaveResult create(FoundItemSaveRequest request, Long userId) {
        requireLogin(userId);
        List<String> images = validate(request);
        boolean sensitive = categoryService.isSensitive(request.getCategoryId());

        FoundItem item = new FoundItem();
        applyRequest(item, request, images);
        item.setUserId(userId);
        item.setSource(SOURCE_USER);
        item.setStatus(ItemStatus.FOUND_AUDITING);
        item.setViewCount(0);
        item.setDeleted(0);
        this.save(item);
        log.info("发布招领：id={}，user={}，category={}，sensitive={}", item.getId(), userId, item.getCategoryId(), sensitive);
        return buildResult(item.getId(), sensitive);
    }

    @Override
    public ItemSaveResult resubmit(Long id, FoundItemSaveRequest request, Long userId) {
        FoundItem item = requireOwnedItem(id, userId);
        if (item.getStatus() == ItemStatus.FOUND_CLAIMING) {
            throw new CustomException("该信息已有验证通过的认领申请，处于待认领状态，不能编辑");
        }
        if (item.getStatus() == ItemStatus.FOUND_RETURNED) {
            throw new CustomException("已归还的信息不能编辑");
        }
        List<String> images = validate(request);
        boolean sensitive = categoryService.isSensitive(request.getCategoryId());
        applyRequest(item, request, images);
        // 重新提交：状态回待审核，清空上一次审核留痕（显式置空，不走 updateById 的非空忽略策略）
        this.update(Wrappers.<FoundItem>lambdaUpdate()
                .eq(FoundItem::getId, item.getId())
                .set(FoundItem::getTitle, item.getTitle())
                .set(FoundItem::getCategoryId, item.getCategoryId())
                .set(FoundItem::getImages, item.getImages())
                .set(FoundItem::getAiFeatures, item.getAiFeatures())
                .set(FoundItem::getDescription, item.getDescription())
                .set(FoundItem::getPickupTime, item.getPickupTime())
                .set(FoundItem::getLocationId, item.getLocationId())
                .set(FoundItem::getLocationDetail, item.getLocationDetail())
                .set(FoundItem::getStatus, ItemStatus.FOUND_AUDITING)
                .set(FoundItem::getAuditUserId, null)
                .set(FoundItem::getAuditTime, null)
                .set(FoundItem::getRejectReason, null)
                .set(FoundItem::getCloseReason, null)
                .set(FoundItem::getUpdateTime, LocalDateTime.now()));
        log.info("重新提交招领：id={}，user={}，sensitive={}", item.getId(), userId, sensitive);
        return buildResult(item.getId(), sensitive);
    }

    @Override
    public Page<FoundItemDTO> mine(ItemMineQuery query, Long userId) {
        requireLogin(userId);
        int pageNum = query.getPageNum() == null || query.getPageNum() < 1 ? 1 : query.getPageNum();
        int pageSize = query.getPageSize() == null || query.getPageSize() < 1 ? 10 : Math.min(query.getPageSize(), 50);
        Page<FoundItem> page = this.page(new Page<>(pageNum, pageSize),
                Wrappers.<FoundItem>lambdaQuery()
                        .eq(FoundItem::getUserId, userId)
                        .eq(query.getStatus() != null, FoundItem::getStatus, query.getStatus())
                        .orderByDesc(FoundItem::getId));

        CategoryData categories = loadCategoryData();
        Map<Long, String> locationPaths = loadLocationData().paths();
        List<FoundItemDTO> rows = page.getRecords().stream()
                .map(item -> {
                    FoundItemDTO dto = new FoundItemDTO();
                    fillBase(dto, item, categories, locationPaths, false);
                    return dto;
                })
                .collect(Collectors.toList());
        Page<FoundItemDTO> result = new Page<>(page.getCurrent(), page.getSize(), page.getTotal());
        result.setRecords(rows);
        return result;
    }

    @Override
    public Page<FoundItemDTO> hallPage(ItemHallQuery query) {
        int pageNum = query.getPageNum() == null || query.getPageNum() < 1 ? 1 : query.getPageNum();
        int pageSize = query.getPageSize() == null || query.getPageSize() < 1 ? 12 : Math.min(query.getPageSize(), 60);
        String keyword = StringUtils.hasText(query.getKeyword()) ? query.getKeyword().trim() : null;
        TimeRange range = resolveRange(query);
        boolean hot = "hot".equalsIgnoreCase(query.getSort());

        CategoryData categories = loadCategoryData();
        LocationData locations = loadLocationData();
        QueryWrapper<FoundItem> filters = new QueryWrapper<>();
        filters.lambda()
                        .in(FoundItem::getStatus, List.of(ItemStatus.FOUND_OPEN, ItemStatus.FOUND_CLAIMING))
                        .in(query.getLocationId() != null, FoundItem::getLocationId, locations.expand(query.getLocationId()))
                        .ge(range.begin() != null, FoundItem::getPickupTime, range.begin())
                        .le(range.end() != null, FoundItem::getPickupTime, range.end())
                        .and(keyword != null, w -> w.like(FoundItem::getTitle, keyword)
                                .or().like(FoundItem::getDescription, keyword)
                                .or().like(FoundItem::getAiFeatures, keyword));
        // 与列表共用公开状态及搜索条件，统计不限制当前分类。
        List<Map<String, Object>> counts = this.listMaps(filters.clone()
                .select("category_id", "COUNT(*) AS item_count").groupBy("category_id"));
        Page<FoundItem> page = this.page(new Page<>(pageNum, pageSize), filters.lambda()
                        .in(query.getCategoryId() != null, FoundItem::getCategoryId, categories.expand(query.getCategoryId()))
                        .orderByDesc(hot, FoundItem::getViewCount)
                        .orderByDesc(FoundItem::getCreateTime)
                        .orderByDesc(FoundItem::getId));

        List<FoundItemDTO> rows = page.getRecords().stream()
                .map(item -> {
                    FoundItemDTO dto = new FoundItemDTO();
                    // 大厅对全部访客无差别脱敏（证件类原文仅失物招领处核验可见）
                    fillBase(dto, item, categories, locations.paths(), true);
                    dto.setSummary(buildSummary(item.getDescription(), Boolean.TRUE.equals(dto.getSensitive())));
                    dto.setSource(item.getSource());
                    return dto;
                })
                .collect(Collectors.toList());
        return new ItemHallPage<>(page, rows, counts);
    }

    @Override
    public FoundItemDetailDTO detail(Long id, Long currentUserId, boolean adminView, boolean trackView) {
        FoundItem item = this.getById(id);
        if (item == null) {
            throw new CustomException("404", "招领信息不存在或已删除");
        }
        boolean owner = item.getUserId().equals(currentUserId);
        if (item.getStatus() == ItemStatus.FOUND_AUDITING && !owner && !adminView) {
            throw new CustomException("403", "该信息正在审核中，暂不可见");
        }
        if (trackView) {
            // 原子自增，避免并发覆盖
            this.update(Wrappers.<FoundItem>lambdaUpdate()
                    .eq(FoundItem::getId, id)
                    .setSql("view_count = view_count + 1"));
            item.setViewCount(item.getViewCount() == null ? 1 : item.getViewCount() + 1);
        }

        FoundItemDetailDTO dto = new FoundItemDetailDTO();
        CategoryData categories = loadCategoryData();
        LocationData locations = loadLocationData();
        // 证件卡类脱敏只对非本人访客生效（owner/adminView 见原文：本人编辑回填与后台审核都需要原文）
        boolean maskSensitive = categories.sensitiveIds().contains(item.getCategoryId()) && !owner && !adminView;
        fillBase(dto, item, categories, locations.paths(), maskSensitive);
        dto.setDescription(maskSensitive ? SensitiveUtils.CREDENTIAL_PUBLIC_DESCRIPTION : item.getDescription());
        dto.setImages(SensitiveUtils.imagesForDisplay(JsonUtils.parseStringList(item.getImages()),
                Boolean.TRUE.equals(dto.getSensitive()), owner || adminView));
        // OCR 特征可能复述卡面身份信息，与原图采用相同的公开可见性。
        dto.setAiFeatures(maskSensitive ? null : JsonUtils.parse(item.getAiFeatures(), VisionResult.class));
        dto.setSource(item.getSource());
        dto.setSimilarItems(similarItems(item, categories, locations));
        dto.setDepot(loadDepotInfo(item));
        User publisher = userMapper.selectById(item.getUserId());
        if (publisher != null) {
            FoundItemDetailDTO.Publisher summary = new FoundItemDetailDTO.Publisher();
            summary.setUserId(publisher.getId());
            summary.setNickname(publisher.getNickname());
            summary.setAvatar(publisher.getAvatar());
            dto.setPublisher(summary);
        }
        return dto;
    }

    @Override
    public void close(Long id, String reason, Long userId) {
        FoundItem item = requireOwnedItem(id, userId);
        if (item.getStatus() == ItemStatus.FOUND_RETURNED) {
            throw new CustomException("已归还的信息无需关闭");
        }
        if (item.getStatus() == ItemStatus.FOUND_CLOSED) {
            throw new CustomException("信息已关闭，无需重复操作");
        }
        this.update(Wrappers.<FoundItem>lambdaUpdate()
                .eq(FoundItem::getId, item.getId())
                .set(FoundItem::getStatus, ItemStatus.FOUND_CLOSED)
                .set(FoundItem::getCloseReason, reason.trim())
                .set(FoundItem::getUpdateTime, LocalDateTime.now()));
        log.info("主动关闭招领：id={}，user={}，原因：{}", item.getId(), userId, reason.trim());
    }

    // ==================== 相似推荐与代管台账（详情页组装） ====================

    /**
     * 相似物品推荐：同类别（含同大类兄弟子类，与匹配引擎初筛口径一致）、招领中、
     * 拾获时间 ±14 天，同校区优先、时间越近越靠前，取 6 条；证件卡类标题脱敏
     */
    private List<FoundItemDTO> similarItems(FoundItem current, CategoryData categories, LocationData locations) {
        Set<Long> categoryIds = categories.expandSiblings(current.getCategoryId());
        if (categoryIds == null || categoryIds.isEmpty()) {
            return List.of();
        }
        LocalDateTime anchor = current.getPickupTime() != null ? current.getPickupTime() : current.getCreateTime();
        if (anchor == null) {
            return List.of();
        }
        List<FoundItem> candidates = this.list(Wrappers.<FoundItem>lambdaQuery()
                .in(FoundItem::getCategoryId, categoryIds)
                .eq(FoundItem::getStatus, ItemStatus.FOUND_OPEN)
                .ne(FoundItem::getId, current.getId())
                .between(FoundItem::getPickupTime,
                        anchor.minusDays(SIMILAR_WINDOW_DAYS), anchor.plusDays(SIMILAR_WINDOW_DAYS))
                .orderByDesc(FoundItem::getId)
                .last("LIMIT " + SIMILAR_CANDIDATE_LIMIT));
        if (candidates.isEmpty()) {
            return List.of();
        }
        Long campusId = locations.parentOf().get(current.getLocationId());
        candidates.sort(Comparator
                .comparing((FoundItem candidate) -> sameCampus(candidate, campusId, locations) ? 0 : 1)
                .thenComparing(candidate -> timeGapHours(candidate.getPickupTime(), anchor))
                .thenComparing(FoundItem::getId, Comparator.reverseOrder()));
        return candidates.stream()
                .limit(SIMILAR_LIMIT)
                .map(candidate -> {
                    FoundItemDTO dto = new FoundItemDTO();
                    fillBase(dto, candidate, categories, locations.paths(), true);
                    dto.setSummary(buildSummary(candidate.getDescription(), Boolean.TRUE.equals(dto.getSensitive())));
                    dto.setSource(candidate.getSource());
                    return dto;
                })
                .collect(Collectors.toList());
    }

    /** 同校区判断：双方地点父节点（校区）一致视为同校区 */
    private boolean sameCampus(FoundItem candidate, Long campusId, LocationData locations) {
        return campusId != null && campusId.equals(locations.parentOf().get(candidate.getLocationId()));
    }

    private long timeGapHours(LocalDateTime time, LocalDateTime anchor) {
        return time == null ? Long.MAX_VALUE : Math.abs(Duration.between(anchor, time).toHours());
    }

    /**
     * 招领处代管台账信息：台账编号可见，保管位置脱敏（A柜-03格 → A柜-***）
     */
    private FoundItemDetailDTO.DepotInfo loadDepotInfo(FoundItem item) {
        if (item.getDepotItemId() == null) {
            return null;
        }
        DepotItem depot = depotItemMapper.selectById(item.getDepotItemId());
        if (depot == null) {
            return null;
        }
        FoundItemDetailDTO.DepotInfo info = new FoundItemDetailDTO.DepotInfo();
        info.setDepotNo(depot.getDepotNo());
        info.setStorageLocation(maskStorageLocation(depot.getStorageLocation()));
        return info;
    }

    /** 保管位置脱敏：保留分隔符前的区域/柜名，格位统一打码 */
    private String maskStorageLocation(String storageLocation) {
        if (!StringUtils.hasText(storageLocation)) {
            return null;
        }
        String value = storageLocation.trim();
        int split = value.indexOf('-');
        if (split < 0) {
            return value.length() <= 2 ? value + "***" : value.substring(0, 2) + "****";
        }
        return value.substring(0, split + 1) + "***";
    }

    // ==================== 校验与组装 ====================

    /**
     * 发布/编辑统一校验：敏感词、分类与地点有效性、时间、图片，返回清洗后的图片列表
     */
    private List<String> validate(FoundItemSaveRequest request) {
        String hitWord = SensitiveWords.findFirst(request.getTitle(), request.getDescription());
        if (hitWord != null) {
            throw new CustomException("内容包含违禁词「" + hitWord + "」，请修改后提交");
        }
        checkCategory(request.getCategoryId());
        checkLocation(request.getLocationId());
        if (request.getPickupTime() != null && request.getPickupTime().isAfter(LocalDateTime.now().plusMinutes(5))) {
            throw new CustomException("拾获时间不能晚于当前时间");
        }
        return cleanImages(request.getImages());
    }

    private void checkCategory(Long categoryId) {
        Category category = categoryService.getById(categoryId);
        if (category == null || category.getStatus() == null || category.getStatus() != 1) {
            throw new CustomException("所选分类不存在或已停用，请重新选择");
        }
    }

    private void checkLocation(Long locationId) {
        Location location = locationService.getById(locationId);
        if (location == null || location.getStatus() == null || location.getStatus() != 1) {
            throw new CustomException("所选地点不存在或已停用，请重新选择");
        }
    }

    private List<String> cleanImages(List<String> images) {
        if (images == null || images.isEmpty()) {
            return List.of();
        }
        List<String> cleaned = images.stream()
                .filter(StringUtils::hasText)
                .map(String::trim)
                .distinct()
                .collect(Collectors.toList());
        if (cleaned.size() > MAX_IMAGES) {
            throw new CustomException("最多上传 " + MAX_IMAGES + " 张照片");
        }
        if (cleaned.stream().anyMatch(url -> url.length() > IMAGE_URL_MAX)) {
            throw new CustomException("存在无效的图片地址");
        }
        return cleaned;
    }

    private void applyRequest(FoundItem item, FoundItemSaveRequest request, List<String> images) {
        item.setTitle(request.getTitle().trim());
        item.setCategoryId(request.getCategoryId());
        item.setImages(JsonUtils.toJson(images));
        item.setAiFeatures(request.getAiFeatures() == null ? null : JsonUtils.toJson(request.getAiFeatures()));
        item.setDescription(request.getDescription().trim());
        item.setPickupTime(request.getPickupTime());
        item.setLocationId(request.getLocationId());
        item.setLocationDetail(StringUtils.hasText(request.getLocationDetail()) ? request.getLocationDetail().trim() : null);
    }

    private void fillBase(FoundItemDTO dto, FoundItem item, CategoryData categories, Map<Long, String> locationPaths,
                          boolean protectSensitive) {
        boolean sensitive = categories.sensitiveIds().contains(item.getCategoryId());
        boolean maskSensitive = protectSensitive && sensitive;
        List<String> images = SensitiveUtils.imagesForDisplay(JsonUtils.parseStringList(item.getImages()),
                sensitive, !protectSensitive);
        dto.setId(item.getId());
        dto.setTitle(maskSensitive ? SensitiveUtils.publicCredentialTitle(categories.paths().get(item.getCategoryId()), false)
                : item.getTitle());
        dto.setCoverImage(images.isEmpty() ? null : images.get(0));
        dto.setImageCount(images.size());
        dto.setCategoryId(item.getCategoryId());
        dto.setCategoryName(categories.paths().get(item.getCategoryId()));
        dto.setLocationId(item.getLocationId());
        dto.setLocationName(item.getLocationId() == null ? null : locationPaths.get(item.getLocationId()));
        dto.setLocationDetail(maskSensitive ? SensitiveUtils.maskText(item.getLocationDetail()) : item.getLocationDetail());
        dto.setStatus(item.getStatus());
        dto.setStatusLabel(ItemStatus.foundLabel(item.getStatus()));
        dto.setSensitive(sensitive);
        dto.setPickupTime(item.getPickupTime());
        dto.setViewCount(item.getViewCount());
        dto.setRejectReason(item.getRejectReason());
        dto.setCloseReason(item.getCloseReason());
        dto.setCreateTime(item.getCreateTime());
        dto.setUpdateTime(item.getUpdateTime());
    }

    private ItemSaveResult buildResult(Long id, boolean sensitive) {
        return ItemSaveResult.builder()
                .id(id)
                .status(ItemStatus.FOUND_AUDITING)
                .statusLabel(ItemStatus.foundLabel(ItemStatus.FOUND_AUDITING))
                .sensitive(sensitive)
                .sensitiveTip(sensitive ? SENSITIVE_TIP : null)
                .build();
    }

    /** 大厅卡片描述摘要：仅证件卡类脱敏后截断（普通物品保留原文） */
    private String buildSummary(String description, boolean sensitive) {
        if (sensitive) {
            return SensitiveUtils.CREDENTIAL_PUBLIC_DESCRIPTION;
        }
        if (!StringUtils.hasText(description)) {
            return null;
        }
        String text = description.trim();
        return text.length() > 90 ? text.substring(0, 90) + "…" : text;
    }

    /**
     * 大厅时间段解析：自定义日期优先，其次近 N 天；作用于拾获时间
     * （拾获者隔天再发布属常态，按信息发布时间筛选会漏掉较早拾获的目标物品）
     */
    private TimeRange resolveRange(ItemHallQuery query) {
        if (query.getBeginDate() != null || query.getEndDate() != null) {
            return new TimeRange(
                    query.getBeginDate() == null ? null : query.getBeginDate().atStartOfDay(),
                    query.getEndDate() == null ? null : query.getEndDate().atTime(LocalTime.MAX));
        }
        if (query.getDays() != null && query.getDays() > 0) {
            return new TimeRange(LocalDateTime.now().minusDays(query.getDays()), null);
        }
        return new TimeRange(null, null);
    }

    private record TimeRange(LocalDateTime begin, LocalDateTime end) {
    }

    private FoundItem requireOwnedItem(Long id, Long userId) {
        requireLogin(userId);
        FoundItem item = this.getById(id);
        if (item == null) {
            throw new CustomException("404", "招领信息不存在或已删除");
        }
        if (!item.getUserId().equals(userId)) {
            throw new CustomException("403", "只能操作自己发布的信息");
        }
        return item;
    }

    private void requireLogin(Long userId) {
        if (userId == null) {
            throw new CustomException("401", "请先登录");
        }
    }

    /**
     * 分类字典一次加载：全路径 + 证件卡类 ID 集合（子类继承大类 sensitive 标记）+ 父子展开
     */
    private CategoryData loadCategoryData() {
        List<Category> all = categoryService.list();
        Map<Long, Category> byId = all.stream()
                .collect(Collectors.toMap(Category::getId, c -> c, (a, b) -> a));
        Map<Long, String> paths = new HashMap<>();
        Map<Long, List<Long>> children = new HashMap<>();
        Map<Long, Long> parentOf = new HashMap<>();
        Set<Long> sensitiveIds = all.stream()
                .filter(c -> c.getSensitive() != null && c.getSensitive() == 1)
                .map(Category::getId)
                .collect(Collectors.toSet());
        for (Category category : all) {
            Category parent = category.getParentId() == null || category.getParentId() == 0
                    ? null : byId.get(category.getParentId());
            if (parent == null) {
                paths.put(category.getId(), category.getName());
            } else {
                paths.put(category.getId(), parent.getName() + "-" + category.getName());
                children.computeIfAbsent(parent.getId(), k -> new ArrayList<>()).add(category.getId());
                parentOf.put(category.getId(), parent.getId());
                if (sensitiveIds.contains(parent.getId())) {
                    sensitiveIds.add(category.getId());
                }
            }
        }
        return new CategoryData(paths, sensitiveIds, children, parentOf);
    }

    /**
     * 地点字典一次加载：全路径（两级"校区/建筑"，与 LocationService.buildFullPath 口径一致）+ 父子展开
     */
    private LocationData loadLocationData() {
        List<Location> all = locationService.list();
        Map<Long, Location> byId = all.stream()
                .collect(Collectors.toMap(Location::getId, l -> l, (a, b) -> a));
        Map<Long, String> paths = new HashMap<>();
        Map<Long, List<Long>> children = new HashMap<>();
        Map<Long, Long> parentOf = new HashMap<>();
        for (Location location : all) {
            Location parent = location.getParentId() == null || location.getParentId() == 0
                    ? null : byId.get(location.getParentId());
            if (parent == null) {
                paths.put(location.getId(), location.getName());
            } else {
                paths.put(location.getId(), parent.getName() + "/" + location.getName());
                children.computeIfAbsent(parent.getId(), k -> new ArrayList<>()).add(location.getId());
                parentOf.put(location.getId(), parent.getId());
            }
        }
        return new LocationData(paths, children, parentOf);
    }

    private record CategoryData(Map<Long, String> paths, Set<Long> sensitiveIds, Map<Long, List<Long>> children,
                                Map<Long, Long> parentOf) {

        /** 分类筛选展开：大类归并全部子类与自身，子类精确匹配 */
        private Set<Long> expand(Long categoryId) {
            if (categoryId == null) {
                return null;
            }
            Set<Long> ids = new HashSet<>();
            ids.add(categoryId);
            ids.addAll(children.getOrDefault(categoryId, List.of()));
            return ids;
        }

        /** 相似推荐展开：子类归并同大类下全部兄弟子类（大类自身直接展开） */
        private Set<Long> expandSiblings(Long categoryId) {
            Long parentId = categoryId == null ? null : parentOf.get(categoryId);
            return parentId == null ? expand(categoryId) : expand(parentId);
        }
    }

    private record LocationData(Map<Long, String> paths, Map<Long, List<Long>> children, Map<Long, Long> parentOf) {

        /** 地点筛选展开：校区归并其下全部建筑/区域 */
        private Set<Long> expand(Long locationId) {
            if (locationId == null) {
                return null;
            }
            Set<Long> ids = new HashSet<>();
            ids.add(locationId);
            ids.addAll(children.getOrDefault(locationId, List.of()));
            return ids;
        }
    }
}
