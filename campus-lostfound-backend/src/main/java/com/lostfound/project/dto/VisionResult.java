package com.lostfound.project.dto;

import com.fasterxml.jackson.databind.JsonNode;
import lombok.Data;

import java.util.ArrayList;
import java.util.List;

/**
 * 视觉识别结构化结果（模型输出 JSON 解析后承载）
 * 字段缺失/类型不符时逐字段置 null，不整体失败
 */
@Data
public class VisionResult {

    /** 分类名（模型输出，"大类-子类" 或单名，如"电子设备-耳机"） */
    private String categoryName;

    /** 主色 */
    private String color;

    /** 品牌 */
    private String brand;

    /** 型号 */
    private String model;

    /** 外观风格特征（如 白色 / 无线 / 入耳式） */
    private List<String> styleFeatures;

    /** 独有辨识特征（如 磨损、贴纸、挂饰） */
    private List<String> distinctFeatures;

    /** 价值区间（如 100-300 元） */
    private String valueRange;

    /** 一句话描述 */
    private String summary;

    /**
     * 从解析后的 JSON 节点容错构建：单字段异常只影响该字段
     */
    public static VisionResult of(JsonNode node) {
        VisionResult result = new VisionResult();
        if (node == null || !node.isObject()) {
            return result;
        }
        result.setCategoryName(text(node, "categoryName"));
        result.setColor(text(node, "color"));
        result.setBrand(text(node, "brand"));
        result.setModel(text(node, "model"));
        result.setStyleFeatures(textList(node, "styleFeatures"));
        result.setDistinctFeatures(textList(node, "distinctFeatures"));
        result.setValueRange(text(node, "valueRange"));
        result.setSummary(text(node, "summary"));
        return result;
    }

    /**
     * 是否解析出了任何有效内容（全空视为解析失败，防止伪造成功）
     */
    public boolean hasAnyContent() {
        return notBlank(categoryName) || notBlank(color) || notBlank(brand)
                || notBlank(model) || notBlank(valueRange) || notBlank(summary)
                || (styleFeatures != null && !styleFeatures.isEmpty())
                || (distinctFeatures != null && !distinctFeatures.isEmpty());
    }

    private static boolean notBlank(String value) {
        return value != null && !value.isBlank();
    }

    private static String text(JsonNode node, String field) {
        JsonNode value = node.get(field);
        if (value == null || value.isNull()) {
            return null;
        }
        if (value.isValueNode()) {
            String text = value.asText();
            return text.isBlank() ? null : text.trim();
        }
        if (value.isArray() && !value.isEmpty()) {
            // 数组形态的标量字段（如 color:["白色"]）取首项
            JsonNode first = value.get(0);
            return first != null && first.isValueNode() && !first.asText().isBlank()
                    ? first.asText().trim() : null;
        }
        return null;
    }

    private static List<String> textList(JsonNode node, String field) {
        JsonNode value = node.get(field);
        if (value == null || value.isNull()) {
            return null;
        }
        List<String> list = new ArrayList<>();
        if (value.isArray()) {
            value.forEach(item -> {
                if (item.isValueNode()) {
                    String text = item.asText();
                    if (!text.isBlank()) {
                        list.add(text.trim());
                    }
                }
            });
        } else if (value.isValueNode() && !value.asText().isBlank()) {
            // 模型偶发输出 "a、b，c" 形态，按常见分隔符拆分
            for (String part : value.asText().split("[、，,;；/\\|]")) {
                if (!part.isBlank()) {
                    list.add(part.trim());
                }
            }
        }
        return list.isEmpty() ? null : list;
    }
}
