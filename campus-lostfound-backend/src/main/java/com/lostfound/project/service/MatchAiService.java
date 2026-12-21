package com.lostfound.project.service;

import com.lostfound.project.dto.MatchScoreResult;
import com.lostfound.project.entity.FoundItem;
import com.lostfound.project.entity.LostItem;

/**
 * AI 逐维打分服务（链路 B 第二步）
 * 候选对逐条注入双方完整结构化档案（分类全路径、AI 识别特征、颜色/品牌/特征、
 * 描述摘要、时间、地点全路径），对话模型只输出 JSON（总分 + 四维分 + 每维依据 + 疑点）；
 * 解析容错与链路 A 一致，失败自动重试 1 次，仍失败返回 success=false 的结果（不抛异常，不影响其他候选）
 */
public interface MatchAiService {

    /**
     * 对一个「招领 × 寻物」候选对打分
     *
     * @return 打分结果（成功含分数/依据/疑点；失败含可读 errorMsg，由调用方落库留痕）
     */
    MatchScoreResult score(FoundItem found, LostItem lost);
}
