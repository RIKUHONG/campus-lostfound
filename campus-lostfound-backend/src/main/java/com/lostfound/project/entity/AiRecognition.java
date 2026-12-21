package com.lostfound.project.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * AI 视觉识别记录实体类（每次调用无论成败均落库，供匹配增强与调用统计）
 */
@Data
@TableName("ai_recognition")
public class AiRecognition implements Serializable {

    /**
     * 识别记录ID
     */
    @TableId(type = IdType.AUTO)
    private Long id;

    /**
     * 发起用户ID
     */
    private Long userId;

    /**
     * 业务类型（found-拾获招领, lost-寻物启事, depot-台账入库）
     */
    private String bizType;

    /**
     * 原图URL
     */
    private String imageUrl;

    /**
     * 视觉模型名称
     */
    private String model;

    /**
     * 模型原始输出
     */
    private String rawOutput;

    /**
     * 解析后结构化JSON
     */
    private String parsedJson;

    /**
     * 识别耗时（毫秒）
     */
    private Integer durationMs;

    /**
     * 状态（success-成功, failed-失败）
     */
    private String status;

    /**
     * 失败原因（含解析失败的原始输出摘要）
     */
    private String errorMsg;

    /**
     * 创建时间
     */
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    /**
     * 更新时间
     */
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;

    /**
     * 是否删除 (0-未删除, 1-已删除)
     */
    @TableLogic
    private Integer deleted = 0;

    private static final long serialVersionUID = 1L;
}
