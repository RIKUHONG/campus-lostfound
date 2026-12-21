package com.lostfound.project.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 门户首页聚合结果（/portal/home 一次返回全部区块，避免前端串行多请求）
 */
@Data
@Builder
public class PortalHomeVO {

    /** 平台次级指标与两个榜单（StatsService 用户端口径） */
    private PortalStatsVO stats;

    /** 最新拾获招领（8 条，大厅可见集合） */
    private List<FoundItemDTO> latestFound;

    /** 最新寻物启事（6 条，寻找中） */
    private List<LostItemDTO> latestLost;

    /** 物品分类树（仅启用，两级；宫格取大类） */
    private List<CategoryNode> categories;

    /** 感谢墙精选（精选优先，不足补最新，最多 3 条） */
    private List<ThanksVO> thanksFeatured;

    /** 最新上线公告（无上线公告时自动补一条种子公告） */
    private NoticeBrief notice;

    @Data
    @Builder
    public static class NoticeBrief {

        private Long id;

        private String title;

        /** 正文富文本 HTML（前端渲染前需 DOMPurify/Jsoup 清洗） */
        private String content;

        /** 纯文本摘要（条状展示用，截断 120 字） */
        private String summary;

        /** platform 平台公告 / staff 招领处通知 */
        private String type;

        /** 置顶标记 */
        private Boolean top;

        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
        private LocalDateTime publishTime;
    }
}
