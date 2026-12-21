package com.lostfound.project.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 公告/招领处通知创建与编辑请求（富文本正文经 Jsoup 白名单清洗后落库）
 */
@Data
public class NoticeSaveRequest {

    /** 标题（≤100 字，与表结构一致） */
    @NotBlank(message = "标题不能为空")
    @Size(max = 100, message = "标题不能超过 100 字")
    private String title;

    /** 正文（wangEditor 富文本 HTML；staff 端固定 type=staff，此处传入值将被忽略） */
    @NotBlank(message = "正文不能为空")
    private String content;

    /** 类型（platform-平台公告, staff-招领处通知），仅管理端可指定 */
    private String type;

    /** 置顶（1-置顶, 0-普通） */
    private Integer isTop;

    /** 保存后立即上线（上线即触发全站站内信 + WebSocket 推送） */
    private Boolean publish;
}
