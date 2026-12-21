package com.lostfound.project.dto;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.Data;

/**
 * 感谢墙聚合结果（时间流分页 + 次级统计，统计不上指标卡）
 */
@Data
public class ThanksWallVO {

    private Page<ThanksVO> page;

    /** 累计感谢条数（未隐藏） */
    private Long totalCount;

    /** 平均星级（一位小数） */
    private Double avgRating;

    /** 精选条数 */
    private Long featuredCount;
}
