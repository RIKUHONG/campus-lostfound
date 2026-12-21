package com.lostfound.project.service;

import com.lostfound.project.dto.ClaimAiAdvice;
import com.lostfound.project.entity.Claim;
import com.lostfound.project.entity.FoundItem;
import com.lostfound.project.entity.LostItem;

/**
 * 认领 AI 辅助比对建议（对话模型，仅供人工审核参考）
 * 输入物品登记特征与申请人描述，输出 {advice, confidence, reason}；
 * 已落库建议直接复用；失败返回"AI 比对暂不可用"，不阻塞人工审核
 */
public interface ClaimAiService {

    /**
     * 生成/复用某条认领申请的比对建议
     *
     * @param claim     认领申请（含申请人特征描述）
     * @param found     招领物品登记
     * @param lost      关联寻物启事（可空）
     * @param auditorId 触发审核建议的用户（chat 限流主体）
     */
    ClaimAiAdvice advise(Claim claim, FoundItem found, LostItem lost, Long auditorId);
}
