package com.lostfound.project.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.fasterxml.jackson.databind.JsonNode;
import com.lostfound.project.common.ItemStatus;
import com.lostfound.project.config.BochaProperties;
import com.lostfound.project.dto.AssistantCard;
import com.lostfound.project.dto.AssistantRetrievalResult;
import com.lostfound.project.entity.Category;
import com.lostfound.project.entity.FoundItem;
import com.lostfound.project.entity.Guide;
import com.lostfound.project.entity.Location;
import com.lostfound.project.entity.LostItem;
import com.lostfound.project.mapper.FoundItemMapper;
import com.lostfound.project.mapper.GuideMapper;
import com.lostfound.project.mapper.LostItemMapper;
import com.lostfound.project.service.AssistantRetrievalService;
import com.lostfound.project.service.CategoryService;
import com.lostfound.project.service.LocationService;
import com.lostfound.project.utils.SensitiveUtils;
import lombok.extern.slf4j.Slf4j;
import org.jsoup.Jsoup;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;

import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * 寻物助手检索实现（链路 C 第一步）
 * 关键词抽取：先分类/地点字典名词精确匹配，再按停用词切分取 2-4 个高频实词（长词补首尾二字提升召回）；
 * found_item(status∈{1,2}) 与 lost_item(status=1) 标题/描述/特征/地点补充 LIKE 各取前 5 条，
 * guide 按 question/answer LIKE 取前 5 条；证件卡类标题与摘要脱敏；
 * 站内三类全部未命中且命中常识类触发词时调 Bocha 联网补充（30s 超时，失败降级为空不影响回答）
 */
@Slf4j
@Service
public class AssistantRetrievalServiceImpl implements AssistantRetrievalService {

    private static final int ITEM_LIMIT = 5;
    private static final int GUIDE_LIMIT = 5;
    private static final int MAX_GENERIC_KEYWORDS = 4;
    private static final int MAX_DICT_NOUNS = 6;
    private static final int MAX_LIKE_PATTERNS = 12;
    private static final int SUMMARY_LIMIT = 60;
    private static final int WEB_SNIPPET_LIMIT = 200;
    private static final DateTimeFormatter TIME_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    /** 停用词（长词优先参与切分，避免"有没有"被"有"截断）；领域实词（认领/挂失/招领等）保留参与检索 */
    private static final List<String> STOPWORDS = List.of(
            "有没有", "是不是", "怎么样", "怎么办", "怎么弄", "请问一下", "为什么", "什么样",
            "请问", "谢谢", "麻烦", "帮我", "我要", "我想", "一下", "没有", "什么", "怎么", "如何", "为何",
            "哪里", "哪个", "哪些", "最近", "现在", "今天", "昨天", "前天", "时候", "这里", "那里", "还是",
            "以及", "然后", "可以", "应该", "可能", "捡到", "捡了", "拾到", "拾获", "丢失", "丢了",
            "找到", "找回", "寻找", "一个", "这个", "那个", "本人",
            "的", "了", "吗", "呢", "吧", "啊", "呀", "哦", "嗯", "嘛", "在", "是", "有", "没", "和", "与",
            "及", "跟", "被", "把", "给", "对", "去", "来", "过", "人", "个", "我", "你", "他", "她", "它",
            "们", "上", "下", "里", "中", "还", "也", "就", "都", "会", "要", "能", "找", "帮", "谁");

    private static final Pattern STOPWORD_SPLIT = Pattern.compile(
            "[^\\u4e00-\\u9fa5A-Za-z0-9]+|" + STOPWORDS.stream()
                    .sorted(Comparator.comparingInt(String::length).reversed())
                    .map(Pattern::quote)
                    .collect(Collectors.joining("|")));

    /** 常识类问题触发词：站内语料全部未命中时才可能触发 Bocha 联网 */
    private static final List<String> COMMON_SENSE_TRIGGERS = List.of(
            "补办", "挂失", "冻结", "报案", "报警", "派出所", "怎么办", "怎么弄", "怎么办理", "如何处理",
            "如何补办", "流程", "手续", "政策", "规定", "客服", "联系方式", "电话多少");

    private static final Pattern HAN_TOKEN = Pattern.compile("^[\\u4e00-\\u9fa5]{2,12}$");
    private static final Pattern ALNUM_TOKEN = Pattern.compile("^[A-Za-z0-9\\- ]{2,20}$");

    private static final Map<String, String> GUIDE_CATEGORY_LABELS = Map.of(
            "publish", "发布", "claim", "认领", "credential", "证件类",
            "overdue", "逾期处理", "material", "认领材料", "other", "其他");

    private final FoundItemMapper foundItemMapper;
    private final LostItemMapper lostItemMapper;
    private final GuideMapper guideMapper;
    private final CategoryService categoryService;
    private final LocationService locationService;
    private final BochaProperties bochaProperties;
    private final RestTemplate restTemplate;

    public AssistantRetrievalServiceImpl(FoundItemMapper foundItemMapper, LostItemMapper lostItemMapper,
                                         GuideMapper guideMapper, CategoryService categoryService,
                                         LocationService locationService, BochaProperties bochaProperties) {
        this.foundItemMapper = foundItemMapper;
        this.lostItemMapper = lostItemMapper;
        this.guideMapper = guideMapper;
        this.categoryService = categoryService;
        this.locationService = locationService;
        this.bochaProperties = bochaProperties;
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(5_000);
        factory.setReadTimeout(bochaProperties.getTimeoutMs() != null ? bochaProperties.getTimeoutMs() : 30_000);
        this.restTemplate = new RestTemplate(factory);
    }

    @Override
    public AssistantRetrievalResult retrieve(String message) {
        String text = message == null ? "" : message.trim();

        DictionaryData dictionary = loadDictionary();
        List<String> dictNouns = matchDictionaryNouns(text, dictionary);
        List<String> generic = extractGenericKeywords(text, dictNouns);
        List<String> keywords = mergeKeywords(dictNouns, generic);
        List<String> patterns = buildLikePatterns(dictNouns, generic);
        log.debug("[Assistant] 关键词抽取：字典名词={}，实词={}，LIKE 模式={}", dictNouns, generic, patterns);

        List<AssistantCard> cards = new ArrayList<>();
        List<String> foundLines = new ArrayList<>();
        List<String> lostLines = new ArrayList<>();
        List<String> guideLines = new ArrayList<>();
        int no = 1;

        for (FoundItem item : searchFound(patterns)) {
            boolean sensitive = dictionary.sensitiveCategoryIds().contains(item.getCategoryId());
            String time = item.getPickupTime() == null ? null : item.getPickupTime().format(TIME_FORMATTER);
            String location = buildLocation(item.getLocationId(), item.getLocationDetail());
            String summary = summarize(item.getDescription(), sensitive);
            AssistantCard.Item cardItem = new AssistantCard.Item(item.getId(), no,
                    mask(item.getTitle(), sensitive), categoryPath(item.getCategoryId()), location, time,
                    item.getStatus(), ItemStatus.foundLabel(item.getStatus()), item.getSource(), summary);
            cards.add(AssistantCard.found(cardItem));
            foundLines.add("#" + no + " " + promptLine(cardItem, "拾获时间"));
            no++;
        }
        for (LostItem item : searchLost(patterns)) {
            boolean sensitive = dictionary.sensitiveCategoryIds().contains(item.getCategoryId());
            String time = item.getLostTime() == null ? null : item.getLostTime().format(TIME_FORMATTER);
            String location = buildLocation(item.getLocationId(), item.getLocationDetail());
            String summary = summarize(item.getDescription(), sensitive);
            AssistantCard.Item cardItem = new AssistantCard.Item(item.getId(), no,
                    mask(item.getTitle(), sensitive), categoryPath(item.getCategoryId()), location, time,
                    item.getStatus(), ItemStatus.lostLabel(item.getStatus()), null, summary);
            cards.add(AssistantCard.lost(cardItem));
            lostLines.add("#" + no + " " + promptLine(cardItem, "丢失时间"));
            no++;
        }
        for (Guide guide : searchGuides(patterns)) {
            String answer = plainText(guide.getAnswer());
            AssistantCard.Item cardItem = new AssistantCard.Item(guide.getId(), no, guide.getQuestion(),
                    GUIDE_CATEGORY_LABELS.getOrDefault(guide.getCategory(), "其他"), null, null,
                    guide.getStatus(), null, null, truncate(answer, SUMMARY_LIMIT * 2));
            cards.add(AssistantCard.guide(cardItem));
            guideLines.add("#" + no + " 问：" + guide.getQuestion() + "\n   答：" + truncate(answer, 300));
            no++;
        }

        List<AssistantRetrievalResult.WebSource> webSources = List.of();
        boolean emptyCorpus = foundLines.isEmpty() && lostLines.isEmpty() && guideLines.isEmpty();
        if (emptyCorpus && isCommonSenseQuestion(text)) {
            webSources = searchWeb(text);
        }

        String promptContext = buildPromptContext(keywords, foundLines, lostLines, guideLines, webSources);
        log.info("[Assistant] 检索完成：关键词={}，招领 {} 条，寻物 {} 条，指南 {} 条，联网 {} 条",
                keywords, foundLines.size(), lostLines.size(), guideLines.size(), webSources.size());
        return AssistantRetrievalResult.builder()
                .cards(cards)
                .foundCount(foundLines.size())
                .lostCount(lostLines.size())
                .guideCount(guideLines.size())
                .keywords(keywords)
                .promptContext(promptContext)
                .webSources(webSources)
                .build();
    }

    // ==================== 关键词抽取 ====================

    private record DictionaryData(List<Category> categories, List<Location> locations, Set<Long> sensitiveCategoryIds) {
    }

    private DictionaryData loadDictionary() {
        List<Category> categories = categoryService.list();
        List<Location> locations = locationService.list();
        Set<Long> sensitive = categories.stream()
                .filter(c -> c.getSensitive() != null && c.getSensitive() == 1)
                .map(Category::getId)
                .collect(Collectors.toSet());
        for (Category category : categories) {
            if (category.getParentId() != null && category.getParentId() != 0
                    && sensitive.contains(category.getParentId())) {
                sensitive.add(category.getId());
            }
        }
        return new DictionaryData(categories, locations, sensitive);
    }

    /** 分类/地点字典名词精确匹配（含子类名与建筑名），按在消息中出现的位置排序 */
    private List<String> matchDictionaryNouns(String message, DictionaryData dictionary) {
        if (message.isEmpty()) {
            return List.of();
        }
        record Hit(String name, int index) {
        }
        List<Hit> hits = new ArrayList<>();
        for (Category category : dictionary.categories()) {
            String name = category.getName();
            if (name.length() >= 2 && message.contains(name)) {
                hits.add(new Hit(name, message.indexOf(name)));
            }
        }
        for (Location location : dictionary.locations()) {
            String name = location.getName();
            if (name.length() >= 2 && message.contains(name)) {
                hits.add(new Hit(name, message.indexOf(name)));
            }
        }
        return hits.stream()
                .sorted(Comparator.comparingInt(Hit::index))
                .map(Hit::name)
                .distinct()
                .limit(MAX_DICT_NOUNS)
                .toList();
    }

    /** 停用词切分后取 2-4 个高频实词（汉字串或字母数字串），频次相同取更长者 */
    private List<String> extractGenericKeywords(String message, List<String> dictNouns) {
        if (message.isEmpty()) {
            return List.of();
        }
        Map<String, Integer> frequency = new LinkedHashMap<>();
        Matcher matcher = STOPWORD_SPLIT.matcher(message);
        int last = 0;
        List<String> segments = new ArrayList<>();
        while (matcher.find()) {
            if (matcher.start() > last) {
                segments.add(message.substring(last, matcher.start()));
            }
            last = matcher.end();
        }
        if (last < message.length()) {
            segments.add(message.substring(last));
        }
        for (String segment : segments) {
            String token = segment.trim();
            if (!isContentToken(token) || dictNouns.contains(token)) {
                continue;
            }
            frequency.put(token, countOccurrences(message, token));
        }
        return frequency.entrySet().stream()
                .sorted(Map.Entry.<String, Integer>comparingByValue().reversed()
                        .thenComparing(e -> -e.getKey().length())
                        .thenComparing(Map.Entry.comparingByKey()))
                .limit(MAX_GENERIC_KEYWORDS)
                .map(Map.Entry::getKey)
                .toList();
    }

    private boolean isContentToken(String token) {
        if (token.isEmpty()) {
            return false;
        }
        // 纯短数字（楼层/年份等）不参与检索
        if (token.matches("\\d{1,4}")) {
            return false;
        }
        return HAN_TOKEN.matcher(token).matches() || ALNUM_TOKEN.matcher(token).matches();
    }

    private int countOccurrences(String message, String token) {
        int count = 0;
        int index = 0;
        while ((index = message.indexOf(token, index)) >= 0) {
            count++;
            index += token.length();
        }
        return count;
    }

    private List<String> mergeKeywords(List<String> dictNouns, List<String> generic) {
        LinkedHashSet<String> keywords = new LinkedHashSet<>(dictNouns);
        keywords.addAll(generic);
        return List.copyOf(keywords);
    }

    /** LIKE 检索模式：字典名词直接用；≥3 字实词补首/尾二字（如"白色蓝牙耳机"→白色、耳机）提升召回 */
    private List<String> buildLikePatterns(List<String> dictNouns, List<String> generic) {
        LinkedHashSet<String> patterns = new LinkedHashSet<>(dictNouns);
        for (String token : generic) {
            if (token.length() <= 2) {
                patterns.add(token);
                continue;
            }
            patterns.add(token);
            patterns.add(token.substring(0, 2));
            patterns.add(token.substring(token.length() - 2));
        }
        return patterns.stream().limit(MAX_LIKE_PATTERNS).toList();
    }

    // ==================== 站内检索 ====================

    private List<FoundItem> searchFound(List<String> patterns) {
        if (patterns.isEmpty()) {
            return List.of();
        }
        return foundItemMapper.selectList(Wrappers.<FoundItem>lambdaQuery()
                .in(FoundItem::getStatus, List.of(ItemStatus.FOUND_OPEN, ItemStatus.FOUND_CLAIMING))
                .and(w -> orKeywordGroups(w, patterns,
                        FoundItem::getTitle, FoundItem::getDescription,
                        FoundItem::getAiFeatures, FoundItem::getLocationDetail))
                .orderByDesc(FoundItem::getId)
                .last("LIMIT " + ITEM_LIMIT));
    }

    private List<LostItem> searchLost(List<String> patterns) {
        if (patterns.isEmpty()) {
            return List.of();
        }
        return lostItemMapper.selectList(Wrappers.<LostItem>lambdaQuery()
                .eq(LostItem::getStatus, ItemStatus.LOST_SEARCHING)
                .and(w -> orKeywordGroups(w, patterns,
                        LostItem::getTitle, LostItem::getDescription,
                        LostItem::getAiFeatures, LostItem::getLocationDetail))
                .orderByDesc(LostItem::getId)
                .last("LIMIT " + ITEM_LIMIT));
    }

    private List<Guide> searchGuides(List<String> patterns) {
        if (patterns.isEmpty()) {
            return List.of();
        }
        return guideMapper.selectList(Wrappers.<Guide>lambdaQuery()
                .eq(Guide::getStatus, 1)
                .and(w -> orKeywordGroups(w, patterns, Guide::getQuestion, Guide::getAnswer))
                .orderByAsc(Guide::getSortOrder)
                .orderByAsc(Guide::getId)
                .last("LIMIT " + GUIDE_LIMIT));
    }

    /** 多关键词 OR 分组：(标题 LIKE k1 OR 描述 LIKE k1 OR ...) OR (k2 组) OR ... */
    @SafeVarargs
    private final <T> void orKeywordGroups(LambdaQueryWrapper<T> wrapper, List<String> patterns,
                                           SFunction<T, ?>... columns) {
        boolean first = true;
        for (String pattern : patterns) {
            if (first) {
                wrapper.nested(w -> likeAny(w, pattern, columns));
                first = false;
            } else {
                wrapper.or(w -> likeAny(w, pattern, columns));
            }
        }
    }

    @SafeVarargs
    private final <T> void likeAny(LambdaQueryWrapper<T> wrapper, String pattern, SFunction<T, ?>... columns) {
        boolean first = true;
        for (SFunction<T, ?> column : columns) {
            if (first) {
                wrapper.like(column, pattern);
                first = false;
            } else {
                wrapper.or().like(column, pattern);
            }
        }
    }

    // ==================== Bocha 联网兜底 ====================

    private boolean isCommonSenseQuestion(String message) {
        return COMMON_SENSE_TRIGGERS.stream().anyMatch(message::contains);
    }

    /** Bocha Web Search：失败/未配置/超时一律返回空列表，回答降级为"站内无数据"话术不报错 */
    private List<AssistantRetrievalResult.WebSource> searchWeb(String query) {
        if (!bochaProperties.isConfigured()) {
            log.info("[Assistant] Bocha 未配置或未启用，跳过联网兜底");
            return List.of();
        }
        long start = System.currentTimeMillis();
        try {
            HttpHeaders headers = new HttpHeaders();
            headers.setBearerAuth(bochaProperties.getApiKey());
            headers.setContentType(MediaType.APPLICATION_JSON);
            Map<String, Object> body = new LinkedHashMap<>();
            body.put("query", query);
            body.put("summary", true);
            body.put("freshness", "noLimit");
            body.put("count", bochaProperties.getCount() != null ? bochaProperties.getCount() : 5);

            JsonNode root = restTemplate.postForObject(bochaProperties.getBaseUrl(),
                    new HttpEntity<>(body, headers), JsonNode.class);
            JsonNode values = root == null ? null : root.path("data").path("webPages").path("value");
            if (!values.isArray() || values.isEmpty()) {
                log.warn("[Assistant] Bocha 返回空结果：{}", root == null ? "null" : truncate(root.toString(), 200));
                return List.of();
            }
            List<AssistantRetrievalResult.WebSource> sources = new ArrayList<>();
            for (JsonNode value : values) {
                String snippet = firstNonBlank(value.path("summary").asText(null), value.path("snippet").asText(null));
                sources.add(AssistantRetrievalResult.WebSource.builder()
                        .title(value.path("name").asText(null))
                        .siteName(firstNonBlank(value.path("siteName").asText(null), value.path("source").asText(null)))
                        .url(value.path("url").asText(null))
                        .snippet(truncate(snippet, WEB_SNIPPET_LIMIT))
                        .build());
            }
            log.info("[Assistant] Bocha 联网补充成功：{} 条，耗时 {}ms", sources.size(), System.currentTimeMillis() - start);
            return sources;
        } catch (ResourceAccessException e) {
            log.warn("[Assistant] Bocha 联网超时/连接失败（{}），降级为站内语料回答", e.getMessage());
        } catch (RestClientException e) {
            log.warn("[Assistant] Bocha 联网调用失败（{}），降级为站内语料回答", e.getMessage());
        } catch (Exception e) {
            log.error("[Assistant] Bocha 联网兜底异常", e);
        }
        return List.of();
    }

    // ==================== 资料拼装 ====================

    private String buildPromptContext(List<String> keywords, List<String> foundLines, List<String> lostLines,
                                      List<String> guideLines, List<AssistantRetrievalResult.WebSource> webSources) {
        StringBuilder context = new StringBuilder();
        context.append("【检索关键词】").append(keywords.isEmpty() ? "（未抽取到有效关键词）" : String.join("、", keywords)).append('\n');
        context.append("【一、拾获招领（在架，失主可认领）】\n");
        context.append(foundLines.isEmpty() ? "（无命中）\n" : String.join("\n", foundLines) + "\n");
        context.append("【二、寻物启事（寻找中）】\n");
        context.append(lostLines.isEmpty() ? "（无命中）\n" : String.join("\n", lostLines) + "\n");
        context.append("【三、办事指南 FAQ】\n");
        context.append(guideLines.isEmpty() ? "（无命中）\n" : String.join("\n", guideLines) + "\n");
        if (webSources != null && !webSources.isEmpty()) {
            context.append("【四、联网补充资料（站内未命中时联网检索，仅供参考，回答需注明含联网参考）】\n");
            for (int i = 0; i < webSources.size(); i++) {
                AssistantRetrievalResult.WebSource source = webSources.get(i);
                context.append("[").append(i + 1).append("] ")
                        .append(firstNonBlank(source.getSiteName(), "网络来源"))
                        .append(" - ").append(source.getTitle()).append('\n');
            }
            StringBuilder references = new StringBuilder();
            for (AssistantRetrievalResult.WebSource source : webSources) {
                if (StringUtils.hasText(source.getSnippet())) {
                    references.append("- ").append(source.getSnippet()).append('\n');
                }
            }
            context.append(references);
        }
        return context.toString();
    }

    private String promptLine(AssistantCard.Item item, String timeLabel) {
        StringBuilder line = new StringBuilder();
        line.append("标题：").append(item.getTitle());
        line.append("｜分类：").append(item.getCategoryName() == null ? "未分类" : item.getCategoryName());
        line.append("｜地点：").append(item.getLocationName() == null ? "未填写" : item.getLocationName());
        line.append("｜").append(timeLabel).append("：").append(item.getTime() == null ? "未填写" : item.getTime());
        line.append("｜状态：").append(item.getStatusLabel() == null ? "-" : item.getStatusLabel());
        if (StringUtils.hasText(item.getSource())) {
            line.append("｜来源：").append("staff".equals(item.getSource()) ? "失物招领处代管" : "师生拾获发布");
        }
        if (StringUtils.hasText(item.getSummary())) {
            line.append("｜摘要：").append(item.getSummary());
        }
        return line.toString();
    }

    // ==================== 字段工具 ====================

    private String categoryPath(Long categoryId) {
        if (categoryId == null) {
            return null;
        }
        String path = categoryService.buildFullPath(categoryId);
        return StringUtils.hasText(path) ? path : null;
    }

    private String buildLocation(Long locationId, String locationDetail) {
        String path = locationId == null ? null : locationService.buildFullPath(locationId);
        if (!StringUtils.hasText(path)) {
            return StringUtils.hasText(locationDetail) ? locationDetail : null;
        }
        return StringUtils.hasText(locationDetail) ? path + "（" + locationDetail + "）" : path;
    }

    private String summarize(String description, boolean sensitive) {
        if (!StringUtils.hasText(description)) {
            return null;
        }
        return truncate(mask(description, sensitive), SUMMARY_LIMIT);
    }

    private String mask(String text, boolean sensitive) {
        if (!StringUtils.hasText(text)) {
            return text;
        }
        return sensitive ? SensitiveUtils.maskText(text) : text;
    }

    private String plainText(String html) {
        if (!StringUtils.hasText(html)) {
            return "";
        }
        return Jsoup.parse(html).text().trim();
    }

    private String truncate(String text, int limit) {
        if (!StringUtils.hasText(text) || text.length() <= limit) {
            return text;
        }
        return text.substring(0, limit) + "…";
    }

    private String firstNonBlank(String... candidates) {
        for (String candidate : candidates) {
            if (StringUtils.hasText(candidate)) {
                return candidate;
            }
        }
        return null;
    }
}
