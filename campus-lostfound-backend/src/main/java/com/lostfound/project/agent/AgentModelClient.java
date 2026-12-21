package com.lostfound.project.agent;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import java.io.*;
import java.net.URI;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.*;
import java.util.function.*;

/** Preserve provider reasoning, function argument deltas and usage without SDK buffering. */
@Component
public class AgentModelClient {
    private final ObjectMapper json;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(15)).build();
    @Value("${spring.ai.openai.base-url}") private String baseUrl;
    @Value("${spring.ai.openai.api-key}") private String apiKey;
    @Value("${spring.ai.openai.chat.options.model}") private String model;
    public AgentModelClient(ObjectMapper json) { this.json = json; }
    public String model() { return model; }
    public record Completion(String text, String reasoning, List<Map<String,Object>> calls, int tokens) {}

    public Completion stream(List<Map<String,Object>> messages, List<Map<String,Object>> tools,
                             String forcedTool, BooleanSupplier cancelled, Consumer<Closeable> track,
                             BiConsumer<String,String> delta) throws Exception {
        if (apiKey == null || apiKey.isBlank()) throw new IllegalStateException("缺少 SiliconFlow API Key");
        Map<String,Object> body = new LinkedHashMap<>();
        body.put("model",model); body.put("messages",messages); body.put("stream",true);
        body.put("max_tokens",4096); body.put("temperature",0.4);
        body.put("stream_options",Map.of("include_usage",true));
        body.put("enable_thinking",true);
        if (!tools.isEmpty()) {
            body.put("tools",tools);
            body.put("tool_choice", forcedTool == null ? "auto" : Map.of("type","function","function",Map.of("name",forcedTool)));
        }
        String base = baseUrl.replaceAll("/+$","");
        if (!base.endsWith("/v1")) base += "/v1";
        var request = HttpRequest.newBuilder(URI.create(base+"/chat/completions"))
                .header("Authorization","Bearer "+apiKey).header("Content-Type","application/json")
                .timeout(Duration.ofSeconds(150)).POST(HttpRequest.BodyPublishers.ofString(json.writeValueAsString(body))).build();
        if (cancelled.getAsBoolean()) throw new InterruptedException();
        var response = http.send(request,HttpResponse.BodyHandlers.ofInputStream());
        track.accept(response.body());
        try (var input = response.body(); var reader = new BufferedReader(new InputStreamReader(input,StandardCharsets.UTF_8))) {
            if (response.statusCode() != 200) {
                String error = new String(input.readNBytes(4096),StandardCharsets.UTF_8);
                try { error = json.readTree(error).path("error").path("message").asText(error); } catch(Exception ignored) {}
                throw new IllegalStateException("模型服务 HTTP " + response.statusCode()+"："+safe(error));
            }
            StringBuilder content = new StringBuilder(), reasoning = new StringBuilder();
            Map<Integer,Map<String,Object>> calls = new TreeMap<>();
            int tokens = 0; boolean done = false;
            String line;
            while ((line=reader.readLine()) != null) {
                if (cancelled.getAsBoolean() || Thread.currentThread().isInterrupted()) throw new InterruptedException();
                if (!line.startsWith("data:")) continue;
                String data = line.substring(5).trim();
                if (data.equals("[DONE]")) { done=true; break; }
                if (data.isEmpty()) continue;
                JsonNode root = json.readTree(data);
                if (root.has("error")) throw new IllegalStateException(safe(root.path("error").toString()));
                if (root.path("usage").has("total_tokens")) tokens=root.path("usage").path("total_tokens").asInt();
                JsonNode choice=root.path("choices").path(0), part=choice.path("delta");
                if (!choice.path("finish_reason").isMissingNode() && !choice.path("finish_reason").isNull()) {
                    if ("length".equals(choice.path("finish_reason").asText())) throw new IllegalStateException("模型达到输出上限，已保留部分内容，请继续任务");
                    done=true;
                }
                String thought=part.path("reasoning_content").asText("");
                if (!thought.isEmpty()) { reasoning.append(thought); delta.accept("reasoning",thought); }
                String text=part.path("content").asText("");
                if (!text.isEmpty()) { content.append(text); delta.accept("content",text); }
                for (JsonNode call:part.path("tool_calls")) {
                    int index=call.path("index").asInt();
                    Map<String,Object> entry=calls.computeIfAbsent(index,k->new LinkedHashMap<>(Map.of("id","","type","function","function",new LinkedHashMap<>(Map.of("name","","arguments","")))));
                    if (call.hasNonNull("id")) entry.put("id",call.path("id").asText());
                    @SuppressWarnings("unchecked") Map<String,Object> function=(Map<String,Object>)entry.get("function");
                    JsonNode f=call.path("function");
                    if (f.hasNonNull("name")) function.put("name",function.get("name")+f.path("name").asText());
                    if (f.hasNonNull("arguments")) function.put("arguments",function.get("arguments")+f.path("arguments").asText());
                    if ("create_plan".equals(function.get("name")) && f.hasNonNull("arguments"))
                        delta.accept("plan_delta",function.get("arguments").toString());
                }
            }
            if (!done) throw new IOException("模型流意外断开，已保留收到的内容");
            return new Completion(content.toString(),reasoning.toString(),new ArrayList<>(calls.values()),tokens);
        } finally { track.accept(null); }
    }
    private String safe(String text) { return text.replaceAll("sk-[A-Za-z0-9_-]+","[REDACTED]").substring(0,Math.min(text.replaceAll("sk-[A-Za-z0-9_-]+","[REDACTED]").length(),500)); }
}
