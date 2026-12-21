package com.lostfound.project.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.FieldStrategy;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 匹配记录实体类（(招领,寻物) 对唯一，重复分析直接复用）
 */
@Data
@TableName("match_record")
public class MatchRecord implements Serializable {

    /**
     * 匹配记录ID
     */
    @TableId(type = IdType.AUTO)
    private Long id;

    /**
     * 招领信息ID
     */
    private Long foundItemId;

    /**
     * 寻物启事ID
     */
    private Long lostItemId;

    /**
     * 匹配总分 0-100
     */
    private Integer totalScore;

    /**
     * 四维得分JSON（category/time/location/feature）
     */
    private String dimensionScores;

    /**
     * 各维度依据JSON（引用双方真实字段）
     */
    private String reasons;

    /**
     * 疑点列表JSON（特征冲突需线下核验项）
     */
    private String doubts;

    /**
     * 状态（0-待分析, 1-已完成；失败停留 0 记 error_msg 可重试）
     */
    private Integer status;

    /**
     * 打分模型
     */
    private String model;

    /**
     * 分析耗时（毫秒）
     */
    private Integer duration;

    /**
     * 完成分析时间
     */
    private LocalDateTime analyzeTime;

    /**
     * 失败原因留痕（重试成功后置空，需随更新写 null 清除）
     */
    @TableField(updateStrategy = FieldStrategy.IGNORED)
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
