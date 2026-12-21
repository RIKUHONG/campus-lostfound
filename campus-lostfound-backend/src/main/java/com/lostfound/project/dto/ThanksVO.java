package com.lostfound.project.dto;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 感谢评价行（我的感谢 / 感谢墙共用）
 * 证件卡类物品标题在展示侧脱敏（库中存原文）
 */
@Data
public class ThanksVO {

    private Long id;

    private Long claimId;

    /** thanks_to_finder 致拾获方 / thanks_to_owner 致失主 */
    private String direction;

    private String directionLabel;

    private String content;

    /** 1-5 星 */
    private Integer rating;

    /** 精选标识（感谢墙小角标，不上大色块） */
    private Boolean featured;

    /** 隐藏标识（违规内容，前台不可见；仅管理端运营视角返回） */
    private Boolean hidden;

    private LocalDateTime createTime;

    private UserBriefVO fromUser;

    private UserBriefVO toUser;

    private ClaimBriefVO claim;

    @Data
    public static class UserBriefVO {

        private Long userId;

        private String nickname;

        private String avatar;

        /** user / staff / admin（staff 显示"失物招领处"） */
        private String role;
    }

    @Data
    public static class ClaimBriefVO {

        private String claimNo;

        private Long foundItemId;

        /** 证件卡类对非 staff 展示侧脱敏 */
        private String foundTitle;
    }
}
