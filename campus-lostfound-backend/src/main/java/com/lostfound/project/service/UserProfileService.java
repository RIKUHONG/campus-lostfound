package com.lostfound.project.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.lostfound.project.entity.User;
import com.lostfound.project.entity.UserProfile;

import java.util.List;
import java.util.Map;

/**
 * 师生身份档案服务（sys_user 扩展表，1:1）
 */
public interface UserProfileService extends IService<UserProfile> {

    /**
     * 获取档案，不存在则创建空档案（注册建档兜底）
     */
    UserProfile getOrCreateByUserId(Long userId);

    /**
     * 合并返回当前用户基本信息 + 师生身份档案
     */
    User getProfileDetail(Long userId);

    /**
     * 保存基本信息 + 师生身份档案（白名单字段，仅本人可改）
     */
    User updateProfileDetail(Long userId, User user);

    /**
     * 批量按用户ID查档案（管理端列表展示学号/院系用）
     */
    Map<Long, UserProfile> mapByUserIds(List<Long> userIds);

}
