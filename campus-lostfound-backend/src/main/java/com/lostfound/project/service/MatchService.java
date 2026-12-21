package com.lostfound.project.service;

import com.lostfound.project.dto.MatchAnalyzeResult;
import com.lostfound.project.dto.MatchRecordVO;
import com.lostfound.project.dto.MatchRecordsVO;
import com.lostfound.project.entity.MatchRecord;

/**
 * AI 智能匹配编排服务（链路 B）
 * 编排顺序：规则初筛（MatchRuleService）→ 逐对 AI 打分（MatchAiService）→ match_record 落库；
 * (found_item_id, lost_item_id) 唯一，重复分析直接复用库中已完成记录不再调模型；
 * 打分成功且总分 ≥ 推送阈值时 notification 双发（寻物用户 + 拾获方，WebSocket 推送由 TASK011 接入）
 */
public interface MatchService {

    /**
     * 信息审核通过后触发的异步自动匹配（matchExecutor 线程池，单对 60s 超时）
     * 内部 try-catch 全包，异常只记日志，不阻塞审核主流程
     *
     * @param itemId 招领/寻物信息 ID
     * @param type   found-招领（向寻物侧匹配）/ lost-寻物（向招领侧匹配）
     */
    void autoMatchAsync(Long itemId, String type);

    /**
     * 以招领信息为锚执行完整匹配分析（检索寻物候选 → 逐对打分 → 落库）
     *
     * @param foundItemId 招领信息 ID
     * @param listener    过程回调（SSE 推送/异步日志挂接，可传 null）
     */
    MatchAnalyzeResult analyzeFound(Long foundItemId, MatchProgressListener listener);

    /**
     * 以寻物启事为锚执行完整匹配分析（检索招领候选 → 逐对打分 → 落库），与招领侧对称
     *
     * @param lostItemId 寻物启事 ID
     * @param listener    过程回调（可传 null）
     */
    MatchAnalyzeResult analyzeLost(Long lostItemId, MatchProgressListener listener);

    /**
     * 单条匹配记录转前端视图（解析 dimension_scores/reasons/doubts 并组装对方信息摘要卡片）
     *
     * @param record     匹配记录
     * @param anchorType 锚点方向 found/lost（决定对方是哪一侧），空值按 found 处理
     */
    MatchRecordVO buildRecordView(MatchRecord record, String anchorType);

    /**
     * 我的匹配列表（纯读库不重新分析）：按"我发布的寻物 / 我发布的招领"分组返回
     */
    MatchRecordsVO myRecords(Long userId);
}
