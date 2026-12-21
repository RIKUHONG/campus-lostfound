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
 * 师生身份档案实体类（sys_user 扩展表，1:1）
 */
@Data
@TableName("user_profile")
public class UserProfile implements Serializable {

    /**
     * 档案ID
     */
    @TableId(type = IdType.AUTO)
    private Long id;

    /**
     * 关联用户ID（sys_user.id）
     */
    private Long userId;

    /**
     * 学号/工号
     */
    private String studentNo;

    /**
     * 院系/部门
     */
    private String department;

    /**
     * 联系电话
     */
    private String contactPhone;

    /**
     * 领取地址（约定归还时使用）
     */
    private String address;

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
