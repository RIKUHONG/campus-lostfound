package com.lostfound.project.service;

import com.lostfound.project.dto.RecognitionPageVO;
import com.lostfound.project.dto.RecognitionQuery;

/**
 * 管理端 AI 识别统计：记录列表（原图/模型/耗时/状态）+ 全量统计与近 7 日趋势，
 * 数字全部来自 ai_recognition 真实数据
 */
public interface RecognitionAdminService {

    /**
     * 分页记录 + 统计（统计口径恒为全量，不受列表筛选影响）
     */
    RecognitionPageVO page(RecognitionQuery query);
}
