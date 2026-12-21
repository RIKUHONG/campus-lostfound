package com.lostfound.project.dto;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 办事指南行（前台公开页与管理端维护共用）
 */
@Data
public class GuideVO {

    private Long id;

    /** publish/claim/credential/overdue/material/other */
    private String category;

    private String categoryLabel;

    private String question;

    /** 纯文本答案（支持换行与"- "要点行，前台按段落渲染，规避富文本 XSS 面） */
    private String answer;

    private Integer sortOrder;

    /** 1-上线 0-下线（仅管理端返回） */
    private Integer status;

    private LocalDateTime updateTime;

    private LocalDateTime createTime;
}
