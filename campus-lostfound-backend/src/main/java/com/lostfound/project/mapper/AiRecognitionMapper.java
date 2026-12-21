package com.lostfound.project.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.lostfound.project.entity.AiRecognition;
import org.apache.ibatis.annotations.Mapper;

/**
 * AI视觉识别记录数据访问层
 */
@Mapper
public interface AiRecognitionMapper extends BaseMapper<AiRecognition> {

}
