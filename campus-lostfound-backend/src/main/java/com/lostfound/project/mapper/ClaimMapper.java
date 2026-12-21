package com.lostfound.project.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.lostfound.project.entity.Claim;
import org.apache.ibatis.annotations.Mapper;

/**
 * 认领申请数据访问层
 */
@Mapper
public interface ClaimMapper extends BaseMapper<Claim> {

}
