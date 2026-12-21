package com.lostfound.project.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.lostfound.project.entity.Category;
import org.apache.ibatis.annotations.Mapper;

/**
 * 物品分类数据访问层
 */
@Mapper
public interface CategoryMapper extends BaseMapper<Category> {

}
