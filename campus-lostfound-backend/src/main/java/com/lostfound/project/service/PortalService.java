package com.lostfound.project.service;

import com.lostfound.project.dto.PortalHomeVO;

/**
 * 门户首页聚合服务（公开访问，各区块数据一次返回）
 *
 * <p>区块构成：次级平台指标 + 高找回率榜 + 高发地点榜（StatsService 用户端口径）、
 * 最新拾获/寻物（大厅可见集合）、分类树、感谢墙精选、最新上线公告。
 */
public interface PortalService {

    /**
     * 门户首页聚合（公开接口；无任何上线公告时自动补一条种子公告，幂等）
     */
    PortalHomeVO portalHome();
}
