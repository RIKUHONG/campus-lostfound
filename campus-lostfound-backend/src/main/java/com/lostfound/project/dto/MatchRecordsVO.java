package com.lostfound.project.dto;

import lombok.Data;

import java.util.ArrayList;
import java.util.List;

/**
 * 我的匹配列表（纯读库，不重新分析）：按"我发布的寻物 / 我发布的招领"两组返回
 */
@Data
public class MatchRecordsVO {

    /** 我发布的寻物启事分组 */
    private List<MatchAnchorGroupVO> lostGroups = new ArrayList<>();

    /** 我发布的招领信息分组 */
    private List<MatchAnchorGroupVO> foundGroups = new ArrayList<>();

    /** 匹配推送阈值（sys_config match.push.threshold，达到该分的记录视为命中） */
    private Integer pushThreshold;
}
