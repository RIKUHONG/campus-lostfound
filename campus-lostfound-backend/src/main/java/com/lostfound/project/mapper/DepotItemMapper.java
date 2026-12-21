package com.lostfound.project.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.lostfound.project.entity.DepotItem;
import org.apache.ibatis.annotations.Mapper;

/**
 * 实物台账数据访问层
 */
@Mapper
public interface DepotItemMapper extends BaseMapper<DepotItem> {

}
