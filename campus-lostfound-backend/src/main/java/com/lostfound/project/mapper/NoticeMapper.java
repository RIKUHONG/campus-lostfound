package com.lostfound.project.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.lostfound.project.entity.Notice;
import org.apache.ibatis.annotations.Mapper;

/**
 * 公告通知数据访问层
 */
@Mapper
public interface NoticeMapper extends BaseMapper<Notice> {

}
