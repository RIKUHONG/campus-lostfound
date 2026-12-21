package com.lostfound.project.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.lostfound.project.entity.MatchRecord;
import org.apache.ibatis.annotations.Mapper;

/**
 * 匹配记录数据访问层
 */
@Mapper
public interface MatchRecordMapper extends BaseMapper<MatchRecord> {

}
