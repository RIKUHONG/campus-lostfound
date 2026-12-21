package com.lostfound.project.dto;

import lombok.Builder;
import lombok.Data;

import java.util.List;

/**
 * 寻物助手检索结果聚合（链路 C 第一步）
 * cards 供 SSE card 事件逐条推送；promptContext 为注入 system prompt 的带编号检索资料
 */
@Data
@Builder
public class AssistantRetrievalResult {

    /** 命中卡片（found → lost → guide 顺序，编号与 promptContext 一致） */
    private List<AssistantCard> cards;

    private int foundCount;

    private int lostCount;

    private int guideCount;

    /** 抽取的检索关键词（字典名词 + 高频实词） */
    private List<String> keywords;

    /** 注入 system prompt 的检索资料文本（含编号与字段、空结果说明、联网补充资料） */
    private String promptContext;

    /** Bocha 联网补充来源（未触发/失败为空） */
    private List<WebSource> webSources;

    public int totalCount() {
        return foundCount + lostCount + guideCount;
    }

    public boolean hasWebSources() {
        return webSources != null && !webSources.isEmpty();
    }

    @Data
    @Builder
    public static class WebSource {

        private String title;

        private String siteName;

        private String url;

        /** 摘要片段（截断后） */
        private String snippet;
    }
}
