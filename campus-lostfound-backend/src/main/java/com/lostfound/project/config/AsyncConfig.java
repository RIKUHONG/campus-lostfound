package com.lostfound.project.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import java.util.concurrent.ThreadPoolExecutor;

/**
 * 异步任务线程池配置
 * matchExecutor 服务于链路 B 匹配引擎：审核通过触发的自动匹配与详情页 SSE 分析共用；
 * assistantExecutor 服务于链路 C 寻物助手：SSE 编排（站内检索 + Bocha 联网兜底可达 30s+，不能占用 servlet 线程）；
 * 队列打满时 CallerRuns 回退到调用线程执行，保证任务不丢失（极少量阻塞调用方可接受）
 */
@Configuration
@EnableAsync
public class AsyncConfig {

    public static final String MATCH_EXECUTOR = "matchExecutor";
    public static final String ASSISTANT_EXECUTOR = "assistantExecutor";

    @Bean(MATCH_EXECUTOR)
    public ThreadPoolTaskExecutor matchExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(2);
        executor.setMaxPoolSize(4);
        executor.setQueueCapacity(50);
        executor.setKeepAliveSeconds(60);
        executor.setThreadNamePrefix("match-");
        executor.setRejectedExecutionHandler(new ThreadPoolExecutor.CallerRunsPolicy());
        executor.setWaitForTasksToCompleteOnShutdown(true);
        executor.setAwaitTerminationSeconds(30);
        return executor;
    }

    @Bean(ASSISTANT_EXECUTOR)
    public ThreadPoolTaskExecutor assistantExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(2);
        executor.setMaxPoolSize(4);
        executor.setQueueCapacity(100);
        executor.setKeepAliveSeconds(60);
        executor.setThreadNamePrefix("assistant-");
        executor.setRejectedExecutionHandler(new ThreadPoolExecutor.CallerRunsPolicy());
        executor.setWaitForTasksToCompleteOnShutdown(true);
        executor.setAwaitTerminationSeconds(30);
        return executor;
    }
}
