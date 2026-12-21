package com.lostfound.project.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.lostfound.project.entity.FoundItem;
import org.apache.ibatis.annotations.Mapper;

/**
 * 拾获招领信息数据访问层
 */
@Mapper
public interface FoundItemMapper extends BaseMapper<FoundItem> {

}
