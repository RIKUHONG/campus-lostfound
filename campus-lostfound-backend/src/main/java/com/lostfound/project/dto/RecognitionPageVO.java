package com.lostfound.project.dto;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.Data;

/**
 * AI 识别统计页聚合结果（筛选列表 + 全量统计一次返回，统计不受列表筛选影响）
 */
@Data
public class RecognitionPageVO {

    private Page<RecognitionVO> page;

    private RecognitionStatsVO stats;
}
