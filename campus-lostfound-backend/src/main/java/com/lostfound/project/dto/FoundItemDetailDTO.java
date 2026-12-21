package com.lostfound.project.dto;

import lombok.Data;
import lombok.EqualsAndHashCode;

import java.util.List;

/**
 * 招领详情 DTO（证件卡类 title/description 脱敏；ai_features 结构化返回，不透出原始 JSON 文本）
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class FoundItemDetailDTO extends FoundItemDTO {

    /** 详细描述（证件卡类脱敏后） */
    private String description;

    private List<String> images;

    /** AI 识别特征快照（发布时 VisionRecognizer 录入，未识别为 null） */
    private VisionResult aiFeatures;

    /** 来源（user-用户发布, staff-招领处实物入库） */
    private String source;

    /** 相似物品推荐（同类别、拾获时间 ±14 天、同校区优先取 6 条，无推荐为空列表） */
    private List<FoundItemDTO> similarItems;

    /** 招领处代管台账信息（关联实物入库时返回，保管位置脱敏） */
    private DepotInfo depot;

    private Publisher publisher;

    @Data
    public static class DepotInfo {

        /** 台账编号（如 LF20260101001） */
        private String depotNo;

        /** 保管位置（脱敏展示，如 A柜-***） */
        private String storageLocation;
    }

    @Data
    public static class Publisher {

        private Long userId;

        private String nickname;

        private String avatar;
    }
}
