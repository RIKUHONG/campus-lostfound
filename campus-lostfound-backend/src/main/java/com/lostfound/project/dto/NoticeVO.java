package com.lostfound.project.dto;

import lombok.Builder;
import lombok.Data;

/**
 * 公告列表行（正文以纯文本摘要呈现，管理端与招领处列表共用）
 */
@Data
@Builder
public class NoticeVO {

    private Long id;

    private String title;

    /** 纯文本摘要（Jsoup 提取，截断 100 字） */
    private String summary;

    /** 类型（platform/staff） */
    private String type;

    private String typeLabel;

    /** 是否置顶 */
    private Boolean top;

    /** 状态（1-上线, 0-下线） */
    private Integer status;

    private String publishTime;

    private String updateTime;

    private String createTime;

    private UserBrief publisher;

    @Data
    @Builder
    public static class UserBrief {
        private Long userId;
        private String nickname;
        private String avatar;
        private String role;
    }
}
