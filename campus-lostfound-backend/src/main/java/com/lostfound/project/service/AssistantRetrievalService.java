package com.lostfound.project.service;

import com.lostfound.project.dto.AssistantRetrievalResult;

/**
 * 寻物助手检索服务（链路 C 语料来源）
 * 用户消息 → 关键词抽取（分类/地点字典名词精确匹配优先，再取高频实词）→ MySQL LIKE 检索
 * 在架招领 / 寻物启事 / 办事指南各取前 5 条，拼装为带编号的 prompt 检索资料；
 * 站内未命中且属常识类问题时调 Bocha 联网补充并标注来源
 */
public interface AssistantRetrievalService {

    /**
     * 按用户消息检索平台语料（招领 / 寻物 / 指南 + 可选联网补充）
     */
    AssistantRetrievalResult retrieve(String message);
}
