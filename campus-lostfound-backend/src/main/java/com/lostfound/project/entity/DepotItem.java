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
 * 实物台账实体类（staff 保管实物，入库自动关联招领信息）
 */
@Data
@TableName("depot_item")
public class DepotItem implements Serializable {

    /**
     * 台账ID
     */
    @TableId(type = IdType.AUTO)
    private Long id;

    /**
     * 台账编号（LF+日期+序号，如 LF20260101001）
     */
    private String depotNo;

    /**
     * 关联招领信息ID
     */
    private Long foundItemId;

    /**
     * 物品分类ID
     */
    private Long categoryId;

    /**
     * 物品名称
     */
    private String itemName;

    /**
     * 照片URL数组JSON
     */
    private String images;

    /**
     * 保管位置（如 A柜-03格）
     */
    private String storageLocation;

    /**
     * 保管人用户ID（staff）
     */
    private Long keeperUserId;

    /**
     * 入库时间
     */
    private LocalDateTime inboundTime;

    /**
     * 领出时间
     */
    private LocalDateTime outboundTime;

    /**
     * 状态（0-在库, 1-已领出, 2-逾期上交）
     */
    private Integer status;

    /**
     * 领出关联的认领申请ID
     */
    private Long claimId;

    /**
     * 备注（外观/封存情况等）
     */
    private String remark;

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
