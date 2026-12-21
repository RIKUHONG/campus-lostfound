package com.lostfound.project.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.lostfound.project.entity.Location;
import org.apache.ibatis.annotations.Mapper;

/**
 * 地点字典数据访问层
 */
@Mapper
public interface LocationMapper extends BaseMapper<Location> {

}
