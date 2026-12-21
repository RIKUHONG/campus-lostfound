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
 * 物品分类实体类（两级：大类/子类）
 */
@Data
@TableName("category")
public class Category implements Serializable {

    /**
     * 分类ID
     */
    @TableId(type = IdType.AUTO)
    private Long id;

    /**
     * 父分类ID（0-顶级大类）
     */
    private Long parentId;

    /**
     * 分类名称
     */
    private String name;

    /**
     * 排序号（越小越靠前）
     */
    private Integer sortOrder;

    /**
     * 证件卡类标记（1-证件卡类：校园卡/身份证/银行卡等，需脱敏展示与招领处核验）
     * 注意：sensitive 为 MySQL 8 保留字，列名必须反引号转义，否则生成的 SELECT/INSERT 语法报错
     */
    @TableField("`sensitive`")
    private Integer sensitive;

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
