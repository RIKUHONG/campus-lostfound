package com.lostfound.project.service;

import com.lostfound.project.dto.GuideSaveRequest;
import com.lostfound.project.dto.GuideVO;

import java.util.List;

/**
 * 办事指南/FAQ：前台公开列表 + 管理端维护（增删改、上下线、分类内排序）
 */
public interface GuideService {

    /**
     * 上线指南（status=1，分类升序 + sortOrder 升序），供 /guide 公开页与预设问题使用
     */
    List<GuideVO> listOnline(String category);

    /**
     * 管理端全量列表（含下线），支持分类/关键词/状态筛选
     */
    List<GuideVO> adminList(String category, String keyword, Integer status);

    /**
     * 新增（问题与答案过敏感词校验；sortOrder 为空追加到分类末尾）
     */
    GuideVO create(GuideSaveRequest request);

    /**
     * 编辑（分类变更时 sortOrder 重排到目标分类末尾，避免跨类错序）
     */
    GuideVO update(Long id, GuideSaveRequest request);

    void delete(Long id);

    /**
     * 上线/下线（下线后前台与 AI 助手检索即刻不可见）
     */
    GuideVO setStatus(Long id, Integer status);

    /**
     * 分类内上移/下移（与相邻条目交换顺序，重写该分类 sortOrder 保证唯一有序）
     */
    List<GuideVO> move(Long id, String direction);
}
