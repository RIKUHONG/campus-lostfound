package com.lostfound.project.utils;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

/**
 * JSON 字段序列化与容错解析工具
 * 服务于 images / ai_features / dimension_scores / reasons 等 LONGTEXT 存储的 JSON 字段：
 * 读库解析失败时字段级降级（返回 null / 空集合），不抛异常不整体失败。
 */
public final class JsonUtils {

    private static final ObjectMapper MAPPER = new ObjectMapper()
            .registerModule(new JavaTimeModule())
            .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES);

    private JsonUtils() {
    }

    /** 序列化为 JSON 字符串，失败返回 null */
    public static String toJson(Object obj) {
        if (obj == null) {
            return null;
        }
        try {
            return MAPPER.writeValueAsString(obj);
        } catch (Exception e) {
            return null;
        }
    }

    /** 容错解析为指定类型：空白/非法 JSON/类型不匹配均返回 null */
    public static <T> T parse(String json, Class<T> clazz) {
        if (isBlank(json)) {
            return null;
        }
        try {
            return MAPPER.readValue(json, clazz);
        } catch (Exception e) {
            return null;
        }
    }

    /** 容错解析为 Map（如 ai_features / dimension_scores） */
    public static Map<String, Object> parseMap(String json) {
        if (isBlank(json)) {
            return Collections.emptyMap();
        }
        try {
            return MAPPER.readValue(json, new TypeReference<Map<String, Object>>() {
            });
        } catch (Exception e) {
            return Collections.emptyMap();
        }
    }

    /** 容错解析对象数组（如 reasons / doubts 列表） */
    public static <T> List<T> parseList(String json, Class<T> clazz) {
        if (isBlank(json)) {
            return Collections.emptyList();
        }
        try {
            return MAPPER.readValue(json, MAPPER.getTypeFactory().constructCollectionType(List.class, clazz));
        } catch (Exception e) {
            return Collections.emptyList();
        }
    }

    /** 容错解析字符串数组（如 images: ["url1","url2"]） */
    public static List<String> parseStringList(String json) {
        return parseList(json, String.class);
    }

    /** 容错解析为 JsonNode，便于取单个字段；失败返回 null */
    public static JsonNode parseTree(String json) {
        if (isBlank(json)) {
            return null;
        }
        try {
            return MAPPER.readTree(json);
        } catch (Exception e) {
            return null;
        }
    }

    /** 从模型原始输出中提取首个 JSON 对象：先剥 markdown 围栏，再截取首个花括号平衡块 */
    public static String extractJsonBlock(String raw) {
        if (isBlank(raw)) {
            return null;
        }
        String text = raw.replaceAll("```+[a-zA-Z]*", "").replace("```", "").trim();
        int start = text.indexOf('{');
        if (start < 0) {
            return null;
        }
        int depth = 0;
        boolean inString = false;
        for (int i = start; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == '"' && (i == 0 || text.charAt(i - 1) != '\\')) {
                inString = !inString;
            } else if (!inString) {
                if (c == '{') {
                    depth++;
                } else if (c == '}') {
                    depth--;
                    if (depth == 0) {
                        return text.substring(start, i + 1);
                    }
                }
            }
        }
        return null;
    }

    private static boolean isBlank(String json) {
        return json == null || json.isBlank() || "null".equals(json.trim());
    }

    /**
     * 单测式自验：容错解析行为断言（main 方法直接运行，失败以非 0 退出码结束）
     */
    public static void main(String[] args) {
        int passed = 0;
        List<String> failures = new ArrayList<>();

        passed += check(failures, toJson(Map.of("a", 1)).contains("\"a\":1"), "toJson 正常序列化");
        passed += check(failures, toJson(null) == null, "toJson null 安全");

        passed += check(failures, parse("{\"totalScore\":82}", Map.class) != null, "parse 正常 JSON");
        passed += check(failures, parse(null, Map.class) == null, "parse null 返回 null");
        passed += check(failures, parse("", Map.class) == null, "parse 空串返回 null");
        passed += check(failures, parse("null", Map.class) == null, "parse 字面量 null 返回 null");
        passed += check(failures, parse("{broken", Map.class) == null, "parse 非法 JSON 返回 null");

        Map<String, Object> dims = parseMap("{\"category\":95,\"time\":80}");
        passed += check(failures, dims.size() == 2 && ((Number) dims.get("category")).intValue() == 95, "parseMap 键值正确");
        passed += check(failures, parseMap("not-json").isEmpty(), "parseMap 非法输入返回空 Map");

        List<String> images = parseStringList("[\"/uploads/a.jpg\",\"https://b.com/x.png\"]");
        passed += check(failures, images.size() == 2 && images.get(1).endsWith(".png"), "parseStringList 图片数组");
        passed += check(failures, parseStringList("{\"a\":1}").isEmpty(), "parseStringList 形状不符降级为空列表");

        passed += check(failures, 
                parseList("[{\"doubt\":\"颜色不一致\"}]", Map.class).get(0).containsValue("颜色不一致"),
                "parseList 对象数组");
        passed += check(failures, parseList("bad", Map.class).isEmpty(), "parseList 非法输入返回空列表");

        JsonNode node = parseTree("{\"totalScore\": 82}");
        passed += check(failures, node != null && node.path("totalScore").asInt() == 82, "parseTree 取字段");

        String fenced = "说明文字\n```json\n{\"categoryName\":\"电子设备-耳机\"}\n```";
        passed += check(failures, "{\"categoryName\":\"电子设备-耳机\"}".equals(extractJsonBlock(fenced)), "extractJsonBlock 剥围栏");
        String prefixed = "结果：{\"a\":{\"b\":\"}\"},\"c\":1} 尾部";
        passed += check(failures, "{\"a\":{\"b\":\"}\"},\"c\":1}".equals(extractJsonBlock(prefixed)), "extractJsonBlock 平衡块与字符串内花括号");
        passed += check(failures, extractJsonBlock("没有花括号") == null, "extractJsonBlock 无 JSON 返回 null");
        passed += check(failures, extractJsonBlock("{ 不完整") == null, "extractJsonBlock 不完整返回 null");

        if (failures.isEmpty()) {
            System.out.println("[JsonUtils] 全部 " + passed + " 项自验通过");
        } else {
            failures.forEach(f -> System.err.println("[JsonUtils] 自验失败: " + f));
            System.exit(1);
        }
    }

    private static int check(List<String> failures, boolean ok, String name) {
        if (!ok) {
            failures.add(name);
        }
        return ok ? 1 : 0;
    }
}
