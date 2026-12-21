package com.lostfound.project.dto;

import com.lostfound.project.dto.NoticeVO.UserBrief;
import lombok.Builder;
import lombok.Data;

/**
 * 公告详情（正文为清洗后的富文本 HTML；前台仅返回上线公告）
 */
@Data
@Builder
public class NoticeDetailVO {

    private Long id;

    private String title;

    /** 富文本 HTML（入库前后端已 Jsoup 白名单清洗，前端渲染前再过 DOMPurify） */
    private String content;

    private String summary;

    private String type;

    private String typeLabel;

    private Boolean top;

    private Integer status;

    private String publishTime;

    private String createTime;

    private String updateTime;

    private UserBrief publisher;
}
