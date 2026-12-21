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
 * 寻物启事实体类
 */
@Data
@TableName("lost_item")
public class LostItem implements Serializable {

    /**
     * 寻物ID
     */
    @TableId(type = IdType.AUTO)
    private Long id;

    /**
     * 标题
     */
    private String title;

    /**
     * 物品分类ID
     */
    private Long categoryId;

    /**
     * 发布者用户ID（失主）
     */
    private Long userId;

    /**
     * 图片URL数组JSON
     */
    private String images;

    /**
     * AI 视觉识别特征JSON
     */
    private String aiFeatures;

    /**
     * 详细描述
     */
    private String description;

    /**
     * 丢失时间
     */
    private LocalDateTime lostTime;

    /**
     * 丢失地点ID（或最后可能出现地点）
     */
    private Long locationId;

    /**
     * 地点补充说明
     */
    private String locationDetail;

    /**
     * 状态（0-待审核, 1-寻找中, 2-已找到, 3-已关闭）
     */
    private Integer status;

    /**
     * 命中关联的招领ID（已找到时回写）
     */
    private Long matchedFoundId;

    /**
     * 审核人用户ID
     */
    private Long auditUserId;

    /**
     * 审核时间
     */
    private LocalDateTime auditTime;

    /**
     * 驳回理由
     */
    private String rejectReason;

    /**
     * 关闭原因
     */
    private String closeReason;

    /**
     * 浏览量
     */
    private Integer viewCount;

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
