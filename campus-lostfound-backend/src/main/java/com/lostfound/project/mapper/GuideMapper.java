package com.lostfound.project.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.lostfound.project.entity.Guide;
import org.apache.ibatis.annotations.Mapper;

/**
 * 办事指南数据访问层
 */
@Mapper
public interface GuideMapper extends BaseMapper<Guide> {

}
