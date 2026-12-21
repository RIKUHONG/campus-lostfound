package com.lostfound.project.config.seed;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.lostfound.project.common.ItemStatus;
import com.lostfound.project.entity.FoundItem;
import com.lostfound.project.entity.LostItem;
import com.lostfound.project.mapper.FoundItemMapper;
import com.lostfound.project.mapper.LostItemMapper;
import com.lostfound.project.utils.JsonUtils;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 招领信息（F1-F20）与寻物启事（L1-L18）种子数据。
 * 覆盖两套状态机全部状态，时间基于启动时刻相对回溯近 90 天分布；
 * aiFeatures 为"发布时视觉识别结果快照"，与真实识别服务返回结构一致
 */
public class SeedItems {

    private final FoundItemMapper foundItemMapper;
    private final LostItemMapper lostItemMapper;

    public SeedItems(FoundItemMapper foundItemMapper, LostItemMapper lostItemMapper) {
        this.foundItemMapper = foundItemMapper;
        this.lostItemMapper = lostItemMapper;
    }

    public void seed(SeedContext ctx) {
        seedFound(ctx);
        seedLost(ctx);
    }

    // ---------------------------------------------------------------- 招领信息

    private void seedFound(SeedContext ctx) {
        long admin = ctx.users.get("admin");
        long staff = ctx.users.get("staff");

        // F1 AirPods Pro：主链路样例，已归还（C1），感谢墙上墙
        FoundItem f1 = base("AirPods Pro 白色蓝牙耳机（右耳有磨损）", 201L, ctx.users.get("雨凝不是雨"), "user");
        f1.setImages(JsonUtils.toJson(SeedImages.items("1606220945770-b5b6c2c55bf1")));
        f1.setAiFeatures(JsonUtils.toJson(vision("耳机", "白色", "Apple", "AirPods Pro 2",
                List.of("入耳式", "配充电盒"), List.of("右耳耳机外壳有明显磨损划痕", "充电盒背面贴有浅色贴纸残胶"),
                "1000-2000元", "白色苹果无线耳机一副，右耳外壳磨损明显，随充电盒一起拾获")));
        f1.setDescription("在图书馆三楼自习区座位下拾获。白色 AirPods Pro 耳机一副，装在充电盒内，右耳耳机外壳有较明显的磨损划痕，充电盒背面有贴纸撕除后的残胶。失主可描述贴纸样式核实。");
        f1.setPickupTime(ctx.daysAgo(16, 19, 40));
        f1.setLocationId(103L);
        f1.setLocationDetail("图书馆三楼南自习区 32 号座位桌下");
        f1.setStatus(ItemStatus.FOUND_RETURNED);
        f1.setViewCount(52);
        audit(f1, admin, ctx.daysAgo(15, 10, 12), ctx.daysAgo(15, 9, 5), ctx.daysAgo(12, 23, 20));
        found(ctx, "F1", f1);

        // F2 蓝色迪卡侬折叠雨伞：冒领对照组（C5 被拒+争议仲裁）
        FoundItem f2 = base("蓝色迪卡侬折叠雨伞", 901L, ctx.users.get("雨桐的英语笔记"), "user");
        f2.setImages(JsonUtils.toJson(SeedImages.items("1624144021636-4c114075a41b")));
        f2.setAiFeatures(JsonUtils.toJson(vision("雨伞", "蓝色", "迪卡侬", null,
                List.of("折叠伞", "八骨伞面"), List.of("伞面内侧印有迪卡侬 logo"),
                "50-100元", "蓝色迪卡侬折叠雨伞一把，伞面内侧带品牌标识，伞骨完好")));
        f2.setDescription("一食堂二楼餐椅上拾获。蓝色迪卡侬折叠雨伞，伞面内侧印有品牌 logo，手柄处系有一截黄色挂绳。伞面有少量水渍，应该是雨天落下的。");
        f2.setPickupTime(ctx.daysAgo(14, 12, 30));
        f2.setLocationId(106L);
        f2.setLocationDetail("一食堂二楼靠窗第 8 排餐椅");
        f2.setStatus(ItemStatus.FOUND_OPEN);
        f2.setViewCount(37);
        audit(f2, admin, ctx.daysAgo(13, 9, 40), ctx.daysAgo(13, 8, 50), ctx.daysAgo(9, 18, 0));
        found(ctx, "F2", f2);

        // F3 钥匙串（蓝色小熊挂件）：staff 代管，长期在库（D5）
        FoundItem f3 = base("钥匙串（挂蓝色小熊挂件）", 303L, staff, "staff");
        f3.setImages(JsonUtils.toJson(SeedImages.items("1687363714985-990685339050")));
        f3.setAiFeatures(JsonUtils.toJson(vision("钥匙串", "银色", null, null,
                List.of("金属钥匙 3 把", "毛绒挂件"), List.of("蓝色小熊毛绒挂件", "其中一把为自行车钥匙齿形"),
                "20-50元", "银色金属钥匙三把串在一起，挂蓝色小熊毛绒挂件")));
        f3.setDescription("中心花园长椅上拾获后上交。三把银色钥匙串成一串，挂有一个蓝色小熊毛绒挂件，其中一把为齿形较密的自行车类钥匙。已登记入失物招领处台账。");
        f3.setPickupTime(ctx.daysAgo(26, 16, 20));
        f3.setLocationId(114L);
        f3.setLocationDetail("中心花园北侧长椅（上交失物招领处代管）");
        f3.setStatus(ItemStatus.FOUND_OPEN);
        f3.setViewCount(21);
        audit(f3, admin, ctx.daysAgo(25, 11, 10), ctx.daysAgo(25, 10, 30), ctx.daysAgo(25, 10, 30));
        found(ctx, "F3", f3);

        // F4 黑色长柄雨伞：与 F2 构成颜色对照组（M12 97 分）
        FoundItem f4 = base("黑色长柄雨伞", 901L, ctx.users.get("婉晴爱看三体"), "user");
        f4.setImages(JsonUtils.toJson(SeedImages.items("1519692933481-e162a57d6721")));
        f4.setDescription("二食堂门口伞桶里多出来的。黑色长柄雨伞，木质弯手柄，伞面无破损，伞骨很直。放了一中午没人来拿，怕被别人错拿先带走保管。");
        f4.setPickupTime(ctx.daysAgo(5, 12, 50));
        f4.setLocationId(107L);
        f4.setLocationDetail("二食堂正门内侧伞桶");
        f4.setStatus(ItemStatus.FOUND_OPEN);
        f4.setViewCount(26);
        audit(f4, admin, ctx.daysAgo(4, 10, 30), ctx.daysAgo(4, 9, 45), ctx.daysAgo(4, 9, 45));
        found(ctx, "F4", f4);

        // F5 高等数学课本：低分匹配对照（M5 41 分，书名不符）
        FoundItem f5 = base("高等数学课本（内夹手写笔记）", 401L, ctx.users.get("嘉旭的三分球"), "user");
        f5.setImages(JsonUtils.toJson(SeedImages.items("1512820790803-83ca734da794", "1455390582262-044cdead277a")));
        f5.setAiFeatures(JsonUtils.toJson(vision("教材课本", "蓝白色", "同济大学数学系", "高等数学（上册）第八版",
                List.of("16 开胶装", "封面覆膜"), List.of("内夹约 10 页手写笔记", "扉页有铅笔签名痕迹"),
                "20-50元", "高等数学上册教材一本，内夹多页手写笔记，扉页有签名痕迹")));
        f5.setDescription("图书馆四楼自习区捡到。《高等数学（上册）》同济版教材，内夹大概十页 A4 手写笔记（微积分部分，字迹工整），扉页有铅笔写的名字但被涂掉了。书和笔记对失主应该都很重要。");
        f5.setPickupTime(ctx.daysAgo(21, 20, 10));
        f5.setLocationId(103L);
        f5.setLocationDetail("图书馆四楼自习区 105 号座位");
        f5.setStatus(ItemStatus.FOUND_OPEN);
        f5.setViewCount(33);
        audit(f5, admin, ctx.daysAgo(20, 12, 20), ctx.daysAgo(20, 11, 30), ctx.daysAgo(20, 11, 30));
        found(ctx, "F5", f5);

        // F6 三体（图书馆藏书）：认领竞争样例（C9 被抢先关闭 / C10 通过待归还）
        FoundItem f6 = base("《三体》科幻小说（图书馆藏书）", 404L, ctx.users.get("艺霖的观影手记"), "user");
        f6.setImages(JsonUtils.toJson(SeedImages.items("1524578271613-d550eacf6090")));
        f6.setDescription("图书馆二楼还书车上发现的。《三体》第一部，重庆出版社版，封面贴有学校图书馆的条码（C123.45）和借阅磁条。是馆藏书，失主应该是借阅的同学，书丢了要赔书，尽快来认领吧。");
        f6.setPickupTime(ctx.daysAgo(12, 15, 30));
        f6.setLocationId(103L);
        f6.setLocationDetail("图书馆二楼还书车");
        f6.setStatus(ItemStatus.FOUND_CLAIMING);
        f6.setViewCount(44);
        audit(f6, admin, ctx.daysAgo(12, 13, 10), ctx.daysAgo(12, 12, 20), ctx.daysAgo(7, 19, 0));
        found(ctx, "F6", f6);

        // F7 灰色连帽卫衣：匹配已推送、失主核实中（M13 90 分）
        FoundItem f7 = base("灰色连帽卫衣（袖口磨白）", 501L, ctx.users.get("子辰是三体人"), "user");
        f7.setImages(JsonUtils.toJson(SeedImages.items("1556821840-3a63f95609a7")));
        f7.setAiFeatures(JsonUtils.toJson(vision("上衣/外套", "灰色", null, null,
                List.of("连帽款", "套头卫衣"), List.of("两只袖口磨损发白", "左肘部有一处勾线"),
                "100-300元", "灰色连帽套头卫衣，袖口磨损发白，左肘部有勾线")));
        f7.setDescription("风雨操场看台座位上落下的。灰色连帽卫衣，男款偏大，两只袖口都磨得发白，左肘位置有一处勾线起球。叠得比较整齐，应该是锻炼时脱下的。已洗晒处理，可放心认领。");
        f7.setPickupTime(ctx.daysAgo(18, 18, 0));
        f7.setLocationId(111L);
        f7.setLocationDetail("风雨操场东侧看台第 3 排");
        f7.setStatus(ItemStatus.FOUND_OPEN);
        f7.setViewCount(29);
        audit(f7, admin, ctx.daysAgo(17, 11, 5), ctx.daysAgo(17, 10, 15), ctx.daysAgo(17, 10, 15));
        found(ctx, "F7", f7);

        // F8 膳魔师保温杯：待验证认领（C3）
        FoundItem f8 = base("膳魔师墨绿色保温杯", 601L, ctx.users.get("Jiaxin要过专四"), "user");
        f8.setImages(JsonUtils.toJson(SeedImages.items("1602143407151-7111542de6e8")));
        f8.setAiFeatures(JsonUtils.toJson(vision("保温杯", "墨绿色", "THERMOS 膳魔师", null,
                List.of("500ml 直筒杯", "弹盖杯盖"), List.of("杯身下段有划痕", "杯底圈有磕碰凹痕"),
                "100-300元", "膳魔师墨绿色 500ml 保温杯，杯身有使用划痕，杯底有磕碰")));
        f8.setDescription("一教 203 教室课桌里落下的。膳魔师墨绿色保温杯，杯身下段有几道横向划痕，杯底边缘有一处磕碰的小凹痕。拧开是干净的，杯里没有异味。");
        f8.setPickupTime(ctx.daysAgo(10, 9, 30));
        f8.setLocationId(101L);
        f8.setLocationDetail("一教 203 教室第 5 排课桌内");
        // 认领 C3 尚在待验证（状态机：认领 VERIFIED 后招领才转待认领），保持招领中
        f8.setStatus(ItemStatus.FOUND_OPEN);
        f8.setViewCount(31);
        audit(f8, admin, ctx.daysAgo(9, 11, 15), ctx.daysAgo(9, 10, 40), ctx.daysAgo(3, 17, 0));
        found(ctx, "F8", f8);

        // F9 小米手环8：入库即将逾期样例（D2，入库第 88 天 / 90 天期限）
        FoundItem f9 = base("小米手环8（黑色）", 208L, staff, "staff");
        f9.setImages(JsonUtils.toJson(SeedImages.items("1546868871-7041f2a55e12")));
        f9.setAiFeatures(JsonUtils.toJson(vision("智能穿戴", "黑色", "小米", "手环 8",
                List.of("腕带式", "磁吸充电"), List.of("表带卡扣处有断裂修复痕迹"),
                "200-300元", "黑色小米手环 8，表带卡扣处有修复痕迹，已无电量")));
        f9.setDescription("东区运动场器材室门口拾获后上交。黑色小米手环 8，表带卡扣处有用胶修复的痕迹，拾获时已没电。已入失物招领处台账保管，请失主尽快携凭证认领。");
        f9.setPickupTime(ctx.daysAgo(89, 17, 10));
        f9.setLocationId(206L);
        f9.setLocationDetail("东区运动场器材室门口（上交失物招领处代管）");
        f9.setStatus(ItemStatus.FOUND_OPEN);
        f9.setViewCount(40);
        audit(f9, admin, ctx.daysAgo(88, 10, 50), ctx.daysAgo(88, 10, 0), ctx.daysAgo(88, 10, 0));
        found(ctx, "F9", f9);

        // F10 校园卡：staff 证件核验样例（C6 已归还）
        FoundItem f10 = base("校园卡 21010532", 101L, staff, "staff");
        f10.setImages(JsonUtils.toJson(SeedImages.items("1649694901735-b33d3cf95236")));
        f10.setDescription("三食堂充值窗口外拾获后上交。校园卡一张，卡号 21010532，卡面照片和姓名有磨损。证件卡类物品请失主本人携带有效证件到失物招领处核验办理。");
        f10.setPickupTime(ctx.daysAgo(17, 11, 50));
        f10.setLocationId(108L);
        f10.setLocationDetail("三食堂充值窗口外（上交失物招领处代管）");
        f10.setStatus(ItemStatus.FOUND_RETURNED);
        f10.setViewCount(46);
        audit(f10, admin, ctx.daysAgo(16, 10, 20), ctx.daysAgo(16, 9, 30), ctx.daysAgo(13, 23, 40));
        found(ctx, "F10", f10);

        // F11 银行卡：证件类冒领被拒样例（C8）
        FoundItem f11 = base("银行卡 6222012345671234", 103L, staff, "staff");
        f11.setImages(JsonUtils.toJson(SeedImages.items("1613243555988-441166d4d6fd")));
        f11.setDescription("东食堂自助结算机旁拾获后上交。工商银行储蓄卡一张，卡号见标题。银行卡涉及资金安全，不予线上认领，请持卡人本人携带身份证到失物招领处登记核验后领回。");
        f11.setPickupTime(ctx.daysAgo(11, 12, 20));
        f11.setLocationId(203L);
        f11.setLocationDetail("东食堂自助结算机旁（上交失物招领处代管）");
        f11.setStatus(ItemStatus.FOUND_OPEN);
        f11.setViewCount(35);
        audit(f11, admin, ctx.daysAgo(10, 11, 30), ctx.daysAgo(10, 10, 40), ctx.daysAgo(10, 10, 40));
        found(ctx, "F11", f11);

        // F12 黑色头戴耳机：待验证认领（C2）
        FoundItem f12 = base("黑色头戴式蓝牙耳机", 201L, ctx.users.get("嘉旭的三分球"), "user");
        f12.setImages(JsonUtils.toJson(SeedImages.items("1505740420928-5e560c06d30e")));
        f12.setAiFeatures(JsonUtils.toJson(vision("耳机", "黑色", null, null,
                List.of("头戴式", "包耳式耳罩"), List.of("左耳罩外侧有划痕", "头梁内侧海绵有裂纹"),
                "300-800元", "黑色头戴式蓝牙耳机，耳罩有划痕，头梁海绵有裂纹")));
        f12.setDescription("大学生活动中心排练厅外的长椅上拾获。黑色头戴式蓝牙耳机，左耳罩外侧有一道明显划痕，头梁内侧海绵有一处裂纹，还剩约一半电量。");
        f12.setPickupTime(ctx.daysAgo(7, 21, 30));
        f12.setLocationId(110L);
        f12.setLocationDetail("大学生活动中心排练厅外长椅");
        // 认领 C2 尚在待验证，保持招领中
        f12.setStatus(ItemStatus.FOUND_OPEN);
        f12.setViewCount(28);
        audit(f12, admin, ctx.daysAgo(6, 10, 10), ctx.daysAgo(6, 9, 20), ctx.daysAgo(2, 18, 0));
        found(ctx, "F12", f12);

        // F13 金丝边眼镜：无匹配长期展示样例
        FoundItem f13 = base("金丝边近视眼镜", 902L, ctx.users.get("运豪的公路车"), "user");
        f13.setImages(JsonUtils.toJson(SeedImages.items("1591076482161-42ce6da69f67")));
        f13.setDescription("二教 305 教室讲台上拾获。金丝细框近视眼镜，右镜腿内侧刻有度数参数，配的是粉紫色镜片膜。放在眼镜盒里一起拾获的，盒子是深蓝色硬壳。");
        f13.setPickupTime(ctx.daysAgo(23, 10, 20));
        f13.setLocationId(102L);
        f13.setLocationDetail("二教 305 教室讲台");
        f13.setStatus(ItemStatus.FOUND_OPEN);
        f13.setViewCount(18);
        audit(f13, admin, ctx.daysAgo(22, 11, 40), ctx.daysAgo(22, 10, 50), ctx.daysAgo(22, 10, 50));
        found(ctx, "F13", f13);

        // F14 学生证：待审核样例（刚提交，FOUND_AUDITING）
        FoundItem f14 = base("学生证（软件学院）", 104L, ctx.users.get("俊逸在改bug"), "user");
        f14.setImages(JsonUtils.toJson(SeedImages.items("1671376354112-6de3d08b97af")));
        f14.setDescription("紫荆宿舍区 5 号楼下的快递柜上捡到的学生证，卡套里还有一张一寸照片和健身卡。证件上有学院和姓名，等审核通过后希望失主尽快联系。");
        f14.setPickupTime(ctx.daysAgo(0, 8, 40));
        f14.setLocationId(205L);
        f14.setLocationDetail("紫荆宿舍区 5 号楼快递柜上");
        f14.setStatus(ItemStatus.FOUND_AUDITING);
        f14.setViewCount(2);
        f14.setCreateTime(ctx.daysAgo(0, 9, 5));
        f14.setUpdateTime(ctx.daysAgo(0, 9, 5));
        found(ctx, "F14", f14);

        // F15 捷安特自行车钥匙：通过待归还（C4）
        FoundItem f15 = base("捷安特自行车钥匙", 302L, ctx.users.get("俊逸在改bug"), "user");
        f15.setImages(JsonUtils.toJson(SeedImages.items("1685886069739-c1b96bba7953")));
        f15.setAiFeatures(JsonUtils.toJson(vision("车钥匙", "黑色", "捷安特 GIANT", null,
                List.of("折叠钥匙"), List.of("钥匙环上缠有蓝色胶带"), "10-30元",
                "黑色折叠式自行车钥匙一把，钥匙环缠有蓝色胶带")));
        f15.setDescription("东门校车站候车亭座椅下拾获。捷安特自行车钥匙，黑色折叠款，钥匙环上缠了一圈蓝色电工胶带。停车区就在旁边，失主大概率是骑车来坐校车的。");
        f15.setPickupTime(ctx.daysAgo(9, 8, 30));
        f15.setLocationId(204L);
        f15.setLocationDetail("东门校车站候车亭座椅下");
        f15.setStatus(ItemStatus.FOUND_CLAIMING);
        f15.setViewCount(25);
        audit(f15, admin, ctx.daysAgo(8, 10, 30), ctx.daysAgo(8, 9, 40), ctx.daysAgo(7, 19, 30));
        found(ctx, "F15", f15);

        // F16 U盘：超期无人认领已关闭（FOUND_CLOSED + D4 逾期）
        FoundItem f16 = base("闪迪 U盘（黑色 64GB）", 206L, ctx.users.get("子辰是三体人"), "user");
        f16.setImages(JsonUtils.toJson(SeedImages.items("1587145820098-23e484e69816")));
        f16.setAiFeatures(JsonUtils.toJson(vision("U盘/存储卡", "黑色", "SanDisk 闪迪", "64GB",
                List.of("USB-A 接口", "滑盖外壳"), List.of("外壳尾部拴有短挂绳"), "30-80元",
                "闪迪 64GB 黑色 U 盘，滑盖式外壳，尾部拴有短挂绳")));
        f16.setDescription("实验楼 A 座机房电脑上插着的。闪迪 64GB 黑色 U 盘，滑盖式，尾部拴着一小段挂绳。上交失物招领处入库已超 90 天无人认领，按规定关闭线上招领，实物继续由招领处保管。");
        f16.setPickupTime(ctx.daysAgo(101, 16, 40));
        f16.setLocationId(104L);
        f16.setLocationDetail("实验楼 A 座 302 机房 14 号机");
        f16.setStatus(ItemStatus.FOUND_CLOSED);
        f16.setCloseReason("入库超 90 天无人认领，按平台规则关闭招领，实物由失物招领处继续保管");
        f16.setViewCount(42);
        audit(f16, admin, ctx.daysAgo(100, 10, 30), ctx.daysAgo(100, 9, 20), ctx.daysAgo(8, 17, 0));
        found(ctx, "F16", f16);

        // F17 深蓝双肩包：待验证认领（C7）
        FoundItem f17 = base("深蓝色双肩背包", 904L, ctx.users.get("立扬在画电路"), "user");
        f17.setImages(JsonUtils.toJson(SeedImages.items("1553062407-98eeb64c6a62")));
        f17.setAiFeatures(JsonUtils.toJson(vision("背包箱包", "深蓝色", null, null,
                List.of("双肩包", "多隔层"), List.of("正面拉链头缺一片", "侧袋有黑色水杯渍"),
                "100-300元", "深蓝色双肩电脑包，拉链头有缺损，侧袋有水杯渍")));
        f17.setDescription("大学城地铁口 A 口台阶上拾获。深蓝色双肩包，电脑包样式，正面主袋拉链头缺了一片塑料，侧袋内有黑色水杯渍印。包内未发现贵重物品，已整体交给保卫处登记。");
        f17.setPickupTime(ctx.daysAgo(6, 18, 20));
        f17.setLocationId(207L);
        f17.setLocationDetail("大学城地铁口 A 口台阶");
        // 认领 C7 尚在待验证，保持招领中
        f17.setStatus(ItemStatus.FOUND_OPEN);
        f17.setViewCount(30);
        audit(f17, admin, ctx.daysAgo(5, 10, 20), ctx.daysAgo(5, 9, 30), ctx.daysAgo(1, 19, 0));
        found(ctx, "F17", f17);

        // F18 篮球：历史已归还样例（C11，约一个月前）
        FoundItem f18 = base("斯伯丁篮球", 801L, staff, "staff");
        f18.setImages(JsonUtils.toJson(SeedImages.items("1546519638-68e109498ffc")));
        f18.setAiFeatures(JsonUtils.toJson(vision("球类", "橙色", "SPALDING 斯伯丁", null,
                List.of("7 号球", "室内外两用"), List.of("球面有两处黑色磨痕", "气嘴周围有补胶"),
                "100-200元", "橙色斯伯丁 7 号篮球，球面有磨痕，气嘴周围补过胶")));
        f18.setDescription("风雨操场篮球场边拾获后上交。斯伯丁 7 号篮球，球面有两处明显黑色磨痕，气嘴周围补过胶，气不太足。已入台账，失主已认领归还。");
        f18.setPickupTime(ctx.daysAgo(33, 19, 20));
        f18.setLocationId(111L);
        f18.setLocationDetail("风雨操场 3 号篮球场边（上交失物招领处代管）");
        f18.setStatus(ItemStatus.FOUND_RETURNED);
        f18.setViewCount(36);
        audit(f18, admin, ctx.daysAgo(32, 10, 10), ctx.daysAgo(32, 9, 20), ctx.daysAgo(30, 23, 0));
        found(ctx, "F18", f18);

        // F19 绿色充电宝：历史已归还样例（C12，约一个半月前）
        FoundItem f19 = base("绿色充电宝（20000mAh）", 202L, ctx.users.get("雨桐的英语笔记"), "user");
        f19.setImages(JsonUtils.toJson(SeedImages.items("1566554738544-d962991c3fee")));
        f19.setAiFeatures(JsonUtils.toJson(vision("充电宝", "绿色", "罗马仕", "20000mAh",
                List.of("双向快充", "数显电量"), List.of("外壳边角磕痕", "Type-C 口有使用痕迹"),
                "100-150元", "绿色 20000mAh 充电宝，边角有磕痕，带数显电量")));
        f19.setDescription("一食堂三楼餐桌拾获。绿色罗马仕充电宝，20000mAh，带数显电量，外壳一个边角有磕痕，还连着一根短线一起拾获的。");
        f19.setPickupTime(ctx.daysAgo(48, 12, 40));
        f19.setLocationId(106L);
        f19.setLocationDetail("一食堂三楼靠窗餐桌");
        f19.setStatus(ItemStatus.FOUND_RETURNED);
        f19.setViewCount(27);
        audit(f19, admin, ctx.daysAgo(47, 11, 20), ctx.daysAgo(47, 10, 30), ctx.daysAgo(43, 23, 30));
        found(ctx, "F19", f19);

        // F20 苹果充电器：待审核样例（刚提交，FOUND_AUDITING）
        FoundItem f20 = base("苹果 USB-C 充电器（20W）", 207L, ctx.users.get("墨涵不摸鱼"), "user");
        f20.setImages(JsonUtils.toJson(SeedImages.items("1583863788434-e58a36330cf0")));
        f20.setAiFeatures(JsonUtils.toJson(vision("数据线/充电器", "白色", "Apple", "20W USB-C",
                List.of("折叠插脚", "C to L 线"), List.of("插脚一侧有黑色灼痕"), "100-150元",
                "苹果 20W 白色充电器，插脚一侧有灼痕，配一根充电线")));
        f20.setDescription("桃李宿舍区 2 号楼自习室插座上落下的。苹果 20W 白色充电头，插脚一侧有一小块黑色灼痕，还连着一根 USB-C 充电线。");
        f20.setPickupTime(ctx.daysAgo(0, 12, 30));
        f20.setLocationId(112L);
        f20.setLocationDetail("桃李宿舍区 2 号楼一层自习室插座");
        f20.setStatus(ItemStatus.FOUND_AUDITING);
        f20.setViewCount(3);
        f20.setCreateTime(ctx.daysAgo(0, 13, 5));
        f20.setUpdateTime(ctx.daysAgo(0, 13, 5));
        found(ctx, "F20", f20);
    }

    // ---------------------------------------------------------------- 寻物启事

    private void seedLost(SeedContext ctx) {
        // L1 AirPods Pro：已找回（M1 92 分 / C1 已归还）
        LostItem l1 = lostBase("AirPods Pro 白色蓝牙耳机（右耳有磨损）", 201L, ctx.users.get("墨涵不摸鱼"));
        l1.setImages(JsonUtils.toJson(SeedImages.items("1590658268037-6bf12165a8df")));
        l1.setDescription("晚上在图书馆三楼自习区丢的 AirPods Pro，白色，右耳外壳之前摔过有磨损划痕，充电盒背面原本贴了一张演唱会的贴纸（可能已撕）。里面有我调好的降噪设置，对我来说很重要，捡到的话万分感谢！");
        l1.setLostTime(ctx.daysAgo(15, 21, 30));
        l1.setLocationId(103L);
        l1.setLocationDetail("图书馆三楼南自习区，可能在 30-35 号座位附近");
        l1.setStatus(ItemStatus.LOST_FOUND);
        l1.setViewCount(41);
        l1.setCreateTime(ctx.daysAgo(14, 9, 40));
        l1.setUpdateTime(ctx.daysAgo(12, 15, 20));
        l1.setMatchedFoundId(ctx.found.get("F1"));
                l1.setAuditUserId(ctx.users.get("admin"));
        l1.setAuditTime(ctx.daysAgo(14, 10, 25));
        lost(ctx, "L1", l1);

        // L2 白色有线耳机：刚提交待审核（LOST_AUDITING）
        LostItem l2 = lostBase("白色有线耳机", 201L, ctx.users.get("Jiaxin要过专四"));
        l2.setDescription("早上在一教上完课发现耳机不见了，白色入耳式有线耳机，线控那一侧的线皮有点开裂但能用，耳机上缠了圈透明胶固定。虽然不值钱但用习惯了，捡到的同学麻烦联系我！");
        l2.setLostTime(ctx.daysAgo(0, 10, 30));
        l2.setLocationId(101L);
        l2.setLocationDetail("一教 201 或 205 教室附近");
        l2.setStatus(ItemStatus.LOST_AUDITING);
        l2.setViewCount(1);
        l2.setCreateTime(ctx.daysAgo(0, 11, 20));
        l2.setUpdateTime(ctx.daysAgo(0, 11, 20));
        lost(ctx, "L2", l2);

        // L3 黑色钱包：已关闭（线下找回，LOST_CLOSED）
        LostItem l3 = lostBase("黑色短款钱包", 903L, ctx.users.get("雨桐的英语笔记"));
        l3.setDescription("黑色短款拉链钱包，里面有学生证和少量现金、一张电影会员卡。大概率丢在中心花园到银杏公寓的路上。已在宿管阿姨那里找回，谢谢大家关心！");
        l3.setLostTime(ctx.daysAgo(19, 17, 50));
        l3.setLocationId(114L);
        l3.setLocationDetail("中心花园至银杏公寓区沿路");
        l3.setStatus(ItemStatus.LOST_CLOSED);
        l3.setCloseReason("已在宿舍楼值班室找回，关闭启事");
        l3.setViewCount(15);
        l3.setCreateTime(ctx.daysAgo(18, 9, 30));
        l3.setUpdateTime(ctx.daysAgo(16, 20, 10));
                l3.setAuditUserId(ctx.users.get("admin"));
        l3.setAuditTime(ctx.daysAgo(18, 10, 15));
        lost(ctx, "L3", l3);

        // L4 黑色头戴耳机：寻找中（M2 81 分 / C2 待验证）
        LostItem l4 = lostBase("黑色头戴式蓝牙耳机", 201L, ctx.users.get("浩然同学不秃头"));
        l4.setImages(JsonUtils.toJson(SeedImages.items("1583394838336-acd977736f90")));
        l4.setDescription("在大学生活动中心看完社团排练后丢的。黑色头戴式蓝牙耳机，磨砂黑外壳，头梁内侧海绵有一道裂纹，左耳罩外侧被我磕过一道划痕。攒了很久的钱买的，有消息重谢！");
        l4.setLostTime(ctx.daysAgo(7, 20, 40));
        l4.setLocationId(110L);
        l4.setLocationDetail("大学生活动中心一楼排练厅及门外");
        l4.setStatus(ItemStatus.LOST_SEARCHING);
        l4.setViewCount(22);
        l4.setCreateTime(ctx.daysAgo(6, 10, 20));
        l4.setUpdateTime(ctx.daysAgo(6, 10, 20));
                l4.setAuditUserId(ctx.users.get("admin"));
        l4.setAuditTime(ctx.daysAgo(6, 11, 5));
        lost(ctx, "L4", l4);

        // L5 膳魔师保温杯：寻找中（M3 76 分 / C3 待验证）
        LostItem l5 = lostBase("膳魔师墨绿色保温杯", 601L, ctx.users.get("艺霖的观影手记"));
        l5.setDescription("一教 203 上完课把保温杯落在课桌里了。膳魔师墨绿色 500ml 那款，杯底边缘磕碰出一个小凹痕，杯身下段有几道划痕，杯盖上贴了一圈防止烫手的浅色胶带。家里用的，急寻！");
        l5.setLostTime(ctx.daysAgo(9, 9, 50));
        l5.setLocationId(101L);
        l5.setLocationDetail("一教 203 教室，可能在第 4-6 排课桌");
        l5.setStatus(ItemStatus.LOST_SEARCHING);
        l5.setViewCount(12);
        l5.setCreateTime(ctx.daysAgo(8, 8, 40));
        l5.setUpdateTime(ctx.daysAgo(8, 8, 40));
                l5.setAuditUserId(ctx.users.get("admin"));
        l5.setAuditTime(ctx.daysAgo(8, 9, 30));
        lost(ctx, "L5", l5);

        // L6 黑色长柄雨伞：寻找中（M4 63 分低分对照 / M12 97 分命中）
        LostItem l6 = lostBase("黑色长柄雨伞", 901L, ctx.users.get("立扬在画电路"));
        l6.setImages(JsonUtils.toJson(SeedImages.items("1612827733342-1d73971ef107")));
        l6.setDescription("下雨天在二食堂门口把伞落在伞桶里了。黑色长柄雨伞，木质弯手柄，伞面没有任何图案，伞骨很直。第二天去找已经不在了，希望拿错或捡到的同学还给我，谢谢！");
        l6.setLostTime(ctx.daysAgo(15, 12, 40));
        l6.setLocationId(107L);
        l6.setLocationDetail("二食堂正门内侧伞桶");
        l6.setStatus(ItemStatus.LOST_SEARCHING);
        l6.setViewCount(19);
        l6.setCreateTime(ctx.daysAgo(14, 9, 20));
        l6.setUpdateTime(ctx.daysAgo(14, 9, 20));
                l6.setAuditUserId(ctx.users.get("admin"));
        l6.setAuditTime(ctx.daysAgo(14, 10, 10));
        lost(ctx, "L6", l6);

        // L7 黑色封面书籍：寻找中（M6 88 分 / C9 被抢先关闭）
        LostItem l7 = lostBase("黑色封面小说", 404L, ctx.users.get("婉晴爱看三体"));
        l7.setImages(JsonUtils.toJson(SeedImages.items("1544947950-fa07a98d237f")));
        l7.setDescription("在图书馆二楼自习时丢了一本黑色封面的小说，比较厚的精装书，封面右上角有折痕。是我自己买的书，不是馆藏，求捡到的同学联系我！");
        l7.setLostTime(ctx.daysAgo(13, 16, 20));
        l7.setLocationId(103L);
        l7.setLocationDetail("图书馆二楼还书车附近自习区");
        l7.setStatus(ItemStatus.LOST_SEARCHING);
        l7.setViewCount(16);
        l7.setCreateTime(ctx.daysAgo(12, 8, 50));
        l7.setUpdateTime(ctx.daysAgo(12, 8, 50));
                l7.setAuditUserId(ctx.users.get("admin"));
        l7.setAuditTime(ctx.daysAgo(12, 9, 40));
        lost(ctx, "L7", l7);

        // L8 概率论课本：寻找中（M5 41 分低分对照，书名不符）
        LostItem l8 = lostBase("概率论与数理统计课本", 401L, ctx.users.get("艺霖的观影手记"));
        l8.setImages(JsonUtils.toJson(SeedImages.items("1543002588-bfa74002ed7e")));
        l8.setDescription("把《概率论与数理统计》教材弄丢了，蓝色封面，里面夹着我整理的公式笔记（活页纸），下周就要考试了很着急！可能在图书馆四楼或者食堂。");
        l8.setLostTime(ctx.daysAgo(20, 12, 30));
        l8.setLocationId(103L);
        l8.setLocationDetail("图书馆四楼自习区或三食堂");
        l8.setStatus(ItemStatus.LOST_SEARCHING);
        l8.setViewCount(24);
        l8.setCreateTime(ctx.daysAgo(19, 9, 10));
        l8.setUpdateTime(ctx.daysAgo(19, 9, 10));
                l8.setAuditUserId(ctx.users.get("admin"));
        l8.setAuditTime(ctx.daysAgo(19, 10, 0));
        lost(ctx, "L8", l8);

        // L9 小米手环8：寻找中（M7 84 分，失主长期未处理）
        LostItem l9 = lostBase("小米手环8（黑色）", 208L, ctx.users.get("俊逸在改bug"));
        l9.setDescription("在东区运动场跑步时丢的小米手环 8，黑色，表带卡扣之前断过用胶粘修过，特征很明显。手环里存了我半年的运动数据，捡到的话请务必联系我，有酬谢！");
        l9.setLostTime(ctx.daysAgo(86, 17, 30));
        l9.setLocationId(206L);
        l9.setLocationDetail("东区运动场塑胶跑道或器材室附近");
        l9.setStatus(ItemStatus.LOST_SEARCHING);
        l9.setViewCount(38);
        l9.setCreateTime(ctx.daysAgo(85, 8, 30));
        l9.setUpdateTime(ctx.daysAgo(85, 8, 30));
                l9.setAuditUserId(ctx.users.get("admin"));
        l9.setAuditTime(ctx.daysAgo(85, 9, 20));
        lost(ctx, "L9", l9);

        // L10 校园卡：已找回（M8 95 分 / C6 证件核验归还）
        LostItem l10 = lostBase("校园卡 21010532", 101L, ctx.users.get("思雨的机械图纸"));
        l10.setDescription("校园卡丢了，卡号 21010532，机械学院的。最后用卡是在三食堂充值窗口充值，之后可能落在那边了。补卡要排队很久，捡到的同学麻烦联系我，请奶茶感谢！");
        l10.setLostTime(ctx.daysAgo(16, 12, 10));
        l10.setLocationId(108L);
        l10.setLocationDetail("三食堂充值窗口附近");
        l10.setStatus(ItemStatus.LOST_FOUND);
        l10.setViewCount(35);
        l10.setCreateTime(ctx.daysAgo(15, 9, 40));
        l10.setUpdateTime(ctx.daysAgo(13, 16, 40));
        l10.setMatchedFoundId(ctx.found.get("F10"));
                l10.setAuditUserId(ctx.users.get("admin"));
        l10.setAuditTime(ctx.daysAgo(15, 10, 25));
        lost(ctx, "L10", l10);

        // L11 银行卡：寻找中（M9 93 分 / C8 冒领被拒）
        LostItem l11 = lostBase("银行卡 6222012345671234", 103L, ctx.users.get("艺霖的观影手记"));
        l11.setImages(JsonUtils.toJson(SeedImages.items("1563013544-824ae1b704d3")));
        l11.setDescription("工商银行储蓄卡丢了，卡号见标题（6222 开头尾号 1234）。中午在东食堂自助机缴费后就不见了，可能是落在机器旁边。已经口头挂失，捡到的同学还是希望联系我，去招领处核验领回，谢谢！");
        l11.setLostTime(ctx.daysAgo(8, 12, 30));
        l11.setLocationId(203L);
        l11.setLocationDetail("东食堂自助结算机旁");
        l11.setStatus(ItemStatus.LOST_SEARCHING);
        l11.setViewCount(20);
        l11.setCreateTime(ctx.daysAgo(7, 9, 20));
        l11.setUpdateTime(ctx.daysAgo(7, 9, 20));
                l11.setAuditUserId(ctx.users.get("admin"));
        l11.setAuditTime(ctx.daysAgo(7, 10, 10));
        lost(ctx, "L11", l11);

        // L12 深蓝双肩包：寻找中（M10 87 分 / C7 待验证）
        LostItem l12 = lostBase("深蓝色双肩背包", 904L, ctx.users.get("Jiaxin要过专四"));
        l12.setDescription("从大学城地铁口回学校时背包不见了。深蓝色电脑包样式的双肩包，正面拉链头缺了一小片，侧袋装水杯的位置有一圈黑色渍印。包里有课本和充电器，损失不大但课本要用的！");
        l12.setLostTime(ctx.daysAgo(5, 19, 10));
        l12.setLocationId(207L);
        l12.setLocationDetail("大学城地铁口 A 口至学校东门沿路");
        l12.setStatus(ItemStatus.LOST_SEARCHING);
        l12.setViewCount(13);
        l12.setCreateTime(ctx.daysAgo(4, 8, 40));
        l12.setUpdateTime(ctx.daysAgo(4, 8, 40));
                l12.setAuditUserId(ctx.users.get("admin"));
        l12.setAuditTime(ctx.daysAgo(4, 9, 30));
        lost(ctx, "L12", l12);

        // L13 绿色充电宝：已找回（M14 86 分 / C12 历史归还）
        LostItem l13 = lostBase("绿色充电宝（20000mAh）", 202L, ctx.users.get("俊逸在改bug"));
        l13.setDescription("绿色罗马仕充电宝丢了，20000mAh 带数显电量的那种，一个边角有磕痕。中午在一食堂三楼吃饭时还在用，走的时候忘拿了。捡到的好心人请联系我，谢谢！");
        l13.setLostTime(ctx.daysAgo(47, 12, 50));
        l13.setLocationId(106L);
        l13.setLocationDetail("一食堂三楼靠窗餐桌");
        l13.setStatus(ItemStatus.LOST_FOUND);
        l13.setViewCount(17);
        l13.setCreateTime(ctx.daysAgo(46, 9, 30));
        l13.setUpdateTime(ctx.daysAgo(44, 17, 30));
        l13.setMatchedFoundId(ctx.found.get("F19"));
                l13.setAuditUserId(ctx.users.get("admin"));
        l13.setAuditTime(ctx.daysAgo(46, 10, 15));
        lost(ctx, "L13", l13);

        // L14 捷安特自行车钥匙：已找回（M11 96 分 / C4 通过待归还）
        LostItem l14 = lostBase("捷安特自行车钥匙", 302L, ctx.users.get("运豪的公路车"));
        l14.setDescription("车钥匙丢了！捷安特自行车的黑色折叠钥匙，我在钥匙环上缠了一圈蓝色胶带做标记。车还锁在东门校车站旁边的停车区，没法骑车回宿舍，急寻捡到的同学！");
        l14.setLostTime(ctx.daysAgo(9, 8, 50));
        l14.setLocationId(204L);
        l14.setLocationDetail("东门校车站候车亭及停车区");
        l14.setStatus(ItemStatus.LOST_FOUND);
        l14.setViewCount(23);
        l14.setCreateTime(ctx.daysAgo(8, 7, 40));
        l14.setUpdateTime(ctx.daysAgo(7, 11, 30));
        l14.setMatchedFoundId(ctx.found.get("F15"));
                l14.setAuditUserId(ctx.users.get("admin"));
        l14.setAuditTime(ctx.daysAgo(8, 8, 30));
        lost(ctx, "L14", l14);

        // L15 三体：已找回（M15 98 分 / C10 通过待归还）
        LostItem l15 = lostBase("《三体》科幻小说（图书馆借阅）", 404L, ctx.users.get("子辰是三体人"));
        l15.setDescription("从图书馆借的《三体》第一部弄丢了！重庆出版社黑色封面那版，书脊贴着图书馆条码 C123.45。马上到归还日期了，找不回来要按丢失赔偿。应该是在图书馆二楼还书时落下的，捡到的同学求联系！");
        l15.setLostTime(ctx.daysAgo(12, 16, 40));
        l15.setLocationId(103L);
        l15.setLocationDetail("图书馆二楼还书车附近");
        l15.setStatus(ItemStatus.LOST_FOUND);
        l15.setViewCount(29);
        l15.setCreateTime(ctx.daysAgo(11, 9, 20));
        l15.setUpdateTime(ctx.daysAgo(7, 11, 0));
        l15.setMatchedFoundId(ctx.found.get("F6"));
                l15.setAuditUserId(ctx.users.get("admin"));
        l15.setAuditTime(ctx.daysAgo(11, 10, 10));
        lost(ctx, "L15", l15);

        // L16 黑框近视眼镜：寻找中（与 F13 特征不符，无匹配记录）
        LostItem l16 = lostBase("黑框近视眼镜", 902L, ctx.users.get("雨凝不是雨"));
        l16.setDescription("黑色粗框近视眼镜丢了，配的是防蓝光镜片，右镜腿螺丝松过用蓝色的小螺丝换过。可能在二教上课或者食堂，没有眼镜真的很不方便，捡到请一定联系我！");
        l16.setLostTime(ctx.daysAgo(22, 11, 30));
        l16.setLocationId(102L);
        l16.setLocationDetail("二教或一食堂附近");
        l16.setStatus(ItemStatus.LOST_SEARCHING);
        l16.setViewCount(11);
        l16.setCreateTime(ctx.daysAgo(21, 8, 50));
        l16.setUpdateTime(ctx.daysAgo(21, 8, 50));
                l16.setAuditUserId(ctx.users.get("admin"));
        l16.setAuditTime(ctx.daysAgo(21, 9, 40));
        lost(ctx, "L16", l16);

        // L17 灰色连帽卫衣：寻找中（M13 90 分，失主核实中）
        LostItem l17 = lostBase("灰色连帽卫衣（袖口磨白）", 501L, ctx.users.get("雨桐的英语笔记"));
        l17.setImages(JsonUtils.toJson(SeedImages.items("1517677208171-0bc6725a3e60")));
        l17.setDescription("灰色连帽卫衣丢了，男款偏大码，两只袖口都磨得起毛发白，左肘上还有一处勾线。在风雨操场看完比赛回宿舍就找不到了，很喜欢的衣服，捡到的同学麻烦联系我！");
        l17.setLostTime(ctx.daysAgo(17, 18, 40));
        l17.setLocationId(111L);
        l17.setLocationDetail("风雨操场看台或更衣室附近");
        l17.setStatus(ItemStatus.LOST_SEARCHING);
        l17.setViewCount(14);
        l17.setCreateTime(ctx.daysAgo(16, 8, 30));
        l17.setUpdateTime(ctx.daysAgo(16, 8, 30));
        l17.setAuditUserId(ctx.users.get("admin"));
        l17.setAuditTime(ctx.daysAgo(16, 9, 20));
        lost(ctx, "L17", l17);

        // L18 金色细项链：寻找中（覆盖首饰类目，暂无对应招领）
        LostItem l18 = lostBase("金色细项链（字母坠）", 702L, ctx.users.get("Jiaxin要过专四"));
        l18.setDescription("金色细款项链，吊坠是一个小写字母 j，链扣那一侧有一节链环之前被拉直过。周六在大学生活动中心看演出时还戴着，回家就发现没了，应该是在人群里被蹭掉的。");
        l18.setLostTime(ctx.daysAgo(7, 21, 0));
        l18.setLocationId(110L);
        l18.setLocationDetail("大学生活动中心演出厅内");
        l18.setStatus(ItemStatus.LOST_SEARCHING);
        l18.setViewCount(9);
        l18.setCreateTime(ctx.daysAgo(7, 22, 15));
        l18.setUpdateTime(ctx.daysAgo(7, 22, 15));
        l18.setAuditUserId(ctx.users.get("admin"));
        l18.setAuditTime(ctx.daysAgo(6, 9, 30));
        lost(ctx, "L18", l18);
    }

    // ---------------------------------------------------------------- 公共构造

    /** 设置招领信息公共字段（时间相关字段由调用方按事件时间线回填） */
    private FoundItem base(String title, Long categoryId, Long userId, String source) {
        FoundItem item = new FoundItem();
        item.setTitle(title);
        item.setCategoryId(categoryId);
        item.setUserId(userId);
        item.setSource(source);
        return item;
    }

    private LostItem lostBase(String title, Long categoryId, Long userId) {
        LostItem item = new LostItem();
        item.setTitle(title);
        item.setCategoryId(categoryId);
        item.setUserId(userId);
        return item;
    }

    /** 审核通过留痕：审核人、审核时间、发布时间、最后状态变更时间 */
    private void audit(FoundItem item, Long auditUserId, java.time.LocalDateTime auditTime,
                       java.time.LocalDateTime createTime, java.time.LocalDateTime updateTime) {
        item.setAuditUserId(auditUserId);
        item.setAuditTime(auditTime);
        item.setCreateTime(createTime);
        item.setUpdateTime(updateTime);
    }

    /** 视觉识别结果快照（与 VisionResult 字段结构一致） */
    private Map<String, Object> vision(String categoryName, String color, String brand, String model,
                                       List<String> styleFeatures, List<String> distinctFeatures,
                                       String valueRange, String summary) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("categoryName", categoryName);
        map.put("color", color);
        map.put("brand", brand);
        map.put("model", model);
        map.put("styleFeatures", styleFeatures);
        map.put("distinctFeatures", distinctFeatures);
        map.put("valueRange", valueRange);
        map.put("summary", summary);
        return map;
    }

    // ---------------------------------------------------------------- 幂等插入

    private void found(SeedContext ctx, String key, FoundItem item) {
        FoundItem exist = foundItemMapper.selectOne(Wrappers.<FoundItem>lambdaQuery()
                .eq(FoundItem::getTitle, item.getTitle())
                .eq(FoundItem::getUserId, item.getUserId())
                .last("LIMIT 1"));
        if (exist != null) {
            ctx.found.put(key, exist.getId());
            return;
        }
        foundItemMapper.insert(item);
        ctx.found.put(key, item.getId());
    }

    private void lost(SeedContext ctx, String key, LostItem item) {
        LostItem exist = lostItemMapper.selectOne(Wrappers.<LostItem>lambdaQuery()
                .eq(LostItem::getTitle, item.getTitle())
                .eq(LostItem::getUserId, item.getUserId())
                .last("LIMIT 1"));
        if (exist != null) {
            ctx.lost.put(key, exist.getId());
            return;
        }
        lostItemMapper.insert(item);
        ctx.lost.put(key, item.getId());
    }
}
