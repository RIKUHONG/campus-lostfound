package com.lostfound.project.dto;

import lombok.Data;

import java.util.ArrayList;
import java.util.List;

/**
 * "我的匹配"分组：一条我发布的信息（锚点）+ 其下全部匹配记录（按匹配分降序）
 */
@Data
public class MatchAnchorGroupVO {

    /** 锚点信息摘要（我发布的寻物/招领） */
    private MatchItemSummary anchor;

    /** 该锚点下的匹配记录（总分降序，待分析的排最后） */
    private List<MatchRecordVO> records = new ArrayList<>();

    /** 记录条数（含打分失败待重试的） */
    private Integer recordCount;

    /** 分组内最高匹配分（无已完成记录为 null，前端据此做命中高亮） */
    private Integer topScore;
}
