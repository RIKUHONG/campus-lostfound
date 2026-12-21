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
 * 办事指南/FAQ实体类
 */
@Data
@TableName("guide")
public class Guide implements Serializable {

    /**
     * 指南ID
     */
    @TableId(type = IdType.AUTO)
    private Long id;

    /**
     * 分类（publish-发布, claim-认领, credential-证件类, overdue-逾期处理, material-认领材料, other-其他）
     */
    private String category;

    /**
     * 问题
     */
    private String question;

    /**
     * 答案（富文本）
     */
    private String answer;

    /**
     * 排序号（越小越靠前）
     */
    private Integer sortOrder;

    /**
     * 状态（1-上线, 0-下线）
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
