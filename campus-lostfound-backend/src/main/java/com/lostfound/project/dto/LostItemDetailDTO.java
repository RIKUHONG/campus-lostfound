package com.lostfound.project.dto;

import lombok.Data;
import lombok.EqualsAndHashCode;

import java.util.List;

/**
 * 寻物详情 DTO（证件卡类 title/description 脱敏；ai_features 结构化返回，不透出原始 JSON 文本）
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class LostItemDetailDTO extends LostItemDTO {

    /** 详细描述（证件卡类脱敏后） */
    private String description;

    private List<String> images;

    /** AI 识别特征快照（发布时录入，未识别为 null） */
    private VisionResult aiFeatures;

    /** 已找到时命中的招领 ID（前端跳转关联招领详情） */
    private Long matchedFoundId;

    /** 相似物品推荐（同类别、丢失时间 ±14 天、同校区优先取 6 条，无推荐为空列表） */
    private List<LostItemDTO> similarItems;

    private Publisher publisher;

    @Data
    public static class Publisher {

        private Long userId;

        private String nickname;

        private String avatar;
    }
}
