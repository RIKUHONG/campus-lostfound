package com.lostfound.project.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.lostfound.project.entity.UserProfile;
import org.apache.ibatis.annotations.Mapper;

/**
 * 师生身份档案数据访问层
 */
@Mapper
public interface UserProfileMapper extends BaseMapper<UserProfile> {

}
