package com.lostfound.project.dto;

import lombok.Builder;
import lombok.Data;

/**
 * AI 帮写结果
 */
@Data
@Builder
public class AiDescribeResponse {

    /** 扩写后的规范描述（纯文本，直接填入描述框，用户可继续编辑） */
    private String description;
}
