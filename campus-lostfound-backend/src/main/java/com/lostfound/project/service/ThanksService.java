package com.lostfound.project.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.IService;
import com.lostfound.project.dto.ThanksAdminQuery;
import com.lostfound.project.dto.ThanksAdminVO;
import com.lostfound.project.dto.ThanksCreateRequest;
import com.lostfound.project.dto.ThanksVO;
import com.lostfound.project.dto.ThanksWallVO;
import com.lostfound.project.entity.Thanks;

/**
 * 感谢互评服务（归还完成后双方向各一次）
 * 方向由发起人身份推导：申请人 → 致拾获方；拾获者本人 → 致失主
 */
public interface ThanksService extends IService<Thanks> {

    /**
     * 发表感谢评价：校验认领单已归还、发起人为归还双方、每方向每单仅一次、
     * 内容过敏感词；提交后被感谢方收到站内信
     */
    ThanksVO create(ThanksCreateRequest request, Long fromUserId);

    /**
     * 我的感谢列表（direction=sent 我发出的 / received 我收到的）
     */
    Page<ThanksVO> mine(Long userId, String direction, Integer pageNum, Integer pageSize);

    /**
     * 感谢墙时间流（hidden=0，最新在前，精选仅作标识不单独排序；featuredOnly 只看精选）+ 次级统计
     */
    ThanksWallVO wall(Integer pageNum, Integer pageSize, Boolean featuredOnly);

    /**
     * 管理端运营列表（关键词/方向/精选/隐藏组合筛选，含隐藏记录）+ 全量次级统计
     */
    ThanksAdminVO adminPage(ThanksAdminQuery query);

    /**
     * 精选/取消精选（featured，联动首页与感谢墙精选区；入选通知发表人）
     */
    void setFeatured(Long id, boolean featured);

    /**
     * 隐藏/恢复（违规内容前台不可见；隐藏通知发表人）
     */
    void setHidden(Long id, boolean hidden);
}
