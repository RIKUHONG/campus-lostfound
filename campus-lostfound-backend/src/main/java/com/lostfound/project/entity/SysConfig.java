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
 * 平台参数实体类（匹配推送阈值/台账逾期天数等，按 key 读写）
 */
@Data
@TableName("sys_config")
public class SysConfig implements Serializable {

    /**
     * 参数ID
     */
    @TableId(type = IdType.AUTO)
    private Long id;

    /**
     * 参数键（唯一，如 match.push.threshold / depot.overdue.days）
     */
    private String configKey;

    /**
     * 参数值
     */
    private String configValue;

    /**
     * 参数说明
     */
    private String description;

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
