package com.lostfound.project.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.lostfound.project.common.MinuteRateLimiter;
import com.lostfound.project.config.VisionProperties;
import com.lostfound.project.config.UploadDirectory;
import com.lostfound.project.dto.OpenAiCompatibleResponse;
import com.lostfound.project.dto.VisionChatRequest;
import com.lostfound.project.dto.VisionRecognizeRequest;
import com.lostfound.project.dto.VisionRecognizeResponse;
import com.lostfound.project.dto.VisionResult;
import com.lostfound.project.entity.AiRecognition;
import com.lostfound.project.entity.Category;
import com.lostfound.project.exception.CustomException;
import com.lostfound.project.mapper.AiRecognitionMapper;
import com.lostfound.project.service.CategoryService;
import com.lostfound.project.service.VisionService;
import com.lostfound.project.utils.JsonUtils;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.http.converter.json.MappingJackson2HttpMessageConverter;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.HttpServerErrorException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;

import java.io.File;
import java.net.SocketTimeoutException;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 多模态视觉识别服务实现（链路 A）
 * RestTemplate 走 OpenAI 兼容 /v1/chat/completions；本地 /uploads 图片读文件转 Base64 data URL 后送模型；
 * 输出 JSON 四级容错解析；categoryName 到分类字典映射；每次调用全量落库 ai_recognition
 */
@Slf4j
@Service
public class VisionServiceImpl implements VisionService {

    private static final String SYSTEM_PROMPT = "你是校园失物识别专员，只输出 JSON，不输出任何其他文字。";
    private static final String USER_PROMPT = "识别这张失物照片，输出 JSON："
            + "{categoryName, color, brand, model, styleFeatures[], distinctFeatures[], valueRange, summary}。"
            + "categoryName 用'大类-子类'（如'电子设备-耳机'），特征具体到可辨识细节。";

    private static final String PARSE_FAILED_MSG = "识别结果解析失败，请重试或手动填写";
    private static final Set<String> BIZ_TYPES = Set.of("found", "lost", "depot");
    private static final long MAX_IMAGE_BYTES = 10L * 1024 * 1024;
    private static final Map<String, String> IMAGE_MIMES = Map.of(
            "jpg", "image/jpeg", "jpeg", "image/jpeg", "png", "image/png",
            "gif", "image/gif", "webp", "image/webp", "bmp", "image/bmp");

    private final VisionProperties properties;
    private final CategoryService categoryService;
    private final AiRecognitionMapper aiRecognitionMapper;
    private final MinuteRateLimiter rateLimiter;
    private final RestTemplate restTemplate;
    private final ObjectMapper objectMapper;

    @Value("${project.ai.rate-limit.vision-per-minute:15}")
    private int visionPerMinute;
    private final UploadDirectory uploadDirectory;

    public VisionServiceImpl(VisionProperties properties, CategoryService categoryService,
                             AiRecognitionMapper aiRecognitionMapper, MinuteRateLimiter rateLimiter,
                             ObjectMapper objectMapper, UploadDirectory uploadDirectory) {
        this.properties = properties;
        this.objectMapper = objectMapper;
        this.categoryService = categoryService;
        this.aiRecognitionMapper = aiRecognitionMapper;
        this.rateLimiter = rateLimiter;
        this.uploadDirectory = uploadDirectory;
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(10_000);
        factory.setReadTimeout(properties.getTimeoutMs() != null ? properties.getTimeoutMs() : 60_000);
        this.restTemplate = new RestTemplate(factory);
        this.restTemplate.getMessageConverters().stream()
                .filter(MappingJackson2HttpMessageConverter.class::isInstance)
                .map(MappingJackson2HttpMessageConverter.class::cast)
                .forEach(converter -> converter.setObjectMapper(objectMapper));
    }

    @Override
    public VisionRecognizeResponse recognize(VisionRecognizeRequest request, Long userId) {
        return recognize(request, userId, () -> false);
    }

    @Override
    public VisionRecognizeResponse recognize(VisionRecognizeRequest request, Long userId, java.util.function.BooleanSupplier cancelled) {
        if (!properties.isConfigured()) {
            throw new CustomException("视觉识别服务未配置，请联系管理员");
        }
        long rateKey = userId != null ? userId : 0L;
        if (!rateLimiter.allow("vision:" + rateKey, visionPerMinute)) {
            throw new CustomException("429", "识别请求过于频繁（每分钟最多 " + visionPerMinute + " 次），请稍后再试");
        }
        String bizType = normalizeBizType(request.getBizType());
        String fileUrl = request.getFileUrl().trim();
        String rawOutput = null;
        long start = System.currentTimeMillis();
        try {
            String imageRef = resolveImageRef(fileUrl);
            log.info("视觉识别请求：user={}，bizType={}，model={}，image={}",
                    rateKey, bizType, properties.getModel(), imageSummary(imageRef));
            rawOutput = callModel(buildRequest(imageRef), cancelled);
            VisionResult result = parseResult(rawOutput);
            Long categoryId = mapCategory(result.getCategoryName());
            int durationMs = (int) (System.currentTimeMillis() - start);
            saveRecord(userId, bizType, fileUrl, rawOutput, JsonUtils.toJson(result), durationMs, true, null);
            log.info("视觉识别成功：user={}，耗时 {}ms，categoryName={}，映射分类={}",
                    rateKey, durationMs, result.getCategoryName(), categoryId);
            return VisionRecognizeResponse.builder()
                    .categoryId(categoryId)
                    .durationMs(durationMs)
                    .result(result)
                    .build();
        } catch (java.util.concurrent.CancellationException e) {
            saveRecord(userId, bizType, fileUrl, rawOutput, null, (int)(System.currentTimeMillis()-start), false, "用户已停止视觉识别");
            log.info("视觉识别已由用户停止：user={}", rateKey);
            throw e;
        } catch (CustomException e) {
            int durationMs = (int) (System.currentTimeMillis() - start);
            saveRecord(userId, bizType, fileUrl, rawOutput, null, durationMs, false, rawOutput != null ? rawOutput : e.getMessage());
            log.warn("视觉识别失败：user={}，耗时 {}ms，原因：{}", rateKey, durationMs, e.getMessage());
            throw e;
        } catch (Exception e) {
            int durationMs = (int) (System.currentTimeMillis() - start);
            saveRecord(userId, bizType, fileUrl, rawOutput, null, durationMs, false, e.getMessage());
            log.error("视觉识别异常：user={}，耗时 {}ms", rateKey, durationMs, e);
            throw new CustomException("视觉识别服务异常，请稍后重试或手动填写");
        }
    }

    private VisionChatRequest buildRequest(String imageRef) {
        VisionChatRequest apiRequest = new VisionChatRequest();
        apiRequest.setModel(properties.getModel());
        apiRequest.setTemperature(properties.getTemperature());
        apiRequest.setMaxTokens(properties.getMaxTokens());
        apiRequest.setStream(false);
        apiRequest.setMessages(List.of(
                VisionChatRequest.Message.system(SYSTEM_PROMPT),
                VisionChatRequest.Message.multimodalUser(USER_PROMPT, imageRef)));
        return apiRequest;
    }

    private String callModel(VisionChatRequest apiRequest) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.setBearerAuth(properties.getApiKey());
        try {
            ResponseEntity<OpenAiCompatibleResponse> response = restTemplate.exchange(
                    properties.completionsUrl(), HttpMethod.POST,
                    new HttpEntity<>(apiRequest, headers), OpenAiCompatibleResponse.class);
            OpenAiCompatibleResponse body = response.getBody();
            if (body == null || !body.isSuccessful()) {
                throw new CustomException("识别服务返回内容为空，请重试");
            }
            return body.getFirstChoiceContent();
        } catch (HttpClientErrorException | HttpServerErrorException e) {
            throw new CustomException(mapHttpError(e.getStatusCode().value(), e.getResponseBodyAsString()));
        } catch (ResourceAccessException e) {
            if (e.getCause() instanceof SocketTimeoutException) {
                throw new CustomException("识别服务响应超时（上限 " + timeoutSeconds() + " 秒），请稍后重试或手动填写");
            }
            log.error("识别服务连接失败：{}", e.getMessage());
            throw new CustomException("无法连接识别服务，请检查网络后重试");
        } catch (RestClientException e) {
            log.error("识别服务响应解析异常：{}", e.getMessage());
            throw new CustomException("识别服务响应异常，请稍后重试或手动填写");
        }
    }

    private String callModel(VisionChatRequest apiRequest, java.util.function.BooleanSupplier cancelled) {
        java.util.concurrent.CompletableFuture<java.net.http.HttpResponse<String>> pending = null;
        try {
            if (cancelled.getAsBoolean()) throw new java.util.concurrent.CancellationException("视觉识别已停止");
            var http = java.net.http.HttpClient.newBuilder().connectTimeout(java.time.Duration.ofSeconds(10)).build();
            var request = java.net.http.HttpRequest.newBuilder(URI.create(properties.completionsUrl()))
                    .timeout(java.time.Duration.ofMillis(properties.getTimeoutMs() == null ? 60000 : properties.getTimeoutMs()))
                    .header("Authorization", "Bearer " + properties.getApiKey()).header("Content-Type", "application/json")
                    .POST(java.net.http.HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(apiRequest))).build();
            pending = http.sendAsync(request, java.net.http.HttpResponse.BodyHandlers.ofString(java.nio.charset.StandardCharsets.UTF_8));
            while (true) {
                if (cancelled.getAsBoolean() || Thread.currentThread().isInterrupted()) throw new java.util.concurrent.CancellationException("视觉识别已停止");
                try {
                    var response = pending.get(150, java.util.concurrent.TimeUnit.MILLISECONDS);
                    if (response.statusCode() != 200) throw new CustomException(mapHttpError(response.statusCode(), response.body()));
                    var value = objectMapper.readValue(response.body(), OpenAiCompatibleResponse.class);
                    if (value == null || !value.isSuccessful()) throw new CustomException("识别服务未返回有效内容");
                    return value.getFirstChoiceContent();
                } catch (java.util.concurrent.TimeoutException waiting) { /* bounded poll permits real cancellation */ }
            }
        } catch (java.util.concurrent.CancellationException stopped) { throw stopped; }
        catch (InterruptedException stopped) { Thread.currentThread().interrupt();throw new java.util.concurrent.CancellationException("视觉识别已停止"); }
        catch (CustomException e) { throw e; }
        catch (Exception e) { throw new CustomException("视觉模型调用失败：" + (e.getCause() instanceof java.net.http.HttpTimeoutException ? "请求超时" : e.getClass().getSimpleName())); }
        finally { if (pending != null && !pending.isDone()) pending.cancel(true); }
    }

    /**
     * 服务商错误转可读文案：余额不足 / 认证失败 / 限流 / 模型不可用等，禁止吞错返回假成功
     */
    private String mapHttpError(int status, String body) {
        String lower = body == null ? "" : body.toLowerCase();
        if (lower.contains("insufficient balance") || lower.contains("insufficient quota")
                || lower.contains("arrear") || body.contains("余额不足")) {
            return "视觉识别服务余额不足，请为模型账户充值后再试";
        }
        if (status == 401 || status == 403 || lower.contains("invalid token") || lower.contains("invalid api key")
                || lower.contains("incorrect api key") || lower.contains("unauthorized")) {
            return "视觉识别服务认证失败：API Key 无效或无权限，请检查 project.ai.vision.api-key 配置";
        }
        if (status == 429 || lower.contains("rate limit")) {
            return "识别服务请求过于频繁（服务商限流），请稍后重试";
        }
        if (status == 404 || lower.contains("model not found") || lower.contains("does not exist")) {
            return "视觉模型不可用：" + properties.getModel() + "，请检查模型名称配置";
        }
        String detail = extractProviderMessage(body);
        if (status == 400) {
            return "识别请求参数错误" + (detail.isEmpty() ? "" : "：" + detail);
        }
        return "视觉识别服务异常（HTTP " + status + "）" + (detail.isEmpty() ? "" : "：" + detail);
    }

    private String extractProviderMessage(String body) {
        if (!StringUtils.hasText(body)) {
            return "";
        }
        try {
            JsonNode node = JsonUtils.parseTree(body);
            if (node != null) {
                String message = node.path("error").path("message").asText(null);
                if (message == null || message.isBlank()) {
                    message = node.path("message").asText(null);
                }
                if (StringUtils.hasText(message)) {
                    return truncate(message, 120);
                }
            }
        } catch (Exception ignored) {
        }
        return truncate(body, 120);
    }

    /**
     * 四级容错解析：①剥 markdown 围栏 ②正则提取首个花括号平衡块（①②由 JsonUtils.extractJsonBlock 完成）
     * ③Jackson 容错解析（字段缺失置 null 不整体失败）④全部失败抛明确错误，严禁伪造结果
     */
    private VisionResult parseResult(String rawOutput) {
        String json = JsonUtils.extractJsonBlock(rawOutput);
        JsonNode node = json != null ? JsonUtils.parseTree(json) : null;
        VisionResult result = VisionResult.of(node);
        if (!result.hasAnyContent()) {
            throw new CustomException(PARSE_FAILED_MSG);
        }
        return result;
    }

    /**
     * categoryName 到分类字典映射：精确（父-子拼接 → 单名，子类优先）→ 片段模糊 → null 由用户手选
     */
    private Long mapCategory(String categoryName) {
        if (categoryName == null || categoryName.isBlank()) {
            return null;
        }
        String name = categoryName.trim();
        List<Category> all = categoryService.list(Wrappers.<Category>lambdaQuery().eq(Category::getStatus, 1));
        Map<Long, Category> byId = all.stream().collect(Collectors.toMap(Category::getId, c -> c));
        List<Category> children = new ArrayList<>();
        List<Category> tops = new ArrayList<>();
        for (Category category : all) {
            if (category.getParentId() == null || category.getParentId() == 0) {
                tops.add(category);
            } else if (byId.containsKey(category.getParentId())) {
                children.add(category);
            }
        }
        for (Category child : children) {
            String fullPath = byId.get(child.getParentId()).getName() + "-" + child.getName();
            if (fullPath.equalsIgnoreCase(name)) {
                return child.getId();
            }
        }
        for (Category child : children) {
            if (child.getName().equalsIgnoreCase(name)) {
                return child.getId();
            }
        }
        for (Category top : tops) {
            if (top.getName().equalsIgnoreCase(name)) {
                return top.getId();
            }
        }
        String[] segments = name.replace(" ", "").split("[-—/·、]+");
        for (int i = segments.length - 1; i >= 0; i--) {
            String segment = segments[i];
            if (segment.length() < 2) {
                continue;
            }
            Category hit = bestFuzzyMatch(children, segment);
            if (hit == null) {
                hit = bestFuzzyMatch(tops, segment);
            }
            if (hit != null) {
                log.info("分类模糊映射：{} -> {}({})", categoryName, hit.getName(), hit.getId());
                return hit.getId();
            }
        }
        return null;
    }

    private Category bestFuzzyMatch(List<Category> candidates, String segment) {
        Category best = null;
        for (Category category : candidates) {
            String candidateName = category.getName();
            boolean match = candidateName.contains(segment)
                    || (segment.contains(candidateName) && candidateName.length() >= 2);
            if (match && (best == null || candidateName.length() > best.getName().length())) {
                best = category;
            }
        }
        return best;
    }

    /**
     * 图片送入模型的方式：公网 http(s) 直链透传；本机地址与 /uploads 相对路径读本地文件转 Base64 data URL
     */
    private String resolveImageRef(String fileUrl) {
        String url = fileUrl.trim();
        if (url.startsWith("http://") || url.startsWith("https://")) {
            String localPath = extractLocalUploadPath(url);
            if (localPath == null) {
                return url;
            }
            url = localPath;
        }
        if (!url.startsWith("/uploads/")) {
            throw new CustomException("不支持的图片地址，请先上传图片或提供 http(s) 图片链接");
        }
        return readLocalImageAsDataUrl(url);
    }

    private String extractLocalUploadPath(String url) {
        try {
            URI uri = URI.create(url);
            String host = uri.getHost();
            String path = uri.getPath();
            if (path != null && path.startsWith("/api/uploads/")) {
                path = path.substring("/api".length());
            }
            if ((host == null || "localhost".equals(host) || "127.0.0.1".equals(host))
                    && path != null && path.startsWith("/uploads/")) {
                return path;
            }
        } catch (IllegalArgumentException ignored) {
        }
        return null;
    }

    private String readLocalImageAsDataUrl(String uploadsUrl) {
        String relative = uploadsUrl.substring("/uploads/".length());
        int queryIndex = relative.indexOf('?');
        if (queryIndex >= 0) {
            relative = relative.substring(0, queryIndex);
        }
        if (relative.contains("..")) {
            throw new CustomException("非法的图片路径");
        }
        Path root = uploadDirectory.getPath();
        Path target = root.resolve(relative).normalize();
        if (!target.startsWith(root)) {
            throw new CustomException("非法的图片路径");
        }
        File file = target.toFile();
        if (!file.isFile()) {
            throw new CustomException("图片文件不存在或已删除，请重新上传");
        }
        String extension = relative.substring(relative.lastIndexOf('.') + 1).toLowerCase();
        String mime = IMAGE_MIMES.get(extension);
        if (mime == null) {
            throw new CustomException("不支持的图片格式（仅支持 jpg / png / gif / webp / bmp）");
        }
        if (file.length() > MAX_IMAGE_BYTES) {
            throw new CustomException("图片过大（超过 10MB），请压缩后重试");
        }
        try {
            byte[] data = Files.readAllBytes(target);
            String dataUrl = "data:" + mime + ";base64," + Base64.getEncoder().encodeToString(data);
            log.debug("本地图片 {} 转 Base64（{} 字节，内容截断 200 字）：{}", relative, data.length, truncate(dataUrl, 200));
            return dataUrl;
        } catch (Exception e) {
            log.error("读取本地图片失败：{}", target, e);
            throw new CustomException("读取图片失败，请重新上传");
        }
    }

    private void saveRecord(Long userId, String bizType, String imageUrl, String rawOutput,
                            String parsedJson, int durationMs, boolean success, String errorMsg) {
        try {
            AiRecognition record = new AiRecognition();
            record.setUserId(userId != null ? userId : 0L);
            record.setBizType(bizType);
            record.setImageUrl(truncate(imageUrl, 500));
            record.setModel(properties.getModel());
            record.setRawOutput(rawOutput);
            record.setParsedJson(parsedJson);
            record.setDurationMs(durationMs);
            record.setStatus(success ? "success" : "failed");
            record.setErrorMsg(truncate(errorMsg, 500));
            record.setDeleted(0);
            aiRecognitionMapper.insert(record);
        } catch (Exception e) {
            log.error("识别记录落库失败：{}", e.getMessage());
        }
    }

    private String normalizeBizType(String bizType) {
        if (!StringUtils.hasText(bizType) || "found".equals(bizType.trim())) {
            return "found";
        }
        String value = bizType.trim().toLowerCase();
        if (!BIZ_TYPES.contains(value)) {
            throw new CustomException("业务类型无效，仅支持 found / lost / depot");
        }
        return value;
    }

    private String imageSummary(String imageRef) {
        if (imageRef.startsWith("data:")) {
            return "data-url[" + imageRef.length() + " 字符]";
        }
        return imageRef;
    }

    private long timeoutSeconds() {
        return (properties.getTimeoutMs() != null ? properties.getTimeoutMs() : 60_000) / 1000;
    }

    private String truncate(String text, int maxLength) {
        if (text == null || text.length() <= maxLength) {
            return text;
        }
        return text.substring(0, maxLength) + "...(已截断)";
    }
}
