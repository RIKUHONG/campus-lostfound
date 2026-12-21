package com.lostfound.project.dto;

import com.fasterxml.jackson.databind.JsonNode;
import lombok.Data;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * 证件核验留痕（claim.credential_check JSON 结构，仅证件卡类认领产生）
 * 核验人 / 学号 / 姓名 / 一致性结论 / 时间，落库后不可修改，供招领处核验记录页查询
 */
@Data
public class CredentialCheck {

    private static final DateTimeFormatter TIME_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    /** 核验人用户ID */
    private Long verifierId;

    /** 核验人姓名（登录态昵称） */
    private String verifierName;

    /** 申请人报称的学号/工号 */
    private String studentNo;

    /** 卡面/报称姓名 */
    private String name;

    /** 报称信息与卡面是否一致 */
    private Boolean consistent;

    /** 核验补充说明 */
    private String conclusion;

    /** 核验时间（yyyy-MM-dd HH:mm:ss） */
    private String checkTime;

    public static CredentialCheck of(JsonNode node) {
        CredentialCheck check = new CredentialCheck();
        if (node == null || !node.isObject()) {
            return null;
        }
        check.setVerifierId(node.path("verifierId").asLong(0) == 0 ? null : node.path("verifierId").asLong());
        check.setVerifierName(text(node, "verifierName"));
        check.setStudentNo(text(node, "studentNo"));
        check.setName(text(node, "name"));
        JsonNode consistent = node.get("consistent");
        check.setConsistent(consistent == null || consistent.isNull() ? null : consistent.asBoolean());
        check.setConclusion(text(node, "conclusion"));
        check.setCheckTime(text(node, "checkTime"));
        return check;
    }

    public static CredentialCheck build(Long verifierId, String verifierName,
                                        ClaimAuditRequest.CredentialMark mark) {
        CredentialCheck check = new CredentialCheck();
        check.setVerifierId(verifierId);
        check.setVerifierName(verifierName);
        check.setStudentNo(mark.getStudentNo());
        check.setName(mark.getName());
        check.setConsistent(mark.getConsistent());
        check.setConclusion(mark.getConclusion());
        check.setCheckTime(LocalDateTime.now().format(TIME_FORMAT));
        return check;
    }

    private static String text(JsonNode node, String field) {
        JsonNode value = node.get(field);
        if (value == null || value.isNull() || !value.isValueNode()) {
            return null;
        }
        String text = value.asText();
        return text.isBlank() ? null : text.trim();
    }
}
