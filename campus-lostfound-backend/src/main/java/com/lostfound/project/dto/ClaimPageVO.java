package com.lostfound.project.dto;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.Data;

import java.util.Map;

/**
 * 认领列表分页结果（记录 + 各状态计数，供状态 tab 角标）
 */
@Data
public class ClaimPageVO {

    private Page<ClaimDTO> page;

    /** 状态 → 数量（仅统计当前视角范围内的认领） */
    private Map<Integer, Long> statusCounts;

    /** 争议口径计数（仲裁列表专用：open 争议中 / resolved 已仲裁 / total 争议相关总量） */
    private Map<String, Long> disputeCounts;
}
