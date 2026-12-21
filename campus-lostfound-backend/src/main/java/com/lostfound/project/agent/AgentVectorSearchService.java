package com.lostfound.project.agent;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.lostfound.project.common.ItemStatus;
import org.jsoup.Jsoup;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CancellationException;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.function.BooleanSupplier;

/** Real BGE retrieval over the current public database; no keyword or fabricated-score fallback. */
@Service
public class AgentVectorSearchService {
    private static final int CORPUS_LIMIT_PER_TYPE = 300;
    private static final int BATCH_SIZE = 16;
    private static final int TEXT_CODEPOINT_LIMIT = 420;
    private static final double MIN_COSINE = 0.5;
    private static final String QUERY_INSTRUCTION = "为这个句子生成表示以用于检索相关文章：";
    private static final Map<String, String> GUIDE_CATEGORIES = Map.of(
            "publish", "发布信息", "claim", "认领流程", "credential", "证件类",
            "overdue", "逾期处理", "material", "认领材料", "other", "其他");
    private final JdbcTemplate jdbc;
    private final ObjectMapper json;
    private final String baseUrl;
    private final String apiKey;
    private final String model;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();
    private volatile boolean tableReady;

    public AgentVectorSearchService(JdbcTemplate jdbc, ObjectMapper json,
                                    @Value("${spring.ai.openai.base-url:https://api.siliconflow.cn}") String baseUrl,
                                    @Value("${spring.ai.openai.api-key:}") String apiKey,
                                    @Value("${spring.ai.openai.embedding.options.model:${project.ai.embedding.model:BAAI/bge-large-zh-v1.5}}") String model) {
        this.jdbc = jdbc;
        this.json = json;
        this.baseUrl = baseUrl;
        this.apiKey = apiKey;
        this.model = model;
    }

    public Map<String, Object> search(String query, String type, BooleanSupplier cancelled) {
        checkCancelled(cancelled);
        if (query == null || query.isBlank()) throw new IllegalArgumentException("请输入向量检索描述");
        if (query.codePointCount(0, query.length()) > 350) {
            throw new IllegalArgumentException("向量检索描述最多 350 个字符，请保留物品、颜色、地点等关键特征");
        }
        String scope = type == null || type.isBlank() ? "all" : type.trim().toLowerCase(Locale.ROOT);
        if (!Set.of("found", "lost", "guide", "all").contains(scope)) {
            throw new IllegalArgumentException("检索类型仅支持 found、lost、guide、all");
        }
        initializeTable();
        Corpus corpus = loadCorpus(scope, cancelled);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("model", model);
        result.put("dimensions", VectorMath.DIMENSIONS);
        result.put("indexedCount", corpus.documents().size());
        result.put("availableCount", corpus.availableCount());
        result.put("truncated", corpus.availableCount() > corpus.documents().size());
        result.put("corpusScope", "当前公开有效且非敏感的" + scopeLabel(scope)
                + "；每类按发布时间取最近 " + CORPUS_LIMIT_PER_TYPE + " 条，正文向量化最多 "
                + TEXT_CODEPOINT_LIMIT + " 个字符；实际纳入 " + corpus.documents().size()
                + " / " + corpus.availableCount() + " 条。敏感分类及其子分类不进入向量索引。");
        result.put("scoreType", "cosine");
        result.put("similarityThreshold", MIN_COSINE);
        result.put("textTruncatedCount", corpus.documents().stream().filter(Document::textTruncated).count());
        if (corpus.documents().isEmpty()) {
            result.put("items", List.of());
            result.put("summary", "当前范围没有可公开检索的有效记录，未调用向量模型。");
            return result;
        }
        checkCancelled(cancelled);
        double[] queryVector = embeddings(List.of(QUERY_INSTRUCTION + plain(query)), cancelled).getFirst();
        Map<String, double[]> vectors = loadOrEmbed(corpus.documents(), cancelled);
        List<Map<String, Object>> matches = new ArrayList<>();
        for (Document document : corpus.documents()) {
            checkCancelled(cancelled);
            double score = VectorMath.cosine(queryVector, vectors.get(document.key()));
            if (score < MIN_COSINE) continue;
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("id", document.id());
            item.put("type", document.type());
            item.put("title", document.title());
            item.put("url", document.type().equals("guide") ? "/guide?focus=" + document.id()
                    : "/" + document.type() + "/" + document.id());
            item.put("summary", document.summary());
            item.put("score", score);
            item.put("locationName", document.locationName());
            item.put("time", document.time());
            item.put("statusLabel", document.statusLabel());
            matches.add(item);
        }
        matches.sort(Comparator.<Map<String, Object>>comparingDouble(row -> (double) row.get("score")).reversed()
                .thenComparing(row -> row.get("type").toString()).thenComparingLong(row -> (long) row.get("id")));
        List<Map<String, Object>> top = List.copyOf(matches.subList(0, Math.min(5, matches.size())));
        checkCancelled(cancelled);
        result.put("items", top);
        result.put("summary", top.isEmpty()
                ? "已对 " + corpus.documents().size() + " 条公开记录完成真实 BGE 向量检索，暂无余弦相似度达到 " + MIN_COSINE + " 的线索。"
                : "已对 " + corpus.documents().size() + " 条公开记录完成真实 BGE 向量检索，返回 " + top.size()
                + " 条相似线索。score 为真实余弦相似度，不代表物品归属概率，请结合照片、时间和地点核对。");
        return result;
    }

    private synchronized void initializeTable() {
        if (tableReady) return;
        jdbc.execute("""
                CREATE TABLE IF NOT EXISTS ai_item_vector (
                    item_type VARCHAR(16) NOT NULL,
                    item_id BIGINT NOT NULL,
                    model VARCHAR(160) NOT NULL,
                    content_hash CHAR(64) NOT NULL,
                    dimensions INT NOT NULL,
                    vector_json LONGTEXT NOT NULL,
                    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
                    PRIMARY KEY (item_type, item_id, model)
                )
                """);
        tableReady = true;
    }

    private Corpus loadCorpus(String scope, BooleanSupplier cancelled) {
        List<Document> documents = new ArrayList<>();
        long available = 0;
        if (!scope.equals("guide")) {
            Map<Long, DictionaryEntry> categories = new HashMap<>();
            jdbc.query("SELECT id,parent_id,name,`sensitive`,status,deleted FROM category", row -> {
                categories.put(row.getLong("id"), new DictionaryEntry(row.getLong("parent_id"),
                        plain(row.getString("name")), row.getInt("sensitive") == 1 || row.getInt("deleted") != 0 || row.getInt("status") != 1));
            });
            Set<Long> allowed = new LinkedHashSet<>();
            for (Long id : categories.keySet()) if (publicCategory(id, categories)) allowed.add(id);
            Map<Long, DictionaryEntry> locations = new HashMap<>();
            jdbc.query("SELECT id,parent_id,name FROM location WHERE deleted=0", row -> {
                locations.put(row.getLong("id"), new DictionaryEntry(row.getLong("parent_id"), plain(row.getString("name")), false));
            });
            for (String itemType : List.of("found", "lost")) {
                checkCancelled(cancelled);
                if (!scope.equals("all") && !scope.equals(itemType)) continue;
                if (allowed.isEmpty()) continue;
                String predicate = "deleted=0 AND status " + (itemType.equals("found") ? "IN (1,2)" : "=1")
                        + " AND category_id IN (" + placeholders(allowed.size()) + ")";
                Object[] args = allowed.toArray();
                available += jdbc.queryForObject("SELECT COUNT(*) FROM " + itemType + "_item WHERE " + predicate, Long.class, args);
                String eventColumn = itemType.equals("found") ? "pickup_time" : "lost_time";
                documents.addAll(jdbc.query("SELECT id,title,description,ai_features,category_id,location_id,location_detail,"
                                + eventColumn + " AS event_time,status FROM " + itemType + "_item WHERE " + predicate
                                + " ORDER BY create_time DESC,id DESC LIMIT " + CORPUS_LIMIT_PER_TYPE,
                        (row, number) -> itemDocument(row, itemType, categories, locations), args));
            }
        }
        if (scope.equals("all") || scope.equals("guide")) {
            checkCancelled(cancelled);
            available += jdbc.queryForObject("SELECT COUNT(*) FROM guide WHERE deleted=0 AND status=1", Long.class);
            documents.addAll(jdbc.query("SELECT id,category,question,answer,create_time FROM guide WHERE deleted=0 AND status=1"
                    + " ORDER BY create_time DESC,id DESC LIMIT " + CORPUS_LIMIT_PER_TYPE, (row, number) -> {
                String title = plain(row.getString("question"));
                String answer = plain(row.getString("answer"));
                String category = plain(row.getString("category"));
                String content = "办事指南：" + title + "\n分类：" + GUIDE_CATEGORIES.getOrDefault(category, category) + "\n" + answer;
                return document(row.getLong("id"), "guide", title, content, answer, "", timestamp(row, "create_time"), "已上线");
            }));
        }
        checkCancelled(cancelled);
        return new Corpus(documents, available);
    }

    private Document itemDocument(ResultSet row, String type, Map<Long, DictionaryEntry> categories,
                                  Map<Long, DictionaryEntry> locations) throws SQLException {
        String title = plain(row.getString("title"));
        String description = plain(row.getString("description"));
        String category = dictionaryPath(row.getLong("category_id"), categories);
        String location = dictionaryPath(row.getLong("location_id"), locations);
        String content = (type.equals("found") ? "招领物品：" : "寻找物品：") + title
                + "\n分类：" + category + "\n地点：" + location + " " + plain(row.getString("location_detail"))
                + "\n视觉特征：" + featureDescription(row.getString("ai_features")) + "\n描述：" + description;
        return document(row.getLong("id"), type, title, content, description, location,
                timestamp(row, "event_time"), type.equals("found") ? ItemStatus.foundLabel(row.getInt("status"))
                        : ItemStatus.lostLabel(row.getInt("status")));
    }

    private Document document(long id, String type, String title, String content, String summary,
                              String location, String time, String status) {
        return new Document(id, type, title, truncate(content, TEXT_CODEPOINT_LIMIT), truncate(summary, 180),
                location, time, status, content.codePointCount(0, content.length()) > TEXT_CODEPOINT_LIMIT);
    }

    private Map<String, double[]> loadOrEmbed(List<Document> documents, BooleanSupplier cancelled) {
        Map<String, double[]> vectors = new HashMap<>();
        List<Document> missing = new ArrayList<>();
        Map<String, CachedVector> cache = new HashMap<>();
        for (String type : List.of("found", "lost", "guide")) {
            List<Long> ids = documents.stream().filter(document -> document.type().equals(type)).map(Document::id).toList();
            if (ids.isEmpty()) continue;
            List<Object> args = new ArrayList<>(List.of(model, type));
            args.addAll(ids);
            jdbc.query("SELECT item_id,content_hash,dimensions,vector_json FROM ai_item_vector WHERE model=? AND item_type=? AND item_id IN ("
                    + placeholders(ids.size()) + ")", row -> {
                cache.put(type + ":" + row.getLong("item_id"), new CachedVector(row.getString("content_hash"),
                        row.getInt("dimensions"), row.getString("vector_json")));
            }, args.toArray());
        }
        for (Document document : documents) {
            checkCancelled(cancelled);
            CachedVector entry = cache.get(document.key());
            if (entry == null || !entry.hash().equals(hash(document.content()))) {
                missing.add(document);
                continue;
            }
            try {
                double[] vector = json.readValue(entry.json(), double[].class);
                VectorMath.validate(vector);
                if (entry.dimensions() != VectorMath.DIMENSIONS) throw new IllegalArgumentException("缓存维度不匹配");
                vectors.put(document.key(), vector);
            } catch (JsonProcessingException | IllegalArgumentException error) {
                throw new IllegalStateException("记录 " + document.key() + " 的持久化向量损坏，检索已停止", error);
            }
        }
        for (int offset = 0; offset < missing.size(); offset += BATCH_SIZE) {
            checkCancelled(cancelled);
            List<Document> batch = missing.subList(offset, Math.min(offset + BATCH_SIZE, missing.size()));
            List<double[]> encoded = embeddings(batch.stream().map(Document::content).toList(), cancelled);
            for (int i = 0; i < batch.size(); i++) {
                checkCancelled(cancelled);
                Document document = batch.get(i);
                double[] vector = encoded.get(i);
                String serialized;
                try {
                    serialized = json.writeValueAsString(vector);
                } catch (JsonProcessingException error) {
                    throw new IllegalStateException("向量缓存序列化失败", error);
                }
                jdbc.update("INSERT INTO ai_item_vector(item_type,item_id,model,content_hash,dimensions,vector_json) VALUES(?,?,?,?,?,?)"
                                + " ON DUPLICATE KEY UPDATE content_hash=VALUES(content_hash),dimensions=VALUES(dimensions),"
                                + "vector_json=VALUES(vector_json),updated_at=CURRENT_TIMESTAMP", document.type(), document.id(), model,
                        hash(document.content()), VectorMath.DIMENSIONS, serialized);
                vectors.put(document.key(), vector);
            }
        }
        return vectors;
    }

    private List<double[]> embeddings(List<String> inputs, BooleanSupplier cancelled) {
        checkCancelled(cancelled);
        if (apiKey == null || apiKey.isBlank()) throw new IllegalStateException("未配置 spring.ai.openai.api-key，无法生成真实向量");
        if (model == null || model.isBlank()) throw new IllegalStateException("未配置向量模型");
        String endpoint = baseUrl == null ? "" : baseUrl.trim().replaceAll("/+$", "");
        if (endpoint.isBlank()) throw new IllegalStateException("未配置向量模型服务地址");
        endpoint += endpoint.endsWith("/v1") ? "/embeddings" : "/v1/embeddings";
        CompletableFuture<HttpResponse<String>> future = null;
        try {
            HttpRequest request = HttpRequest.newBuilder(URI.create(endpoint)).timeout(Duration.ofSeconds(45))
                    .header("Authorization", "Bearer " + apiKey).header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(json.writeValueAsString(
                            Map.of("model", model, "input", inputs, "encoding_format", "float")), StandardCharsets.UTF_8)).build();
            future = http.sendAsync(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            HttpResponse<String> response;
            while (true) {
                checkCancelled(cancelled);
                try {
                    response = future.get(200, TimeUnit.MILLISECONDS);
                    break;
                } catch (TimeoutException stillRunning) {
                    // Re-check cancellation while the provider is working; the HTTP request also has a hard timeout.
                }
            }
            checkCancelled(cancelled);
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                throw new IllegalStateException("向量模型服务返回 HTTP " + response.statusCode()
                        + "，请检查服务余额、模型权限或连接；未生成替代检索结果");
            }
            JsonNode body = json.readTree(response.body());
            if (body == null || body.hasNonNull("error")) throw new IllegalStateException("向量模型返回错误响应");
            if (body.hasNonNull("model") && !model.equals(body.path("model").asText())) {
                throw new IllegalStateException("向量模型响应的模型名称与请求不一致");
            }
            JsonNode data = body.path("data");
            if (!data.isArray() || data.size() != inputs.size()) throw new IllegalStateException("向量模型返回数量与输入不一致");
            List<double[]> vectors = new ArrayList<>(Collections.nCopies(inputs.size(), null));
            for (JsonNode item : data) {
                JsonNode indexNode = item.path("index");
                if (!indexNode.isIntegralNumber() || !indexNode.canConvertToInt()) throw new IllegalStateException("向量模型响应缺少有效 index");
                int index = indexNode.intValue();
                if (index < 0 || index >= inputs.size() || vectors.get(index) != null) throw new IllegalStateException("向量模型响应 index 越界或重复");
                JsonNode embedding = item.path("embedding");
                if (!embedding.isArray() || embedding.size() != VectorMath.DIMENSIONS) throw new IllegalStateException("向量模型未返回 1024 维 BGE 向量");
                double[] vector = new double[VectorMath.DIMENSIONS];
                for (int dimension = 0; dimension < vector.length; dimension++) {
                    if (!embedding.get(dimension).isNumber()) throw new IllegalStateException("向量模型返回非数值分量");
                    vector[dimension] = embedding.get(dimension).doubleValue();
                }
                try {
                    VectorMath.validate(vector);
                } catch (IllegalArgumentException error) {
                    throw new IllegalStateException("向量模型返回无效向量：" + error.getMessage(), error);
                }
                vectors.set(index, vector);
            }
            return vectors;
        } catch (InterruptedException error) {
            Thread.currentThread().interrupt();
            throw new CancellationException("向量检索已中断");
        } catch (ExecutionException error) {
            throw new IllegalStateException("向量模型请求超时或连接失败，检索未完成", error.getCause());
        } catch (IOException error) {
            throw new IllegalStateException("向量模型响应解析失败，检索未完成", error);
        } finally {
            if (future != null && !future.isDone()) future.cancel(true);
        }
    }

    private boolean publicCategory(long id, Map<Long, DictionaryEntry> categories) {
        Set<Long> seen = new HashSet<>();
        while (id != 0) {
            if (!seen.add(id)) return false;
            DictionaryEntry category = categories.get(id);
            if (category == null || category.blocked()) return false;
            id = category.parentId();
        }
        return true;
    }

    private String dictionaryPath(long id, Map<Long, DictionaryEntry> dictionary) {
        List<String> names = new ArrayList<>();
        Set<Long> seen = new HashSet<>();
        while (id != 0 && seen.add(id)) {
            DictionaryEntry entry = dictionary.get(id);
            if (entry == null) break;
            names.add(entry.name());
            id = entry.parentId();
        }
        Collections.reverse(names);
        return String.join(" / ", names);
    }

    private String featureDescription(String features) {
        if (features == null || features.isBlank()) return "";
        try {
            JsonNode parsed = json.readTree(features);
            List<String> parts = new ArrayList<>();
            if (parsed != null && parsed.isObject()) {
                for (String field : List.of("summary", "categoryName", "color", "brand", "model", "styleFeatures", "distinctFeatures")) {
                    featureValues(parsed.path(field), parts);
                }
            } else {
                featureValues(parsed, parts);
            }
            return String.join("；", parts);
        } catch (JsonProcessingException legacyPlainText) {
            return plain(features); // Older records may contain a free-text visual description.
        }
    }

    private void featureValues(JsonNode node, List<String> parts) {
        if (node == null || node.isNull() || node.isMissingNode()) return;
        if (node.isArray()) node.forEach(value -> featureValues(value, parts));
        else if (node.isValueNode() && !node.isBoolean()) {
            String value = plain(node.asText());
            if (!value.isBlank()) parts.add(value);
        }
    }

    private static void checkCancelled(BooleanSupplier cancelled) {
        if (Thread.currentThread().isInterrupted() || cancelled != null && cancelled.getAsBoolean()) {
            throw new CancellationException("向量检索已取消");
        }
    }

    private static String plain(String value) {
        return value == null ? "" : Jsoup.parse(value).text().replaceAll("\\s+", " ").trim();
    }

    private static String truncate(String value, int limit) {
        return value.codePointCount(0, value.length()) <= limit ? value : value.substring(0, value.offsetByCodePoints(0, limit));
    }

    private static String placeholders(int count) {
        return String.join(",", Collections.nCopies(count, "?"));
    }

    private static String hash(String content) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(content.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException impossible) {
            throw new IllegalStateException("当前 Java 环境不支持 SHA-256", impossible);
        }
    }

    private static String timestamp(ResultSet row, String column) throws SQLException {
        Timestamp timestamp = row.getTimestamp(column);
        return timestamp == null ? "" : timestamp.toLocalDateTime().toString();
    }

    private static String scopeLabel(String scope) {
        return switch (scope) {
            case "found" -> "招领信息（招领中、待认领）";
            case "lost" -> "寻物信息（寻找中）";
            case "guide" -> "办事指南（已上线）";
            default -> "招领、寻物和办事指南";
        };
    }

    private record DictionaryEntry(long parentId, String name, boolean blocked) { }
    private record Corpus(List<Document> documents, long availableCount) { }
    private record CachedVector(String hash, int dimensions, String json) { }
    private record Document(long id, String type, String title, String content, String summary, String locationName,
                            String time, String statusLabel, boolean textTruncated) {
        String key() { return type + ":" + id; }
    }
}
