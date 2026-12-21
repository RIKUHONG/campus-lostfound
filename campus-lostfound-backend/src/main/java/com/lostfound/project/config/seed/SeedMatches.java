package com.lostfound.project.config.seed;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.lostfound.project.common.MatchStatus;
import com.lostfound.project.common.NotifyType;
import com.lostfound.project.entity.FoundItem;
import com.lostfound.project.entity.LostItem;
import com.lostfound.project.entity.MatchRecord;
import com.lostfound.project.entity.Notification;
import com.lostfound.project.mapper.FoundItemMapper;
import com.lostfound.project.mapper.LostItemMapper;
import com.lostfound.project.mapper.MatchRecordMapper;
import com.lostfound.project.mapper.NotificationMapper;
import com.lostfound.project.utils.JsonUtils;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 匹配记录（M1-M15）与匹配推送/审核通过通知种子数据。
 * 匹配报告 JSON 结构（dimensionScores/reasons/doubts）与真实匹配服务生成格式一致；
 * 推送阈值 75 分以上按真实逻辑向双方各发一条 MATCH 通知，低于阈值（M4 63 分、M5 41 分）仅留报告不推送；
 * 通知措辞镜像 MatchServiceImpl / AuditServiceImpl，保证演示观感与真实流程一致
 */
public class SeedMatches {

    private static final String MODEL = "deepseek-ai/DeepSeek-V4.1-Flash";
    /** sys_config match.push.threshold 默认推送阈值 */
    private static final int PUSH_THRESHOLD = 75;

    private final MatchRecordMapper matchRecordMapper;
    private final NotificationMapper notificationMapper;
    private final FoundItemMapper foundItemMapper;
    private final LostItemMapper lostItemMapper;

    public SeedMatches(MatchRecordMapper matchRecordMapper, NotificationMapper notificationMapper,
                FoundItemMapper foundItemMapper, LostItemMapper lostItemMapper) {
        this.matchRecordMapper = matchRecordMapper;
        this.notificationMapper = notificationMapper;
        this.foundItemMapper = foundItemMapper;
        this.lostItemMapper = lostItemMapper;
    }

    public void seed(SeedContext ctx) {
        seedMatchRecords(ctx);
        seedMatchNotifications(ctx);
        seedAuditNotifications(ctx);
    }

    // ---------------------------------------------------------------- 匹配报告

    private void seedMatchRecords(SeedContext ctx) {
        // M1 F1×L1 92 分：主链路命中，已完成归还闭环
        match(ctx, "M1", "F1", "L1", 92,
                dims(100, 90, 85, 88),
                reasons(
                        "双方均为「耳机」类目（电子设备-耳机），类别完全一致",
                        "拾获时间晚于丢失时间约 1 天，均为晚间自习时段，时间线吻合",
                        "拾获地点图书馆三楼南自习区与丢失地点图书馆三楼高度重合",
                        "双方均提到白色、右耳外壳磨损划痕；失主补充的贴纸残胶与招领图片细节一致"),
                List.of("充电盒背面贴纸已被撕除，样式需失主口述核实"),
                MatchStatus.COMPLETED, ctx.daysAgo(14, 12, 40), 2380);

        // M2 F12×L4 81 分：特征部分吻合，待失主核验
        match(ctx, "M2", "F12", "L4", 81,
                dims(100, 85, 90, 55),
                reasons(
                        "双方均为「耳机」类目（电子设备-耳机），类别完全一致",
                        "拾获时间晚于丢失时间约 1 天，均为晚间活动结束时段",
                        "拾获地点大学生活动中心排练厅外与丢失地点完全一致",
                        "双方均为黑色头戴式蓝牙耳机，头梁海绵裂纹细节可对应，耳罩划痕描述存在出入"),
                List.of("寻物描述为磨砂黑外壳，招领图片反光较亮，外壳工艺待确认", "左耳罩划痕位置需失主当面核对"),
                MatchStatus.PENDING, ctx.daysAgo(5, 12, 10), 3120);

        // M3 F8×L5 76 分：刚过推送阈值，杯盖细节存疑
        match(ctx, "M3", "F8", "L5", 76,
                dims(100, 90, 95, 50),
                reasons(
                        "双方均为「保温杯」类目（水杯-保温杯），类别完全一致",
                        "拾获时间晚于丢失时间约 1 天，均为上午下课后时段",
                        "拾获地点一教 203 教室与丢失地点完全一致",
                        "双方均为膳魔师墨绿色 500ml 保温杯，杯底磕碰凹痕一致；杯盖防烫胶带未在招领图片中体现"),
                List.of("杯盖处是否贴有浅色胶带需失主当面确认", "杯身划痕数量描述不一致，建议线下核对"),
                MatchStatus.PENDING, ctx.daysAgo(7, 10, 30), 2650);

        // M4 F2×L6 63 分：颜色/款式双不符的典型低分对照（蓝伞 vs 黑伞）
        match(ctx, "M4", "F2", "L6", 63,
                dims(100, 90, 70, 0),
                reasons(
                        "双方均为「雨伞」类目（其他-雨伞），类别一致",
                        "丢失与拾获时间接近，均为雨天午间时段",
                        "拾获地点一食堂与丢失地点二食堂相距约 800 米，地点部分吻合",
                        "招领为蓝色折叠伞，寻物为黑色长柄伞，颜色与款式均明显不符"),
                List.of("招领伞为蓝色、寻物伞为黑色，颜色明显不符", "折叠伞与长柄伞款式不同，建议人工复核排除"),
                MatchStatus.PENDING, ctx.daysAgo(12, 11, 20), 1980);

        // M5 F5×L8 41 分：书名不符的典型低分对照（高数 vs 概率论）
        match(ctx, "M5", "F5", "L8", 41,
                dims(100, 95, 90, 0),
                reasons(
                        "双方均为「教材课本」类目（书籍资料-教材课本），类别一致",
                        "拾获时间晚于丢失时间约 1 天，时间线基本吻合",
                        "拾获地点图书馆四楼自习区与丢失描述（图书馆四楼或三食堂）部分重合",
                        "招领为《高等数学（上册）》，寻物为《概率论与数理统计》，书名与夹页笔记科目均不符"),
                List.of("教材书名不一致，基本可排除同一物品", "如失主当周携带多本教材，请以书名为准核实"),
                MatchStatus.PENDING, ctx.daysAgo(18, 11, 5), 1740);

        // M6 F6×L7 88 分：黑色封面小说命中，但寻物未写书名（后被证实非同一本）
        match(ctx, "M6", "F6", "L7", 88,
                dims(95, 90, 95, 75),
                reasons(
                        "双方均为「其他图书」类目（书籍资料-其他图书），类别一致",
                        "拾获时间晚于丢失时间约 1 天，均为下午时段",
                        "拾获地点图书馆二楼还书车与丢失地点完全一致",
                        "黑色封面、较厚书籍的描述吻合；寻物未提供书名，无法确认是否为《三体》"),
                List.of("寻物仅描述黑色封面小说，未明确书名，存在巧合可能", "若为馆藏书请优先走图书馆认领流程"),
                MatchStatus.PENDING, ctx.daysAgo(11, 11, 40), 2870);

        // M7 F9×L9 84 分：表带修复痕迹强特征命中，失主长期未处理（入库即将逾期）
        match(ctx, "M7", "F9", "L9", 84,
                dims(100, 85, 95, 65),
                reasons(
                        "双方均为「智能穿戴」类目（电子设备-智能穿戴），类别完全一致",
                        "拾获时间晚于丢失时间约 1 天，均为傍晚运动时段",
                        "拾获地点东区运动场器材室门口与丢失地点（塑胶跑道或器材室附近）高度重合",
                        "双方均为小米手环 8 黑色，表带卡扣胶修痕迹这一独有特征一致"),
                List.of("手环拾获时已无电量，无法开机验证表盘信息", "手环绑定账号需失主当面解除"),
                MatchStatus.PENDING, ctx.daysAgo(85, 10, 15), 2240);

        // M8 F10×L10 95 分：卡号完全一致，已完成证件核验归还
        match(ctx, "M8", "F10", "L10", 95,
                dims(100, 95, 100, 85),
                reasons(
                        "双方均为「校园卡」类目（证件卡类-校园卡），类别完全一致",
                        "拾获时间晚于丢失时间约 1 天，均为午间就餐时段",
                        "拾获地点三食堂充值窗口外与丢失地点完全一致",
                        "卡号 21010532 完全一致，失主描述的学院信息与卡面信息吻合"),
                List.of("卡面姓名与照片磨损，需证件核验确认持卡人身份"),
                MatchStatus.COMPLETED, ctx.daysAgo(15, 11, 30), 1560);

        // M9 F11×L11 93 分：银行卡尾号一致，须线下核验
        match(ctx, "M9", "F11", "L11", 93,
                dims(100, 90, 95, 80),
                reasons(
                        "双方均为「银行卡」类目（证件卡类-银行卡），类别完全一致",
                        "拾获时间晚于丢失时间约 3 天，均为午间就餐时段",
                        "拾获地点东食堂自助结算机旁与丢失地点完全一致",
                        "卡号后四位 1234 一致，开户行（工商银行）描述一致"),
                List.of("银行卡涉及资金安全，须由失物招领处线下证件核验，不支持线上认领"),
                MatchStatus.PENDING, ctx.daysAgo(7, 11, 10), 1690);

        // M10 F17×L12 87 分：两组外观细节一致，包内物品待核实
        match(ctx, "M10", "F17", "L12", 87,
                dims(100, 90, 95, 60),
                reasons(
                        "双方均为「背包箱包」类目（其他-背包箱包），类别完全一致",
                        "拾获时间晚于丢失时间约 1 天，均为晚间返程时段",
                        "拾获地点大学城地铁口 A 口与丢失路线（地铁口至东门沿路）起点一致",
                        "双方均为深蓝色双肩电脑包，拉链头缺损、侧袋水杯渍两组细节一致"),
                List.of("包内物品清单需失主描述核实", "建议约定在保卫处见证下清点归还"),
                MatchStatus.PENDING, ctx.daysAgo(4, 10, 40), 2960);

        // M11 F15×L14 96 分：钥匙环胶带标记强特征命中
        match(ctx, "M11", "F15", "L14", 96,
                dims(100, 95, 100, 90),
                reasons(
                        "双方均为「车钥匙」类目（钥匙-车钥匙），类别完全一致",
                        "拾获时间晚于丢失时间约 1 天，均为早高峰通勤时段",
                        "拾获地点东门校车站候车亭与丢失地点完全一致",
                        "捷安特黑色折叠钥匙、钥匙环缠蓝色胶带标记两组特征完全一致"),
                List.of("钥匙齿痕与车锁匹配需线下开锁验证"),
                MatchStatus.PENDING, ctx.daysAgo(7, 10, 50), 1320);

        // M12 F4×L6 97 分：黑伞真命中（与 M4 构成同失物两条线索的对照组）
        match(ctx, "M12", "F4", "L6", 97,
                dims(100, 95, 100, 90),
                reasons(
                        "双方均为「雨伞」类目（其他-雨伞），类别完全一致",
                        "丢失与拾获相隔约 10 天，雨伞滞留伞桶属常见情况",
                        "拾获地点二食堂正门内侧伞桶与丢失地点完全一致",
                        "双方均为黑色长柄、木质弯手柄、伞面无图案，外观特征高度一致"),
                List.of("伞柄处无个性化标记，建议失主补充购买凭证或独有磨损描述"),
                MatchStatus.PENDING, ctx.daysAgo(4, 11, 55), 1810);

        // M13 F7×L17 90 分：三组磨损细节一致
        match(ctx, "M13", "F7", "L17", 90,
                dims(100, 90, 95, 70),
                reasons(
                        "双方均为「上衣/外套」类目（衣物-上衣/外套），类别完全一致",
                        "拾获时间晚于丢失时间约 1 天，均为傍晚锻炼时段",
                        "拾获地点风雨操场东侧看台与丢失地点（看台或更衣室附近）高度重合",
                        "灰色连帽、袖口磨白、左肘勾线三组磨损细节完全一致"),
                List.of("卫衣内侧是否有记号笔标记待失主说明"),
                MatchStatus.PENDING, ctx.daysAgo(15, 10, 35), 2590);

        // M14 F19×L13 86 分：历史命中（约一个半月前归还）
        match(ctx, "M14", "F19", "L13", 86,
                dims(100, 90, 90, 60),
                reasons(
                        "双方均为「充电宝」类目（电子设备-充电宝），类别完全一致",
                        "拾获时间晚于丢失时间约 1 天，均为午间就餐时段",
                        "拾获地点一食堂三楼靠窗餐桌与丢失地点完全一致",
                        "双方均为绿色 20000mAh 充电宝，边角磕痕细节一致"),
                List.of("数显电量模块是否完好待确认"),
                MatchStatus.COMPLETED, ctx.daysAgo(46, 11, 10), 2470);

        // M15 F6×L15 98 分：《三体》真失主，条码完全一致
        match(ctx, "M15", "F6", "L15", 98,
                dims(100, 100, 100, 90),
                reasons(
                        "双方均为「其他图书」类目（书籍资料-其他图书），类别完全一致",
                        "拾获时间晚于丢失时间不足 1 天，均为下午还书时段",
                        "拾获地点图书馆二楼还书车与丢失地点完全一致",
                        "《三体》第一部、图书馆条码 C123.45、借阅场景三组信息完全一致"),
                List.of("馆藏书需与借阅系统记录核对借阅人信息"),
                MatchStatus.PENDING, ctx.daysAgo(11, 11, 10), 1280);
    }

    // ---------------------------------------------------------------- 匹配推送通知

    private void seedMatchNotifications(SeedContext ctx) {
        push(ctx, "M1", true);
        push(ctx, "M2", true);
        push(ctx, "M3", true);
        push(ctx, "M6", true);
        push(ctx, "M7", true);
        push(ctx, "M8", true);
        push(ctx, "M9", true);
        push(ctx, "M10", false);
        push(ctx, "M11", true);
        push(ctx, "M12", false);
        push(ctx, "M13", true);
        push(ctx, "M14", true);
        push(ctx, "M15", true);
    }

    /**
     * 按真实推送逻辑对匹配双方各发一条 MATCH 通知（镜像 MatchServiceImpl 措辞），
     * read 参数控制是否标记已读（近一周的保持未读供演示）
     */
    private void push(SeedContext ctx, String matchKey, boolean read) {
        MatchRecord record = matchRecordMapper.selectById(ctx.matches.get(matchKey));
        if (record == null) {
            return;
        }
        FoundItem found = foundItemMapper.selectById(record.getFoundItemId());
        LostItem lost = lostItemMapper.selectById(record.getLostItemId());
        if (found == null || lost == null) {
            return;
        }
        int score = record.getTotalScore();
        LocalDateTime time = record.getAnalyzeTime();

        // 失主侧：bizType=found 指向招领信息
        notify(ctx, lost.getUserId(), NotifyType.MATCH, "匹配命中提醒",
                "您发布的寻物启事「%s」与拾获招领「%s」AI 匹配度 %d 分（推送阈值 %d 分），请查看匹配报告并核实认领。"
                        .formatted(lost.getTitle(), found.getTitle(), score, PUSH_THRESHOLD),
                "found", found.getId(), time, read);
        // 拾获方：bizType=lost 指向寻物启事
        notify(ctx, found.getUserId(), NotifyType.MATCH, "匹配命中提醒",
                "您发布的招领信息「%s」与寻物启事「%s」AI 匹配度 %d 分（推送阈值 %d 分），请留意失主的认领申请。"
                        .formatted(found.getTitle(), lost.getTitle(), score, PUSH_THRESHOLD),
                "lost", lost.getId(), time, read);
    }

    // ---------------------------------------------------------------- 审核通过通知

    private void seedAuditNotifications(SeedContext ctx) {
        auditPass(ctx, "F4", read(ctx.daysAgo(4, 10, 30)));
        auditPass(ctx, "F12", read(ctx.daysAgo(6, 10, 10)));
        auditPass(ctx, "F15", true);
        auditPass(ctx, "F17", read(ctx.daysAgo(5, 10, 20)));
        lostAuditPass(ctx, "L4", true);
        lostAuditPass(ctx, "L12", false);
        lostAuditPass(ctx, "L11", true);
    }

    private void auditPass(SeedContext ctx, String key, boolean read) {
        FoundItem item = foundItemMapper.selectById(ctx.found.get(key));
        if (item == null) {
            return;
        }
        notify(ctx, item.getUserId(), NotifyType.AUDIT, "招领信息审核通过",
                "您发布的招领信息「%s」已审核通过，现已在招领大厅展示。".formatted(item.getTitle()),
                "found", item.getId(), item.getAuditTime(), read);
    }

    private void lostAuditPass(SeedContext ctx, String key, boolean read) {
        LostItem item = lostItemMapper.selectById(ctx.lost.get(key));
        if (item == null) {
            return;
        }
        notify(ctx, item.getUserId(), NotifyType.AUDIT, "寻物启事审核通过",
                "您发布的寻物启事「%s」已审核通过，现已在招领大厅展示。".formatted(item.getTitle()),
                "lost", item.getId(), item.getAuditTime(), read);
    }

    /** 发布超过 3 天视为已读（近 3 天保持未读，供演示通知中心） */
    private boolean read(LocalDateTime time) {
        return time.isBefore(LocalDateTime.now().minusDays(3));
    }

    // ---------------------------------------------------------------- 公共构造

    private Map<String, Integer> dims(int category, int time, int location, int feature) {
        Map<String, Integer> map = new LinkedHashMap<>();
        map.put("category", category);
        map.put("time", time);
        map.put("location", location);
        map.put("feature", feature);
        return map;
    }

    private Map<String, String> reasons(String category, String time, String location, String feature) {
        Map<String, String> map = new LinkedHashMap<>();
        map.put("category", category);
        map.put("time", time);
        map.put("location", location);
        map.put("feature", feature);
        return map;
    }

    private void match(SeedContext ctx, String key, String foundKey, String lostKey, int total,
                       Map<String, Integer> dims, Map<String, String> reasons, List<String> doubts,
                       int status, LocalDateTime analyzeTime, int duration) {
        Long foundId = ctx.found.get(foundKey);
        Long lostId = ctx.lost.get(lostKey);
        MatchRecord exist = matchRecordMapper.selectOne(Wrappers.<MatchRecord>lambdaQuery()
                .eq(MatchRecord::getFoundItemId, foundId)
                .eq(MatchRecord::getLostItemId, lostId)
                .last("LIMIT 1"));
        if (exist != null) {
            ctx.matches.put(key, exist.getId());
            return;
        }
        MatchRecord record = new MatchRecord();
        record.setFoundItemId(foundId);
        record.setLostItemId(lostId);
        record.setTotalScore(total);
        record.setDimensionScores(JsonUtils.toJson(dims));
        record.setReasons(JsonUtils.toJson(reasons));
        record.setDoubts(JsonUtils.toJson(doubts));
        record.setStatus(status);
        record.setModel(MODEL);
        record.setDuration(duration);
        record.setAnalyzeTime(analyzeTime);
        record.setCreateTime(analyzeTime);
        record.setUpdateTime(analyzeTime);
        matchRecordMapper.insert(record);
        ctx.matches.put(key, record.getId());
    }

    private void notify(SeedContext ctx, Long userId, String type, String title, String content,
                        String bizType, Long bizId, LocalDateTime time, boolean read) {
        if (notificationMapper.selectCount(Wrappers.<Notification>lambdaQuery()
                .eq(Notification::getUserId, userId)
                .eq(Notification::getType, type)
                .eq(Notification::getBizType, bizType)
                .eq(Notification::getBizId, bizId)) > 0) {
            return;
        }
        Notification n = new Notification();
        n.setUserId(userId);
        n.setType(type);
        n.setTitle(title);
        n.setContent(content);
        n.setBizType(bizType);
        n.setBizId(bizId);
        n.setIsRead(read ? 1 : 0);
        n.setReadTime(read ? time.plusDays(1) : null);
        n.setCreateTime(time);
        n.setUpdateTime(time);
        notificationMapper.insert(n);
    }
}
