package com.lostfound.project.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 仲裁留痕条目（claim.arb_record JSON 数组元素，可多条追加）
 * 结论动作：award 判定归属 / close 关闭双方；time 存 yyyy-MM-dd HH:mm:ss 字符串便于直读
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ArbRecordEntry {

    /** award 判定归属 / close 关闭双方 */
    private String result;

    private String resultLabel;

    /** 仲裁说明（必填） */
    private String note;

    private Long operatorId;

    private String operatorName;

    /** 操作时间 yyyy-MM-dd HH:mm:ss */
    private String time;

    /** 判定归属时的目标认领单（关闭双方时为空） */
    private Long targetClaimId;

    private String targetClaimNo;

    private String targetApplicant;
}
