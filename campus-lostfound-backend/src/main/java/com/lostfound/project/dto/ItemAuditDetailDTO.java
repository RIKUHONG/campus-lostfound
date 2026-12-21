package com.lostfound.project.dto;

import lombok.Data;
import lombok.EqualsAndHashCode;

import java.util.List;

/**
 * 管理端审核详情预览 DTO（列表行基础上补齐描述原文、图片组、AI 识别特征）
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class ItemAuditDetailDTO extends ItemAuditDTO {

    /** 详细描述原文 */
    private String description;

    /** 图片全集（前端 el-image 预览组） */
    private List<String> images;

    /** AI 识别特征快照（未走识别为 null，前端展示"手动登记"） */
    private VisionResult aiFeatures;

    /** 关联实物台账 ID（staff 入库生成的招领才有值） */
    private Long depotItemId;

    /** 关联台账业务单号（LF 前缀，供审核页直读，避免只展示裸 ID） */
    private String depotNo;
}
