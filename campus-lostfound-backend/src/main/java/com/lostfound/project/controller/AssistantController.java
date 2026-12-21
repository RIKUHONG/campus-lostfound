package com.lostfound.project.controller;

import com.lostfound.project.common.Result;
import com.lostfound.project.dto.AssistantMessageVO;
import com.lostfound.project.security.SecurityUtils;
import com.lostfound.project.service.AssistantChatService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.List;

/**
 * AI 寻物助手接口（链路 C 对外暴露）
 * chat-stream 复用脚手架 Flux→SseEmitter 骨架扩展事件协议：
 * stage(retrieval，第二条含命中数) → card(found/lost/guide 逐条) → stage(generating) →
 * content(逐段流式，JSON 字符串) → followup(【追问】chips) → done；异常 event:error；
 * 会话管理（建会话/列表/改名/删除）沿用 AiChatController
 */
@Tag(name = "AI 寻物助手", description = "检索增强流式对话 / 历史消息卡片回放")
@RestController
@RequestMapping("/assistant")
@RequiredArgsConstructor
public class AssistantController {

    private final AssistantChatService assistantChatService;

    @Operation(summary = "助手流式对话（SSE）", description = "先站内检索（招领/寻物/指南各前 5 条，未命中且常识类问题联网补充）"
            + "再流式生成回答；事件流 stage → card → content → followup → done，异常 event:error；"
            + "同用户每分钟最多 30 条（chat 限流），多轮上下文取库中最近 10 条；"
            + "regenerate=true 重新生成上一轮回答（丢弃旧回答与重复用户消息）")
    @GetMapping("/chat-stream")
    public SseEmitter chatStream(@RequestParam String sessionId, @RequestParam String message,
                                 @RequestParam(defaultValue = "false") boolean regenerate) {
        return assistantChatService.chatStream(sessionId, message, SecurityUtils.getCurrentUserId(), regenerate);
    }

    @Operation(summary = "助手历史消息", description = "按会话返回全部消息；assistant content 中的 LF_CARDS 注释块"
            + "解析剥离为 cards 字段，历史回放与实时推送渲染同一卡片结构")
    @GetMapping("/messages")
    public Result<List<AssistantMessageVO>> messages(@RequestParam String sessionId) {
        return Result.success(assistantChatService.historyMessages(sessionId));
    }
}
