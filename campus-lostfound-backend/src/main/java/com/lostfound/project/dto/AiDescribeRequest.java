package com.lostfound.project.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * AI 帮写请求：一句话要点扩写为规范物品描述
 */
@Data
public class AiDescribeRequest {

    /** 发布类型（found-拾获招领, lost-寻物启事，缺省 found） */
    private String type;

    @NotBlank(message = "请输入一句话要点")
    @Size(max = 200, message = "要点不能超过 200 字")
    private String brief;
}
