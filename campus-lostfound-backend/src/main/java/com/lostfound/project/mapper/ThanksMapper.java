package com.lostfound.project.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.lostfound.project.entity.Thanks;
import org.apache.ibatis.annotations.Mapper;

/**
 * 感谢评价数据访问层
 */
@Mapper
public interface ThanksMapper extends BaseMapper<Thanks> {

}
