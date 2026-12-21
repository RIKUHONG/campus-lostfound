package com.lostfound.project.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.lostfound.project.common.ItemStatus;
import com.lostfound.project.dto.MatchCandidate;
import com.lostfound.project.entity.Category;
import com.lostfound.project.entity.FoundItem;
import com.lostfound.project.entity.Location;
import com.lostfound.project.entity.LostItem;
import com.lostfound.project.mapper.FoundItemMapper;
import com.lostfound.project.mapper.LostItemMapper;
import com.lostfound.project.service.CategoryService;
import com.lostfound.project.service.LocationService;
import com.lostfound.project.service.MatchRuleService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 匹配规则初筛实现（链路 B 第一步）
 * 条件全部下推 SQL（in/ge/le/eq/ne 走索引），仅在结果集上做粗排打分与截断；
 * 分类口径：同类或同 parent 兄弟子类（锚点挂大类时归并其全部子类）；
 * 时间口径：拾获时间介于丢失时间前 1 天 ~ 后 14 天；
 * 地点口径：同校区（地点根节点相同）为必要条件，同 location_id 记 3 分、同校区不同建筑记 1 分
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class MatchRuleServiceImpl implements MatchRuleService {

    /** 进入 AI 比对的最大候选数 */
    public static final int MAX_CANDIDATES = 8;
    /** 拾获时间最早可早于丢失时间的天数 */
    public static final int PICKUP_EARLIER_DAYS = 1;
    /** 拾获时间最晚可晚于丢失时间的天数 */
    public static final int PICKUP_LATER_DAYS = 14;

    private static final int SAME_LOCATION_SCORE = 3;
    private static final int CAMPUS_LOCATION_SCORE = 1;
    private static final Comparator<MatchCandidate> RANK_ORDER = Comparator
            .comparingInt(MatchCandidate::getRuleScore).reversed()
            .thenComparingLong(MatchCandidate::getTimeGapMinutes)
            .thenComparing(MatchRuleServiceImpl::candidateId, Comparator.reverseOrder());

    private final FoundItemMapper foundItemMapper;
    private final LostItemMapper lostItemMapper;
    private final CategoryService categoryService;
    private final LocationService locationService;

    @Override
    public List<MatchCandidate> findLostCandidates(FoundItem found) {
        if (found == null || found.getCategoryId() == null || found.getPickupTime() == null) {
            return List.of();
        }
        Set<Long> categoryIds = expandCategoryFamily(found.getCategoryId());
        Set<Long> locationIds = resolveCampusLocationIds(found.getLocationId());
        if (categoryIds.isEmpty() || locationIds.isEmpty()) {
            log.info("[Match] 初筛终止（招领 id={}）：分类或校区无法解析", found.getId());
            return List.of();
        }
        // pickup BETWEEN lost_time - 1天 AND lost_time + 14天 ⇔ lost_time BETWEEN pickup - 14天 AND pickup + 1天
        List<LostItem> items = lostItemMapper.selectList(Wrappers.<LostItem>lambdaQuery()
                .in(LostItem::getCategoryId, categoryIds)
                .in(LostItem::getLocationId, locationIds)
                .ge(LostItem::getLostTime, found.getPickupTime().minusDays(PICKUP_LATER_DAYS))
                .le(LostItem::getLostTime, found.getPickupTime().plusDays(PICKUP_EARLIER_DAYS))
                .eq(LostItem::getStatus, ItemStatus.LOST_SEARCHING)
                .ne(found.getUserId() != null, LostItem::getUserId, found.getUserId())
                .orderByDesc(LostItem::getId));
        return rank(items, LostItem::getLostTime, found.getPickupTime(), found.getLocationId());
    }

    @Override
    public List<MatchCandidate> findFoundCandidates(LostItem lost) {
        if (lost == null || lost.getCategoryId() == null || lost.getLostTime() == null) {
            return List.of();
        }
        Set<Long> categoryIds = expandCategoryFamily(lost.getCategoryId());
        Set<Long> locationIds = resolveCampusLocationIds(lost.getLocationId());
        if (categoryIds.isEmpty() || locationIds.isEmpty()) {
            log.info("[Match] 初筛终止（寻物 id={}）：分类或校区无法解析", lost.getId());
            return List.of();
        }
        // 招领侧允许招领中/待认领两种在架状态（已归还/已关闭/待审核一律不进候选池）
        List<FoundItem> items = foundItemMapper.selectList(Wrappers.<FoundItem>lambdaQuery()
                .in(FoundItem::getCategoryId, categoryIds)
                .in(FoundItem::getLocationId, locationIds)
                .ge(FoundItem::getPickupTime, lost.getLostTime().minusDays(PICKUP_EARLIER_DAYS))
                .le(FoundItem::getPickupTime, lost.getLostTime().plusDays(PICKUP_LATER_DAYS))
                .in(FoundItem::getStatus, ItemStatus.FOUND_OPEN, ItemStatus.FOUND_CLAIMING)
                .ne(lost.getUserId() != null, FoundItem::getUserId, lost.getUserId())
                .orderByDesc(FoundItem::getId));
        return rank(items, FoundItem::getPickupTime, lost.getLostTime(), lost.getLocationId());
    }

    /**
     * 粗排：地点分（同地点 3 / 同校区 1，校区条件已由查询保证）+ 时间邻近度（≤24h 得 3 分递减），
     * 按总分降序、时间间隔升序、id 降序取前 8 条
     */
    private <T> List<MatchCandidate> rank(List<T> items, Function<T, LocalDateTime> timeGetter,
                                          LocalDateTime anchorTime, Long anchorLocationId) {
        List<MatchCandidate> candidates = new ArrayList<>();
        for (T item : items) {
            LocalDateTime itemTime = timeGetter.apply(item);
            if (itemTime == null) {
                continue;
            }
            MatchCandidate candidate = new MatchCandidate();
            if (item instanceof FoundItem found) {
                candidate.setFoundItem(found);
            } else {
                candidate.setLostItem((LostItem) item);
            }
            boolean sameLocation = Objects.equals(anchorLocationId, locationIdOf(item));
            candidate.setSameLocation(sameLocation);
            candidate.setLocationScore(sameLocation ? SAME_LOCATION_SCORE : CAMPUS_LOCATION_SCORE);
            long gapMinutes = Math.abs(Duration.between(anchorTime, itemTime).toMinutes());
            candidate.setTimeGapMinutes(gapMinutes);
            candidate.setTimeScore(timeScore(gapMinutes));
            candidate.setRuleScore(candidate.getLocationScore() + candidate.getTimeScore());
            candidates.add(candidate);
        }
        candidates.sort(RANK_ORDER);
        List<MatchCandidate> top = candidates.size() > MAX_CANDIDATES
                ? candidates.subList(0, MAX_CANDIDATES) : candidates;
        log.info("[Match] 初筛命中 {} 条，粗排取前 {} 条进入 AI 比对", candidates.size(), top.size());
        return new ArrayList<>(top);
    }

    private int timeScore(long gapMinutes) {
        long hours = gapMinutes / 60;
        if (hours <= 24) {
            return 3;
        }
        if (hours <= 72) {
            return 2;
        }
        return hours <= 168 ? 1 : 0;
    }

    private Long locationIdOf(Object item) {
        return item instanceof FoundItem found ? found.getLocationId() : ((LostItem) item).getLocationId();
    }

    private static Long candidateId(MatchCandidate candidate) {
        return candidate.getFoundItem() != null ? candidate.getFoundItem().getId() : candidate.getLostItem().getId();
    }

    /**
     * 分类家族：自身 + 子类 +（子类锚点时）所属大类与兄弟子类，双向口径一致
     */
    private Set<Long> expandCategoryFamily(Long categoryId) {
        List<Category> categories = categoryService.list();
        Map<Long, Category> byId = categories.stream()
                .collect(Collectors.toMap(Category::getId, c -> c, (a, b) -> a));
        Category self = byId.get(categoryId);
        if (self == null) {
            return Set.of();
        }
        Map<Long, List<Long>> childrenOf = new HashMap<>();
        for (Category category : categories) {
            if (normalizeParent(category.getParentId()) != 0) {
                childrenOf.computeIfAbsent(normalizeParent(category.getParentId()), k -> new ArrayList<>())
                        .add(category.getId());
            }
        }
        Set<Long> ids = new LinkedHashSet<>();
        ids.add(categoryId);
        ids.addAll(childrenOf.getOrDefault(categoryId, List.of()));
        Long parentId = normalizeParent(self.getParentId());
        if (parentId != 0 && byId.containsKey(parentId)) {
            ids.add(parentId);
            ids.addAll(childrenOf.getOrDefault(parentId, List.of()));
        }
        return ids;
    }

    /**
     * 同校区地点集合：锚点地点向上找到校区根，取该校区下全部地点（含根自身）；
     * 地点缺失或不在字典中时返回空集合（校区必要条件无法满足）
     */
    private Set<Long> resolveCampusLocationIds(Long locationId) {
        if (locationId == null) {
            return Set.of();
        }
        List<Location> locations = locationService.list();
        Map<Long, Location> byId = locations.stream()
                .collect(Collectors.toMap(Location::getId, l -> l, (a, b) -> a));
        Location self = byId.get(locationId);
        if (self == null) {
            return Set.of();
        }
        Long rootId = locationId;
        Long parentId = normalizeParent(self.getParentId());
        while (parentId != 0 && byId.containsKey(parentId)) {
            rootId = parentId;
            parentId = normalizeParent(byId.get(parentId).getParentId());
        }
        Set<Long> ids = new LinkedHashSet<>();
        for (Location location : locations) {
            if (rootId.equals(location.getId()) || belongsToRoot(location, rootId, byId)) {
                ids.add(location.getId());
            }
        }
        return ids;
    }

    private boolean belongsToRoot(Location location, Long rootId, Map<Long, Location> byId) {
        Long parent = normalizeParent(location.getParentId());
        int guard = 0;
        while (parent != 0 && byId.containsKey(parent) && guard++ < 8) {
            if (rootId.equals(parent)) {
                return true;
            }
            parent = normalizeParent(byId.get(parent).getParentId());
        }
        return false;
    }

    private long normalizeParent(Long parentId) {
        return parentId == null ? 0L : parentId;
    }
}
