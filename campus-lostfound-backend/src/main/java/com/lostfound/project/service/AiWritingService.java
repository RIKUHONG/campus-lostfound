package com.lostfound.project.service;

import com.lostfound.project.dto.AiDescribeResponse;

/**
 * AI 帮写服务：一句话要点扩写为规范物品描述（真实调用对话模型，计入 chat 限流）
 */
public interface AiWritingService {

    /**
     * 扩写描述
     *
     * @param type   发布类型（found-拾获招领 / lost-寻物启事）
     * @param brief  一句话要点（如"白色蓝牙耳机 图书馆三楼丢的"）
     * @param userId 当前用户（限流与日志用）
     */
    AiDescribeResponse describe(String type, String brief, Long userId);
}
