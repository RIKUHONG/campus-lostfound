package com.lostfound.project.config;

import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.chat.memory.InMemoryChatMemoryRepository;
import org.springframework.ai.chat.memory.MessageWindowChatMemory;
import org.springframework.ai.openai.OpenAiChatModel;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Spring AI 配置类（参考文章配置方式）
 * 配置 ChatClient 和对话记忆管理
 * 使用硅基流动（OpenAI 兼容）
 * 
 * @since 2026-01-17
 */
@Slf4j
@Configuration
public class SpringAiConfig {

    /**
     * 创建 ChatClient Bean
     * 参考文章的配置方式：直接注入 OpenAiChatModel
     * 
     * @param model Spring AI 自动配置的 OpenAiChatModel
     * @return ChatClient 实例
     */
    @Bean
    public ChatClient chatClient(OpenAiChatModel model) {
        log.info("初始化 Spring AI ChatClient（硅基流动 - DeepSeek-V4.1-Flash）");

        return ChatClient.builder(model)
                .defaultSystem("你是一个有帮助的AI助手，请用简洁、准确的方式回答用户的问题。")
                .build();
    }

    /**
     * 创建 ChatMemory Bean
     * 用于管理多轮对话的上下文
     * 
     * @return ChatMemory 实例
     */
    @Bean
    public ChatMemory chatMemory() {
        log.info("初始化 Spring AI ChatMemory");
        return MessageWindowChatMemory.builder()
                .chatMemoryRepository(new InMemoryChatMemoryRepository())
                .maxMessages(20)
                .build();
    }
}
