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
 * 地点字典实体类（两级：校区 → 建筑/区域）
 */
@Data
@TableName("location")
public class Location implements Serializable {

    /**
     * 地点ID
     */
    @TableId(type = IdType.AUTO)
    private Long id;

    /**
     * 父地点ID（0-顶级校区）
     */
    private Long parentId;

    /**
     * 地点名称
     */
    private String name;

    /**
     * 类型（campus-校区, building-建筑, zone-区域）
     */
    private String type;

    /**
     * 排序号（越小越靠前）
     */
    private Integer sortOrder;

    /**
     * 状态（1-启用, 0-停用）
     */
    private Integer status;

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
