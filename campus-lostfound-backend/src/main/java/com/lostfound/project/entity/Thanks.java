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
 * 感谢评价实体类（归还完成后双方向各一次）
 */
@Data
@TableName("thanks")
public class Thanks implements Serializable {

    /**
     * 感谢ID
     */
    @TableId(type = IdType.AUTO)
    private Long id;

    /**
     * 关联认领申请ID
     */
    private Long claimId;

    /**
     * 感谢发起人用户ID
     */
    private Long fromUserId;

    /**
     * 被感谢人用户ID
     */
    private Long toUserId;

    /**
     * 感谢方向（thanks_to_owner-致失主, thanks_to_finder-致拾获方）
     */
    private String direction;

    /**
     * 感谢内容
     */
    private String content;

    /**
     * 评分 1-5
     */
    private Integer rating;

    /**
     * 精选（1-上感谢墙精选区）
     */
    private Integer featured;

    /**
     * 隐藏（1-违规内容前台不可见）
     */
    private Integer hidden;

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
