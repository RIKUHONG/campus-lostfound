package com.lostfound.project.utils;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * 轻量敏感词表与命中检查（脚手架无独立敏感词组件，按 docs 规范自建）
 * 供发布标题/描述、认领描述、感谢内容、公告等业务复用：
 * 发布侧拦截用 {@link #findFirst}（返回命中词用于提示），审核高亮等场景用 {@link #findAll}。
 */
public final class SensitiveWords {

    private static final List<String> WORDS = List.of(
            // 涉赌
            "赌博", "博彩", "赌资", "下注", "押注", "开盘收注", "六合彩", "赌局",
            // 涉黄
            "色情", "淫秽", "招嫖", "援交", "一夜情", "裸聊",
            // 涉毒
            "毒品", "吸毒", "贩毒", "冰毒", "大麻", "摇头丸", "罂粟",
            // 涉暴涉恐
            "枪支", "弹药", "炸药", "雷管", "管制刀具", "凶杀", "砍杀", "爆炸物",
            // 涉诈与非法经营
            "诈骗", "传销", "洗钱", "刷单", "高利贷", "裸贷", "套现", "办假证",
            "假发票", "代开发票", "刻章办证", "身份证代办", "银行卡收购",
            // 其他违禁
            "邪教", "自杀教唆", "人口买卖", "器官买卖"
    );

    private SensitiveWords() {
    }

    /**
     * 首个命中词（按词表顺序，同段多命中时返回先登记的词），未命中返回 null
     */
    public static String findFirst(String text) {
        if (text == null || text.isBlank()) {
            return null;
        }
        for (String word : WORDS) {
            if (text.contains(word)) {
                return word;
            }
        }
        return null;
    }

    /**
     * 全部命中词（去重），未命中返回空列表
     */
    public static List<String> findAll(String text) {
        Set<String> hits = new LinkedHashSet<>();
        if (text != null && !text.isBlank()) {
            for (String word : WORDS) {
                if (text.contains(word)) {
                    hits.add(word);
                }
            }
        }
        return new ArrayList<>(hits);
    }

    /**
     * 多段文本合并检查（如标题 + 描述），任一命中即返回该词
     */
    public static String findFirst(String... texts) {
        for (String text : texts) {
            String hit = findFirst(text);
            if (hit != null) {
                return hit;
            }
        }
        return null;
    }

    /**
     * 单测式自验：命中规则断言（main 方法直接运行，失败以非 0 退出码结束）
     */
    public static void main(String[] args) {
        int passed = 0;
        List<String> failures = new ArrayList<>();

        passed += check(failures, "赌博".equals(findFirst("在宿舍捡到赌博道具")), "命中赌博");
        passed += check(failures, findFirst("捡到一把蓝色雨伞") == null, "正常描述不误伤");
        passed += check(failures, findFirst("") == null, "空串返回 null");
        passed += check(failures, findFirst((String) null) == null, "null 返回 null");

        String hit = findFirst("标题", "描述里出现 毒品 两个字");
        passed += check(failures, "毒品".equals(hit), "多段文本合并检查");

        List<String> all = findAll("该描述同时含有赌博和色情内容");
        passed += check(failures, all.size() == 2 && all.contains("赌博") && all.contains("色情"), "findAll 去重命中");
        passed += check(failures, findAll("正常内容").isEmpty(), "findAll 未命中返回空列表");

        if (failures.isEmpty()) {
            System.out.println("[SensitiveWords] 全部 " + passed + " 项自验通过");
        } else {
            failures.forEach(f -> System.err.println("[SensitiveWords] 自验失败: " + f));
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
