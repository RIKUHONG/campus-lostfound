package com.lostfound.project.utils;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 证件卡类信息展示侧脱敏工具
 * 规则（开发清单 TASK005/007/008）：卡号等连续数字保留前 4 后 4、中间固定 4 个 *（不足 8 位全脱敏为 ****，
 * 4 位及以下短数字如年份、楼层不处理）；姓名保留姓 + **。
 * 数据库始终存原文，脱敏只发生在返回 DTO 层（列表/详情共用），staff 核验原文可见性由 TASK012 实现。
 */
public final class SensitiveUtils {

    public static final String CREDENTIAL_PUBLIC_DESCRIPTION =
            "证件详细信息仅供本人及工作人员核验，请失主本人到失物招领处人工核验认领。";

    private static final String MASK = "****";

    /** 5 位及以上连续数字视为卡号/证件号/手机号等敏感数字串 */
    private static final Pattern DIGITS = Pattern.compile("\\d{5,}");

    /** 常见登记格式中的姓名引导词（"姓名：张三"、"持卡人:李四"），姓名后需紧跟标点/空白/结尾 */
    private static final Pattern NAME_WITH_PREFIX = Pattern.compile(
            "((?:姓名|持卡人|卡主|联系人|失主)[\\s:：]{1,3})([\\u4e00-\\u9fa5]{2,4})(?=[，。,.;；!！?？、\\s]|$)");

    private SensitiveUtils() {
    }

    /**
     * 证件原图可能含姓名、学号，公开 DTO 不返回原图地址，前端使用分类占位图。
     * 未经可靠逐图脱敏的照片不能作为公开封面或推荐缩略图；本人和内部核验仍可查看原图。
     */
    public static List<String> imagesForDisplay(List<String> images, boolean sensitive, boolean originalAllowed) {
        return sensitive && !originalAllowed ? List.of() : images;
    }

    /** 公开证件不尝试猜测裸姓名的位置，标题仅使用受控分类名及业务类型。 */
    public static String publicCredentialTitle(String categoryName, boolean lostItem) {
        String category = categoryName == null || categoryName.isBlank() ? "证件卡类" : categoryName;
        return category + (lostItem ? " · 寻物信息" : " · 招领信息");
    }

    /**
     * 文本级脱敏：依次处理姓名登记格式与连续数字串，未命中任何规则时原样返回
     */
    public static String maskText(String text) {
        if (text == null || text.isEmpty()) {
            return text;
        }
        String masked = maskNamesWithPrefix(text);
        return maskDigits(masked);
    }

    /**
     * 卡号/证件号脱敏：8 位及以上保留前 4 后 4、中间固定 ****；
     * 5~7 位全脱敏为 ****（不暴露长度）；4 位及以下视为普通短数字原样返回
     */
    public static String maskCard(String digits) {
        if (digits == null) {
            return null;
        }
        String value = digits.trim();
        if (value.length() < 5) {
            return value;
        }
        if (value.length() >= 8) {
            return value.substring(0, 4) + MASK + value.substring(value.length() - 4);
        }
        return MASK;
    }

    /**
     * 姓名脱敏：保留第一个字 + **（单字姓名原样返回）
     */
    public static String maskName(String name) {
        if (name == null || name.length() < 2) {
            return name;
        }
        return name.charAt(0) + "**";
    }

    /**
     * 对文本中所有连续数字串（5 位起）逐段脱敏
     */
    private static String maskDigits(String text) {
        Matcher matcher = DIGITS.matcher(text);
        StringBuilder builder = new StringBuilder();
        while (matcher.find()) {
            matcher.appendReplacement(builder, Matcher.quoteReplacement(maskCard(matcher.group())));
        }
        matcher.appendTail(builder);
        return builder.toString();
    }

    private static String maskNamesWithPrefix(String text) {
        Matcher matcher = NAME_WITH_PREFIX.matcher(text);
        StringBuilder builder = new StringBuilder();
        while (matcher.find()) {
            matcher.appendReplacement(builder,
                    Matcher.quoteReplacement(matcher.group(1) + matcher.group(2).charAt(0) + "**"));
        }
        matcher.appendTail(builder);
        return builder.toString();
    }

    /**
     * 单测式自验：脱敏规则断言（main 方法直接运行，失败以非 0 退出码结束）
     */
    public static void main(String[] args) {
        int passed = 0;
        List<String> failures = new ArrayList<>();

        passed += check(failures, "6222****1234".equals(maskCard("6222021234561234")), "16 位卡号保留前4后4");
        passed += check(failures, "1381****5678".equals(maskCard("13812345678")), "11 位手机号保留前4后4");
        passed += check(failures, "3301****123X".equals(maskCard("33010620000101123X")), "18 位身份证前4后4（尾号X保留）");
        passed += check(failures, MASK.equals(maskCard("12345")), "5 位数字全脱敏");
        passed += check(failures, MASK.equals(maskCard("1234567")), "7 位数字全脱敏");
        passed += check(failures, "2026".equals(maskCard("2026")), "4 位数字原样返回");
        passed += check(failures, maskCard(null) == null, "maskCard null 安全");
        passed += check(failures, maskCard("").isEmpty(), "maskCard 空串安全");

        passed += check(failures, "张**".equals(maskName("张三丰")), "姓名保留姓");
        passed += check(failures, "李**".equals(maskName("李四")), "两字姓名保留姓");
        passed += check(failures, "王".equals(maskName("王")), "单字姓名原样返回");

        String text1 = "在图书馆捡到校园卡一张，卡号 2101234321，姓名：张三，请到招领处认领";
        String masked1 = maskText(text1);
        passed += check(failures, masked1.contains("2101****4321"), "文本中卡号脱敏");
        passed += check(failures, masked1.contains("姓名：张**"), "文本中登记姓名脱敏");
        passed += check(failures, !masked1.contains("张三"), "文本中姓名不再出现");

        String text2 = "2026年11月5日在三楼自习区拾获银行卡，卡号6222021234561234";
        String masked2 = maskText(text2);
        passed += check(failures, masked2.startsWith("2026年11月5日"), "年份日期等短数字不误伤");
        passed += check(failures, masked2.contains("卡号6222****1234"), "紧贴文字的卡号脱敏");

        String text3 = "持卡人:李某某，丢失了身份证";
        String masked3 = maskText(text3);
        passed += check(failures, masked3.contains("持卡人:李**"), "英文冒号引导的姓名脱敏");
        passed += check(failures, !masked3.contains("李某某"), "三字姓名不再出现");

        // 同一文本多段数字与姓名并存，验证正则替换不串位
        String text4 = "学号 2023010101，电话 13912345678，联系人：王小明";
        String masked4 = maskText(text4);
        passed += check(failures, masked4.contains("2023****0101") && masked4.contains("1391****5678")
                && masked4.contains("联系人：王**"), "多段敏感信息一次全部脱敏");

        passed += check(failures, maskText(null) == null, "maskText null 安全");
        passed += check(failures, "普通描述没有敏感内容".equals(maskText("普通描述没有敏感内容")), "无命中原样返回");

        if (failures.isEmpty()) {
            System.out.println("[SensitiveUtils] 全部 " + passed + " 项自验通过");
        } else {
            failures.forEach(f -> System.err.println("[SensitiveUtils] 自验失败: " + f));
            System.exit(1);
        }
    }

    private static int check(List<String> failures, boolean ok, String name) {
        if (!ok) {
            failures.add(name);
        }
        return ok ? 1 : 0;
    }
}
