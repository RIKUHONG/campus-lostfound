package com.lostfound.project.agent;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Map;
import java.util.regex.Pattern;

public final class AgentTrace {
    private static final Pattern PATTERN = Pattern.compile("\\n?<!--LF_AGENT:([A-Za-z0-9+/=]+)-->");
    private static final ObjectMapper JSON = new ObjectMapper().findAndRegisterModules();
    private AgentTrace() {}
    public static String wrap(String content, Map<String, Object> trace) {
        try {
            return strip(content) + "\n<!--LF_AGENT:" + Base64.getEncoder().encodeToString(JSON.writeValueAsBytes(trace)) + "-->";
        } catch (Exception e) { throw new IllegalStateException("执行记录序列化失败", e); }
    }
    public static String strip(String content) { return content == null ? "" : PATTERN.matcher(content).replaceAll(""); }
    public static Map<String, Object> read(String content) {
        if (content == null) return Map.of();
        var match = PATTERN.matcher(content);
        if (!match.find()) return Map.of();
        try { return JSON.readValue(Base64.getDecoder().decode(match.group(1)), new TypeReference<>() {}); }
        catch (Exception e) { return Map.of("error", "此执行记录损坏，无法完整回放"); }
    }
}
