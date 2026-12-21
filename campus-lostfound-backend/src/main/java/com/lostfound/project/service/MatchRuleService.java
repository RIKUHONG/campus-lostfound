package com.lostfound.project.service;

import com.lostfound.project.dto.MatchCandidate;
import com.lostfound.project.entity.FoundItem;
import com.lostfound.project.entity.LostItem;

import java.util.List;

/**
 * 匹配规则初筛服务（链路 B 第一步）
 * 纯 MyBatis-Plus Wrapper 条件查询（禁止全表扫描后内存过滤）：
 * 分类同项或同 parent 兄弟子类、时间窗口（拾获介于丢失前 1 天 ~ 后 14 天）、
 * 地点同校区为必要条件；地点分 + 时间邻近度粗排取前 8 条进入 AI 比对；
 * 排除锚点发布者自己发布的对侧信息与不在架状态
 */
public interface MatchRuleService {

    /**
     * 以招领信息为锚，检索可匹配的寻物候选（双向对称的另一侧）
     *
     * @return 按粗排分降序的前 8 条候选，无候选返回空列表
     */
    List<MatchCandidate> findLostCandidates(FoundItem found);

    /**
     * 以寻物启事为锚，检索可匹配的招领候选
     *
     * @return 按粗排分降序的前 8 条候选，无候选返回空列表
     */
    List<MatchCandidate> findFoundCandidates(LostItem lost);
}
