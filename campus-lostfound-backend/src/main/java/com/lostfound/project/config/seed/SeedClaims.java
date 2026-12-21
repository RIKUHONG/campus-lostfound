package com.lostfound.project.config.seed;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.lostfound.project.common.ClaimStatus;
import com.lostfound.project.common.DepotStatus;
import com.lostfound.project.common.NotifyType;
import com.lostfound.project.entity.Claim;
import com.lostfound.project.entity.DepotItem;
import com.lostfound.project.entity.FoundItem;
import com.lostfound.project.entity.Notification;
import com.lostfound.project.entity.Thanks;
import com.lostfound.project.mapper.ClaimMapper;
import com.lostfound.project.mapper.DepotItemMapper;
import com.lostfound.project.mapper.FoundItemMapper;
import com.lostfound.project.mapper.NotificationMapper;
import com.lostfound.project.mapper.ThanksMapper;
import com.lostfound.project.utils.JsonUtils;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;

/**
 * 认领申请（C1-C12）、实物台账（D1-D6）、感谢评价（T1-T8）种子数据。
 * 认领状态全覆盖（待验证/通过待归还/已归还/拒绝/被抢先关闭），
 * 证件类认领（C6 校园卡 / C8 银行卡）按真实流程带 credential_check 核验留痕，
 * C5 为"冒领被拒 + 争议仲裁"完整样例；全部通知措辞镜像 ClaimServiceImpl
 */
public class SeedClaims {

    private static final DateTimeFormatter NO_DATE = DateTimeFormatter.ofPattern("yyyyMMdd");
    private static final String BIZ_TYPE_CLAIM = "claim";
    private static final String CLOSE_REASON_PREEMPTED = "已被他人认领，申请自动关闭";
    private static final String SENSITIVE_TIP = "证件卡类认领需由失物招领处核验，请携带本人有效证件到失物招领处办理";
    private static final String THANKS_TO_FINDER = "thanks_to_finder";
    private static final String THANKS_TO_OWNER = "thanks_to_owner";

    private final ClaimMapper claimMapper;
    private final DepotItemMapper depotItemMapper;
    private final ThanksMapper thanksMapper;
    private final NotificationMapper notificationMapper;
    private final FoundItemMapper foundItemMapper;

    public SeedClaims(ClaimMapper claimMapper, DepotItemMapper depotItemMapper, ThanksMapper thanksMapper,
               NotificationMapper notificationMapper, FoundItemMapper foundItemMapper) {
        this.claimMapper = claimMapper;
        this.depotItemMapper = depotItemMapper;
        this.thanksMapper = thanksMapper;
        this.notificationMapper = notificationMapper;
        this.foundItemMapper = foundItemMapper;
    }

    public void seed(SeedContext ctx) {
        seedClaimC1(ctx);
        seedClaimC2C4(ctx);
        seedClaimC5(ctx);
        seedClaimC6(ctx);
        seedClaimC7C9(ctx);
        seedClaimC10(ctx);
        seedClaimC11C12(ctx);
        seedDepot(ctx);
        seedThanks(ctx);
    }

    // ---------------------------------------------------------------- C1 主链路样例（已归还 + 双向感谢上墙）

    private void seedClaimC1(SeedContext ctx) {
        long applicant = ctx.users.get("墨涵不摸鱼");
        long finder = ctx.users.get("雨凝不是雨");
        long foundId = ctx.found.get("F1");
        LocalDateTime applyTime = ctx.daysAgo(13, 9, 20);

        Claim c1 = claim(ctx, "C1", foundId, ctx.lost.get("L1"), applicant, applyTime, "000098",
                "右耳外壳有摔过的磨损划痕，充电盒背面原来贴了一张演唱会周边贴纸（撕掉后可能留残胶），"
                        + "耳机降噪设置里能看到我自定义的设备名 Cmh-Earbuds。");
        c1.setStatus(ClaimStatus.RETURNED);
        c1.setVerifyType("feature");
        c1.setVerifierUserId(finder);
        c1.setVerifyTime(ctx.daysAgo(12, 10, 5));
        c1.setAuditReason("贴纸残胶位置与描述一致，右耳磨损一致，核验通过");
        c1.setHandoverTime(ctx.daysAgo(12, 14, 30));
        c1.setReceiveTime(ctx.daysAgo(12, 14, 35));
        c1.setDispute(ClaimStatus.DISPUTE_NONE);
        save(ctx, "C1", c1);

        String title = "AirPods Pro 白色蓝牙耳机（右耳有磨损）";
        notifyCreate(ctx, c1, applicant, finder, "墨涵不摸鱼", title, false, true);
        notify(ctx, applicant, NotifyType.CLAIM, "认领验证已通过",
                "您对「%s」的认领申请已通过验证。核验意见：贴纸残胶位置与描述一致，右耳磨损一致，核验通过。"
                        .formatted(title) + "请与对方约定归还，并在认领中心完成交还双确认。",
                c1.getId(), ctx.daysAgo(12, 10, 5), true);
        notify(ctx, applicant, NotifyType.RETURN, "拾获方已确认交还",
                "「%s」拾获方已确认交还，请在现场收到物品后于认领中心点击\"确认收到\"，双方确认完成后归还流程结束。"
                        .formatted(title), c1.getId(), ctx.daysAgo(12, 14, 30), true);
        notifyReturnDone(ctx, c1, applicant, finder, title, ctx.daysAgo(12, 14, 35));
    }

    // ---------------------------------------------------------------- C2/C3/C4 待验证与通过待归还

    private void seedClaimC2C4(SeedContext ctx) {
        // C2 F12 头戴耳机：待验证（浩然同学不秃头 → 嘉旭的三分球）
        Claim c2 = claim(ctx, "C2", ctx.found.get("F12"), ctx.lost.get("L4"),
                ctx.users.get("浩然同学不秃头"), ctx.daysAgo(2, 9, 40), "000141",
                "耳机头梁内侧海绵有一道横向裂纹（之前被压过），左耳罩外侧有一道约 2cm 的划痕，"
                        + "耳罩可以旋转换向。蓝牙设备名 Feng-Ear。");
        c2.setStatus(ClaimStatus.PENDING);
        c2.setDispute(ClaimStatus.DISPUTE_NONE);
        save(ctx, "C2", c2);
        notifyCreate(ctx, c2, ctx.users.get("浩然同学不秃头"), ctx.users.get("嘉旭的三分球"), "浩然同学不秃头",
                "黑色头戴式蓝牙耳机", false, false);

        // C3 F8 保温杯：待验证（艺霖的观影手记 → Jiaxin要过专四）
        Claim c3 = claim(ctx, "C3", ctx.found.get("F8"), ctx.lost.get("L5"),
                ctx.users.get("艺霖的观影手记"), ctx.daysAgo(3, 10, 15), "000138",
                "杯盖顶部贴了一圈浅色防烫胶带，杯底边缘有个小凹痕，杯身下段有三道横向划痕。"
                        + "之前一直泡枸杞，打开能闻到淡淡枸杞味。");
        c3.setStatus(ClaimStatus.PENDING);
        c3.setDispute(ClaimStatus.DISPUTE_NONE);
        save(ctx, "C3", c3);
        notifyCreate(ctx, c3, ctx.users.get("艺霖的观影手记"), ctx.users.get("Jiaxin要过专四"), "艺霖的观影手记",
                "膳魔师墨绿色保温杯", false, false);

        // C4 F15 自行车钥匙：验证通过待归还（运豪的公路车 → 俊逸在改bug）
        long applicant = ctx.users.get("运豪的公路车");
        Claim c4 = claim(ctx, "C4", ctx.found.get("F15"), ctx.lost.get("L14"),
                applicant, ctx.daysAgo(4, 8, 50), "000126",
                "钥匙环上缠了一圈蓝色电工胶带（缠了两层），折叠钥匙展开有点松，"
                        + "齿口有一颗明显的深齿。");
        c4.setStatus(ClaimStatus.VERIFIED);
        c4.setVerifyType("feature");
        c4.setVerifierUserId(ctx.users.get("俊逸在改bug"));
        c4.setVerifyTime(ctx.daysAgo(3, 15, 20));
        c4.setAuditReason("蓝色胶带标记与描述一致，钥匙齿形描述详细，核验通过");
        c4.setDispute(ClaimStatus.DISPUTE_NONE);
        save(ctx, "C4", c4);
        String title = "捷安特自行车钥匙";
        notifyCreate(ctx, c4, applicant, ctx.users.get("俊逸在改bug"), "运豪的公路车", title, false, true);
        notify(ctx, applicant, NotifyType.CLAIM, "认领验证已通过",
                "您对「%s」的认领申请已通过验证。核验意见：%s。请与对方约定归还，并在认领中心完成交还双确认。"
                        .formatted(title, "蓝色胶带标记与描述一致，钥匙齿形描述详细，核验通过"),
                c4.getId(), ctx.daysAgo(3, 15, 20), true);
    }

    // ---------------------------------------------------------------- C5 冒领被拒 + 争议仲裁

    private void seedClaimC5(SeedContext ctx) {
        long applicant = ctx.users.get("立扬在画电路");
        long finder = ctx.users.get("雨桐的英语笔记");
        Claim c5 = claim(ctx, "C5", ctx.found.get("F2"), ctx.lost.get("L6"),
                applicant, ctx.daysAgo(11, 10, 30), "000104",
                "我的伞是深蓝色的，用久了有点褪色发黑看着像黑色，是折叠款，"
                        + "手柄上系过一根黄色挂绳（断了一半还在）。");
        c5.setStatus(ClaimStatus.REJECTED);
        c5.setVerifyType("feature");
        c5.setVerifierUserId(finder);
        c5.setVerifyTime(ctx.daysAgo(10, 9, 40));
        c5.setRejectReason("寻物启事描述为黑色长柄雨伞，与该蓝色折叠伞颜色款式均不符，特征核验未通过");
        c5.setDispute(ClaimStatus.DISPUTE_RESOLVED);
        c5.setArbRecord(JsonUtils.toJson(List.of(Map.of(
                "result", "close_arb",
                "resultLabel", "关闭双方",
                "note", "寻物启事为黑色长柄雨伞，该招领为蓝色折叠迪卡侬伞，颜色款式均不符，维持拒绝结论",
                "operatorId", ctx.users.get("admin"),
                "operatorName", "系统管理员",
                "time", ctx.daysAgo(9, 16, 30).format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"))))));
        save(ctx, "C5", c5);

        String title = "蓝色迪卡侬折叠雨伞";
        notifyCreate(ctx, c5, applicant, finder, "立扬在画电路", title, false, true);
        notify(ctx, applicant, NotifyType.CLAIM, "认领验证未通过",
                "您对「%s」的认领申请未通过验证。理由：%s。可补充独有特征描述后重新申请，对结果有异议可在认领中心发起争议。"
                        .formatted(title, "寻物启事描述为黑色长柄雨伞，与该蓝色折叠伞颜色款式均不符，特征核验未通过"),
                c5.getId(), ctx.daysAgo(10, 9, 40), true);
        notify(ctx, applicant, NotifyType.CLAIM, "争议处理结果",
                "您对「%s」认领审核结果的争议已处理完毕：仲裁维持拒绝结论，该物品与您丢失的黑色长柄伞特征不符。"
                        .formatted(title) + "仲裁说明：招领为蓝色折叠伞，与寻物启事描述的黑色长柄伞颜色款式均不符。",
                c5.getId(), ctx.daysAgo(9, 16, 30), true);
        notify(ctx, finder, NotifyType.CLAIM, "认领争议仲裁结果",
                "「%s」认领争议已仲裁：争议申请已被驳回，物品继续开放认领。仲裁说明：颜色款式不符，维持拒绝结论。"
                        .formatted(title), c5.getId(), ctx.daysAgo(9, 16, 30), true);
    }

    // ---------------------------------------------------------------- C6 校园卡：staff 证件核验 + 已归还

    private void seedClaimC6(SeedContext ctx) {
        long applicant = ctx.users.get("思雨的机械图纸");
        long finder = ctx.users.get("staff");      // 王建国（staff 代管发布）
        long verifier = ctx.users.get("liuyan");   // 刘燕（招领处核验人）
        LocalDateTime verifyTime = ctx.daysAgo(13, 10, 0);
        Claim c6 = claim(ctx, "C6", ctx.found.get("F10"), ctx.lost.get("L10"),
                applicant, ctx.daysAgo(14, 9, 10), "000093",
                "校园卡卡号 21010532，机械学院 2023 级，卡面照片是白底证件照，姓名第二个字是生僻字。");
        c6.setStatus(ClaimStatus.RETURNED);
        c6.setVerifyType("credential");
        c6.setVerifierUserId(verifier);
        c6.setVerifyTime(verifyTime);
        c6.setAuditReason("证件核验一致（身份证 + 学生证），卡号与本人信息匹配，核验通过");
        // 证件核验留痕登记身份证真实姓名（罗思雨），与平台昵称（思雨的机械图纸）有意区分
        c6.setCredentialCheck(JsonUtils.toJson(Map.of(
                "verifierId", verifier,
                "verifierName", "刘燕",
                "studentNo", "202341107",
                "name", "罗思雨",
                "consistent", true,
                "conclusion", "出示本人身份证与学生证，卡面照片、姓名、卡号与报称信息一致",
                "checkTime", verifyTime.format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")))));
        c6.setHandoverTime(ctx.daysAgo(13, 14, 50));
        c6.setReceiveTime(ctx.daysAgo(13, 14, 55));
        c6.setDispute(ClaimStatus.DISPUTE_NONE);
        save(ctx, "C6", c6);

        String title = "校园卡 21010532";
        notifyCreate(ctx, c6, applicant, finder, "思雨的机械图纸", title, true, true);
        notify(ctx, applicant, NotifyType.CLAIM, "认领验证已通过",
                "您对「%s」的认领申请已通过验证。核验意见：%s。请与对方约定归还，并在认领中心完成交还双确认。"
                        .formatted(title, "证件核验一致（身份证 + 学生证），卡号与本人信息匹配，核验通过"),
                c6.getId(), verifyTime, true);
        notify(ctx, finder, NotifyType.CLAIM, "拾获物品认领已核验通过",
                "您拾获的「%s」认领申请已由失物招领处核验通过，请配合申请人完成归还。".formatted(title),
                c6.getId(), verifyTime, true);
        notify(ctx, applicant, NotifyType.RETURN, "拾获方已确认交还",
                "「%s」拾获方已确认交还，请在现场收到物品后于认领中心点击\"确认收到\"，双方确认完成后归还流程结束。"
                        .formatted(title), c6.getId(), ctx.daysAgo(13, 14, 50), true);
        notifyReturnDone(ctx, c6, applicant, finder, title, ctx.daysAgo(13, 14, 55));
    }

    // ---------------------------------------------------------------- C7 待验证 / C8 银行卡冒领被拒 / C9 被抢先关闭

    private void seedClaimC7C9(SeedContext ctx) {
        // C7 F17 双肩包：待验证（Jiaxin要过专四 → 立扬在画电路）
        Claim c7 = claim(ctx, "C7", ctx.found.get("F17"), ctx.lost.get("L12"),
                ctx.users.get("Jiaxin要过专四"), ctx.daysAgo(1, 9, 30), "000147",
                "包的正面主拉链头缺了左半片塑料，侧袋里有一圈黑色水杯渍，背带调节扣是银色的。");
        c7.setStatus(ClaimStatus.PENDING);
        c7.setDispute(ClaimStatus.DISPUTE_NONE);
        save(ctx, "C7", c7);
        notifyCreate(ctx, c7, ctx.users.get("Jiaxin要过专四"), ctx.users.get("立扬在画电路"), "Jiaxin要过专四",
                "深蓝色双肩背包", false, false);

        // C8 F11 银行卡：证件类核验被拒（艺霖的观影手记报称卡面信息与实物不符）
        long applicant8 = ctx.users.get("艺霖的观影手记");
        long verifier8 = ctx.users.get("staff");
        LocalDateTime verifyTime8 = ctx.daysAgo(5, 10, 20);
        Claim c8 = claim(ctx, "C8", ctx.found.get("F11"), ctx.lost.get("L11"),
                applicant8, ctx.daysAgo(6, 11, 5), "000117",
                "工商银行储蓄卡，卡面是军绿色的校园联名款，卡号 6222012345671234。");
        c8.setStatus(ClaimStatus.REJECTED);
        c8.setVerifyType("credential");
        c8.setVerifierUserId(verifier8);
        c8.setVerifyTime(verifyTime8);
        c8.setRejectReason("申请人描述卡面为军绿色联名卡，该卡为白灰色标准卡，描述与实物不符，请失主本人携有效证件到招领处核验");
        c8.setCredentialCheck(JsonUtils.toJson(Map.of(
                "verifierId", verifier8,
                "verifierName", "王建国",
                "studentNo", "202381112",
                "name", "唐艺霖",
                "consistent", false,
                "conclusion", "报称卡面颜色与实物不符（报称军绿色，实物白灰色）",
                "checkTime", verifyTime8.format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")))));
        c8.setDispute(ClaimStatus.DISPUTE_NONE);
        save(ctx, "C8", c8);
        String title8 = "银行卡 6222012345671234";
        notifyCreate(ctx, c8, applicant8, verifier8, "艺霖的观影手记", title8, true, true);
        notify(ctx, applicant8, NotifyType.CLAIM, "认领验证未通过",
                "您对「%s」的认领申请未通过验证。理由：%s。可补充独有特征描述后重新申请，对结果有异议可在认领中心发起争议。"
                        .formatted(title8, "申请人描述卡面为军绿色联名卡，该卡为白灰色标准卡，描述与实物不符，请失主本人携有效证件到招领处核验"),
                c8.getId(), verifyTime8, true);

        // C9 F6 三体：被抢先关闭（婉晴爱看三体 → 艺霖的观影手记）
        Claim c9 = claim(ctx, "C9", ctx.found.get("F6"), ctx.lost.get("L7"),
                ctx.users.get("婉晴爱看三体"), ctx.daysAgo(10, 9, 50), "000108",
                "黑色封面精装小说，封面右上角有折痕，书里夹了一张银杏叶书签。");
        c9.setStatus(ClaimStatus.CLOSED);
        c9.setRejectReason(CLOSE_REASON_PREEMPTED);
        c9.setDispute(ClaimStatus.DISPUTE_NONE);
        save(ctx, "C9", c9);
        notifyCreate(ctx, c9, ctx.users.get("婉晴爱看三体"), ctx.users.get("艺霖的观影手记"), "婉晴爱看三体",
                "《三体》科幻小说（图书馆藏书）", false, true);
        // 抢先关闭通知由 C10 通过时触发
        notify(ctx, ctx.users.get("婉晴爱看三体"), NotifyType.CLAIM, "认领申请已关闭",
                "您申请认领的「%s」已有其他申请人先行通过验证，您的申请已自动关闭（%s）。"
                        .formatted("《三体》科幻小说（图书馆藏书）", CLOSE_REASON_PREEMPTED),
                c9.getId(), ctx.daysAgo(7, 19, 0), true);
    }

    // ---------------------------------------------------------------- C10 三体：真失主核验通过待归还

    private void seedClaimC10(SeedContext ctx) {
        long applicant = ctx.users.get("子辰是三体人");
        long finder = ctx.users.get("艺霖的观影手记");
        Claim c10 = claim(ctx, "C10", ctx.found.get("F6"), ctx.lost.get("L15"),
                applicant, ctx.daysAgo(8, 10, 30), "000112",
                "《三体》第一部重庆出版社版，图书馆条码 C123.45，磁条在封底内侧，书脊下端有一个小裂口。");
        c10.setStatus(ClaimStatus.VERIFIED);
        c10.setVerifyType("feature");
        c10.setVerifierUserId(finder);
        c10.setVerifyTime(ctx.daysAgo(7, 19, 0));
        c10.setAuditReason("书名、条码、书脊裂口三组细节一致，核验通过");
        c10.setDispute(ClaimStatus.DISPUTE_NONE);
        save(ctx, "C10", c10);
        String title = "《三体》科幻小说（图书馆藏书）";
        notifyCreate(ctx, c10, applicant, finder, "子辰是三体人", title, false, true);
        notify(ctx, applicant, NotifyType.CLAIM, "认领验证已通过",
                "您对「%s」的认领申请已通过验证。核验意见：%s。请与对方约定归还，并在认领中心完成交还双确认。"
                        .formatted(title, "书名、条码、书脊裂口三组细节一致，核验通过"),
                c10.getId(), ctx.daysAgo(7, 19, 0), true);
    }

    // ---------------------------------------------------------------- C11/C12 历史归还样例（支撑感谢墙）

    private void seedClaimC11C12(SeedContext ctx) {
        // C11 F18 篮球：约一个月前归还（嘉旭的三分球 ← 王建国）
        long applicant11 = ctx.users.get("嘉旭的三分球");
        long finder11 = ctx.users.get("staff");
        Claim c11 = claim(ctx, "C11", ctx.found.get("F18"), null,
                applicant11, ctx.daysAgo(31, 9, 30), "000051",
                "球面有两处黑色磨痕（分别在 logo 两侧），气嘴周围补过一圈胶，气不太足。");
        c11.setStatus(ClaimStatus.RETURNED);
        c11.setVerifyType("feature");
        c11.setVerifierUserId(finder11);
        c11.setVerifyTime(ctx.daysAgo(30, 14, 0));
        c11.setAuditReason("磨损位置与描述一致，气嘴补胶痕迹一致，核验通过");
        c11.setHandoverTime(ctx.daysAgo(30, 15, 5));
        c11.setReceiveTime(ctx.daysAgo(30, 15, 10));
        c11.setDispute(ClaimStatus.DISPUTE_NONE);
        save(ctx, "C11", c11);
        String title11 = "斯伯丁篮球";
        notifyCreate(ctx, c11, applicant11, finder11, "嘉旭的三分球", title11, false, true);
        notify(ctx, applicant11, NotifyType.CLAIM, "认领验证已通过",
                "您对「%s」的认领申请已通过验证。核验意见：%s。请与对方约定归还，并在认领中心完成交还双确认。"
                        .formatted(title11, "磨损位置与描述一致，气嘴补胶痕迹一致，核验通过"),
                c11.getId(), ctx.daysAgo(30, 14, 0), true);
        notify(ctx, applicant11, NotifyType.RETURN, "拾获方已确认交还",
                "「%s」拾获方已确认交还，请在现场收到物品后于认领中心点击\"确认收到\"，双方确认完成后归还流程结束。"
                        .formatted(title11), c11.getId(), ctx.daysAgo(30, 15, 5), true);
        notifyReturnDone(ctx, c11, applicant11, finder11, title11, ctx.daysAgo(30, 15, 10));

        // C12 F19 充电宝：约一个半月前归还（俊逸在改bug ← 雨桐的英语笔记）
        long applicant12 = ctx.users.get("俊逸在改bug");
        long finder12 = ctx.users.get("雨桐的英语笔记");
        Claim c12 = claim(ctx, "C12", ctx.found.get("F19"), ctx.lost.get("L13"),
                applicant12, ctx.daysAgo(45, 8, 40), "000023",
                "绿色罗马仕 20000mAh，磕痕在数显屏左下角，随附一根白色短线（接口处缠了黑胶带）。");
        c12.setStatus(ClaimStatus.RETURNED);
        c12.setVerifyType("feature");
        c12.setVerifierUserId(finder12);
        c12.setVerifyTime(ctx.daysAgo(44, 16, 0));
        c12.setAuditReason("磕痕位置与缠胶带短线细节一致，核验通过");
        c12.setHandoverTime(ctx.daysAgo(44, 17, 30));
        c12.setReceiveTime(ctx.daysAgo(44, 17, 35));
        c12.setDispute(ClaimStatus.DISPUTE_NONE);
        save(ctx, "C12", c12);
        String title12 = "绿色充电宝（20000mAh）";
        notifyCreate(ctx, c12, applicant12, finder12, "俊逸在改bug", title12, false, true);
        notify(ctx, applicant12, NotifyType.CLAIM, "认领验证已通过",
                "您对「%s」的认领申请已通过验证。核验意见：%s。请与对方约定归还，并在认领中心完成交还双确认。"
                        .formatted(title12, "磕痕位置与缠胶带短线细节一致，核验通过"),
                c12.getId(), ctx.daysAgo(44, 16, 0), true);
        notify(ctx, applicant12, NotifyType.RETURN, "拾获方已确认交还",
                "「%s」拾获方已确认交还，请在现场收到物品后于认领中心点击\"确认收到\"，双方确认完成后归还流程结束。"
                        .formatted(title12), c12.getId(), ctx.daysAgo(44, 17, 30), true);
        notifyReturnDone(ctx, c12, applicant12, finder12, title12, ctx.daysAgo(44, 17, 35));
    }

    // ---------------------------------------------------------------- 实物台账

    private void seedDepot(SeedContext ctx) {
        long wang = ctx.users.get("staff");
        long liu = ctx.users.get("liuyan");

        // D1 F10 校园卡：已领出（C6 证件核验归还）
        depot(ctx, "D1", "F10", 101L, "校园卡 21010532", wang, ctx.daysAgo(16, 14, 0),
                "招领处 A 柜 01 格", DepotStatus.OUTBOUND, ctx.daysAgo(13, 15, 0),
                ctx.claims.get("C6"), "证件类专格保管，证件核验通过后领出");
        // D2 F9 小米手环：在库，入库第 88 天（90 天期限，即将逾期）
        depot(ctx, "D2", "F9", 208L, "小米手环8（黑色）", wang, ctx.daysAgo(88, 10, 30),
                "招领处 B 柜 12 格", DepotStatus.IN_STOCK, null, null,
                "入库即将满 90 天，逾期未认领将按平台规则处理");
        // D3 F15 自行车钥匙：在库（C4 核验通过待领取）
        depot(ctx, "D3", "F15", 302L, "捷安特自行车钥匙", liu, ctx.daysAgo(8, 11, 0),
                "招领处 A 柜 05 格", DepotStatus.IN_STOCK, null, null,
                "认领核验已通过，待失主到柜领取");
        // D4 F16 U盘：逾期（入库超 90 天无人认领）
        depot(ctx, "D4", "F16", 206L, "闪迪 U盘（黑色 64GB）", wang, ctx.daysAgo(98, 9, 0),
                "招领处 C 柜 08 格", DepotStatus.OVERDUE, null, null,
                "入库超 90 天无人认领，已转入长期保管柜");
        // D5 F3 钥匙串：staff 代管长期在库
        depot(ctx, "D5", "F3", 303L, "钥匙串（挂蓝色小熊挂件）", liu, ctx.daysAgo(25, 11, 0),
                "招领处 A 柜 03 格", DepotStatus.IN_STOCK, null, null,
                "挂件特征明显，等待失主描述挂件样式认领");
        // D6 F18 篮球：已领出（C11 历史归还）
        depot(ctx, "D6", "F18", 801L, "斯伯丁篮球", wang, ctx.daysAgo(32, 15, 0),
                "招领处 D 架 02", DepotStatus.OUTBOUND, ctx.daysAgo(30, 15, 10),
                ctx.claims.get("C11"), "双确认完成后核销出库");

        // 回填招领信息与台账的关联（真实流程为入库时回写）
        linkDepot(ctx, "F10", "D1");
        linkDepot(ctx, "F9", "D2");
        linkDepot(ctx, "F15", "D3");
        linkDepot(ctx, "F16", "D4");
        linkDepot(ctx, "F3", "D5");
        linkDepot(ctx, "F18", "D6");
    }

    // ---------------------------------------------------------------- 感谢评价

    private void seedThanks(SeedContext ctx) {
        // C1 AirPods：双向感谢（均精选上墙）
        thanks(ctx, ctx.claims.get("C1"), ctx.users.get("墨涵不摸鱼"), ctx.users.get("雨凝不是雨"),
                THANKS_TO_FINDER, "感谢拾获的同学！贴纸残胶的位置说得一模一样，耳机陪我快两年了，"
                        + "失而复得的心情真的很难形容，祝好人一生平安！", 5, true, ctx.daysAgo(11, 10, 30));
        thanks(ctx, ctx.claims.get("C1"), ctx.users.get("雨凝不是雨"), ctx.users.get("墨涵不摸鱼"),
                THANKS_TO_OWNER, "物归原主的感觉真好～描述特征的时候就能感觉到这是你的宝贝，"
                        + "以后上自习记得收好贵重物品呀。", 5, true, ctx.daysAgo(11, 15, 20));
        // C6 校园卡：证件核验归还
        thanks(ctx, ctx.claims.get("C6"), ctx.users.get("思雨的机械图纸"), ctx.users.get("staff"),
                THANKS_TO_FINDER, "多亏招领处的老师核验登记，补卡要等一周，这张卡当天就拿回来了，"
                        + "刘老师核对信息特别仔细，感谢！", 5, false, ctx.daysAgo(12, 9, 40));
        thanks(ctx, ctx.claims.get("C6"), ctx.users.get("staff"), ctx.users.get("思雨的机械图纸"),
                THANKS_TO_OWNER, "核验信息提供得很齐全，几分钟就办完了，配合度满分。", 4, false,
                ctx.daysAgo(12, 14, 0));
        // C11 篮球
        thanks(ctx, ctx.claims.get("C11"), ctx.users.get("嘉旭的三分球"), ctx.users.get("staff"),
                THANKS_TO_FINDER, "球磨痕的位置都对得上，看得出老师登记得很仔细，谢谢招领处！", 5, false,
                ctx.daysAgo(29, 9, 20));
        thanks(ctx, ctx.claims.get("C11"), ctx.users.get("staff"), ctx.users.get("嘉旭的三分球"),
                THANKS_TO_OWNER, "描述很准确，领取时核对一次就确认了，欢迎常来打球。", 4, false,
                ctx.daysAgo(29, 10, 0));
        // C12 充电宝
        thanks(ctx, ctx.claims.get("C12"), ctx.users.get("俊逸在改bug"), ctx.users.get("雨桐的英语笔记"),
                THANKS_TO_FINDER, "数显屏左下角的磕痕这个细节你都拍照留档了，太靠谱了，谢谢谢谢！", 5, false,
                ctx.daysAgo(43, 8, 50));
        thanks(ctx, ctx.claims.get("C12"), ctx.users.get("雨桐的英语笔记"), ctx.users.get("俊逸在改bug"),
                THANKS_TO_OWNER, "考试周手机没电真的会很慌，还好你当天就联系上了，祝考试顺利！", 4, false,
                ctx.daysAgo(43, 12, 30));
    }

    // ---------------------------------------------------------------- 公共构造与幂等插入

    private Claim claim(SeedContext ctx, String key, Long foundId, Long lostId, Long applicantUserId,
                        LocalDateTime applyTime, String seq, String featureDesc) {
        Claim claim = new Claim();
        claim.setClaimNo("CL" + applyTime.format(NO_DATE) + seq);
        claim.setFoundItemId(foundId);
        claim.setLostItemId(lostId);
        claim.setApplicantUserId(applicantUserId);
        claim.setFeatureDesc(featureDesc);
        claim.setCreateTime(applyTime);
        claim.setUpdateTime(applyTime);
        return claim;
    }

    private void save(SeedContext ctx, String key, Claim claim) {
        Claim exist = claimMapper.selectOne(Wrappers.<Claim>lambdaQuery()
                .eq(Claim::getClaimNo, claim.getClaimNo())
                .last("LIMIT 1"));
        if (exist != null) {
            ctx.claims.put(key, exist.getId());
            return;
        }
        claimMapper.insert(claim);
        ctx.claims.put(key, claim.getId());
    }

    private void depot(SeedContext ctx, String key, String foundKey, Long categoryId, String itemName,
                       Long keeperUserId, LocalDateTime inboundTime, String storageLocation, int status,
                       LocalDateTime outboundTime, Long claimId, String remark) {
        DepotItem exist = depotItemMapper.selectOne(Wrappers.<DepotItem>lambdaQuery()
                .eq(DepotItem::getFoundItemId, ctx.found.get(foundKey))
                .last("LIMIT 1"));
        if (exist != null) {
            ctx.depot.put(key, exist.getId());
            return;
        }
        DepotItem item = new DepotItem();
        item.setDepotNo("LF" + inboundTime.format(NO_DATE) + "00" + (ctx.depot.size() + 1));
        item.setFoundItemId(ctx.found.get(foundKey));
        item.setCategoryId(categoryId);
        item.setItemName(itemName);
        item.setStorageLocation(storageLocation);
        item.setKeeperUserId(keeperUserId);
        item.setInboundTime(inboundTime);
        item.setStatus(status);
        item.setOutboundTime(outboundTime);
        item.setClaimId(claimId);
        item.setRemark(remark);
        item.setCreateTime(inboundTime);
        item.setUpdateTime(outboundTime != null ? outboundTime : inboundTime);
        depotItemMapper.insert(item);
        ctx.depot.put(key, item.getId());
    }

    private void linkDepot(SeedContext ctx, String foundKey, String depotKey) {
        FoundItem item = foundItemMapper.selectById(ctx.found.get(foundKey));
        if (item != null && item.getDepotItemId() == null) {
            item.setDepotItemId(ctx.depot.get(depotKey));
            foundItemMapper.updateById(item);
        }
    }

    private void thanks(SeedContext ctx, Long claimId, Long fromUserId, Long toUserId, String direction,
                        String content, int rating, boolean featured, LocalDateTime time) {
        if (thanksMapper.selectCount(Wrappers.<Thanks>lambdaQuery()
                .eq(Thanks::getClaimId, claimId)
                .eq(Thanks::getFromUserId, fromUserId)) > 0) {
            return;
        }
        Thanks thanks = new Thanks();
        thanks.setClaimId(claimId);
        thanks.setFromUserId(fromUserId);
        thanks.setToUserId(toUserId);
        thanks.setDirection(direction);
        thanks.setContent(content);
        thanks.setRating(rating);
        thanks.setFeatured(featured ? 1 : 0);
        thanks.setHidden(0);
        thanks.setCreateTime(time);
        thanks.setUpdateTime(time);
        thanksMapper.insert(thanks);
    }

    /** 认领提交双通知（镜像 ClaimServiceImpl.notifyCreate，sensitive 时追加证件类核验提示；近 3 天的保持未读便于演示） */
    private void notifyCreate(SeedContext ctx, Claim claim, Long applicantUserId, Long foundUserId,
                              String applicantName, String title, boolean sensitive, boolean read) {
        notify(ctx, foundUserId, NotifyType.CLAIM, "收到新的认领申请",
                "您发布的招领信息「%s」收到来自 %s 的认领申请，独有特征描述待您核验。"
                        .formatted(title, applicantName), claim.getId(), claim.getCreateTime(), read);
        notify(ctx, applicantUserId, NotifyType.CLAIM, "认领申请已提交",
                "认领申请已提交（单号 %s），请耐心等待核验。%s"
                        .formatted(claim.getClaimNo(), sensitive ? SENSITIVE_TIP : "审核通过后请在认领中心完成归还双确认。"),
                claim.getId(), claim.getCreateTime(), read);
    }

    /** 双确认完成双通知（镜像 ClaimServiceImpl.finalizeReturn） */
    private void notifyReturnDone(SeedContext ctx, Claim claim, Long applicantUserId, Long foundUserId,
                                  String title, LocalDateTime time) {
        notify(ctx, applicantUserId, NotifyType.RETURN, "归还流程已完成",
                "「%s」双方确认完成，归还流程结束。可对拾获方发表感谢评价，优质感谢将有机会登上感谢墙。"
                        .formatted(title), claim.getId(), time, true);
        notify(ctx, foundUserId, NotifyType.RETURN, "归还流程已完成",
                "「%s」认领方已确认收到，感谢你的拾金不昧。可对失主发表感谢评价，优质感谢将有机会登上感谢墙。"
                        .formatted(title), claim.getId(), time, true);
    }

    private void notify(SeedContext ctx, Long userId, String type, String title, String content,
                        Long bizId, LocalDateTime time, boolean read) {
        if (notificationMapper.selectCount(Wrappers.<Notification>lambdaQuery()
                .eq(Notification::getUserId, userId)
                .eq(Notification::getType, type)
                .eq(Notification::getBizType, BIZ_TYPE_CLAIM)
                .eq(Notification::getBizId, bizId)) > 0) {
            return;
        }
        Notification n = new Notification();
        n.setUserId(userId);
        n.setType(type);
        n.setTitle(title);
        n.setContent(content);
        n.setBizType(BIZ_TYPE_CLAIM);
        n.setBizId(bizId);
        n.setIsRead(read ? 1 : 0);
        n.setReadTime(read ? time.plusDays(1) : null);
        n.setCreateTime(time);
        n.setUpdateTime(time);
        notificationMapper.insert(n);
    }
}
