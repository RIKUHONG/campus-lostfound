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
 * 拾获招领信息实体类
 */
@Data
@TableName("found_item")
public class FoundItem implements Serializable {

    /**
     * 招领ID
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
     * 发布者用户ID（拾获人或代管staff）
     */
    private Long userId;

    /**
     * 来源（user-用户发布, staff-招领处实物入库）
     */
    private String source;

    /**
     * 关联实物台账ID（staff 入库时回写）
     */
    private Long depotItemId;

    /**
     * 图片URL数组JSON，如 ["url1","url2"]
     */
    private String images;

    /**
     * AI 视觉识别特征JSON（发布时识别结果快照）
     */
    private String aiFeatures;

    /**
     * 详细描述
     */
    private String description;

    /**
     * 拾获时间
     */
    private LocalDateTime pickupTime;

    /**
     * 拾获地点ID（location.id）
     */
    private Long locationId;

    /**
     * 地点补充说明（如 三楼自习区靠窗座位）
     */
    private String locationDetail;

    /**
     * 状态（0-待审核, 1-招领中, 2-待认领, 3-已归还, 4-已关闭）
     */
    private Integer status;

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
     * 关闭原因（违规下架/主动关闭/实物逾期上交）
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
