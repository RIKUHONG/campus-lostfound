package com.lostfound.project.dto;

import com.lostfound.project.entity.FoundItem;
import com.lostfound.project.entity.LostItem;
import lombok.Data;

/**
 * 规则初筛候选条目：对侧物品 + 粗排依据（地点分 + 时间邻近度）
 */
@Data
public class MatchCandidate {

    /** 候选招领信息（锚点为寻物启事时有值） */
    private FoundItem foundItem;

    /** 候选寻物启事（锚点为招领信息时有值） */
    private LostItem lostItem;

    /** 与锚点同 location_id（同建筑/区域） */
    private boolean sameLocation;

    /** 地点粗排分：同地点 3 分 / 同校区不同建筑 1 分 */
    private int locationScore;

    /** 时间邻近度粗排分：0-3 分（拾获与丢失间隔越近越高） */
    private int timeScore;

    /** 拾获与丢失的时间间隔（分钟，粗排同分时越近越优先） */
    private long timeGapMinutes;

    /** 粗排总分（地点分 + 时间分），用于截取进入 AI 比对的候选 */
    private int ruleScore;
}
