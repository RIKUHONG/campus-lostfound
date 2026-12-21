package com.lostfound.project.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.lostfound.project.entity.Notification;
import org.apache.ibatis.annotations.Mapper;

/**
 * 站内消息数据访问层
 */
@Mapper
public interface NotificationMapper extends BaseMapper<Notification> {

}
