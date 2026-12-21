package com.lostfound.project.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.lostfound.project.entity.LostItem;
import org.apache.ibatis.annotations.Mapper;

/**
 * 寻物启事数据访问层
 */
@Mapper
public interface LostItemMapper extends BaseMapper<LostItem> {

}
