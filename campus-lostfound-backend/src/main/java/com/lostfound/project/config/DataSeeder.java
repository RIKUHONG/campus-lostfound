package com.lostfound.project.config;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.lostfound.project.config.seed.SeedCatalog;
import com.lostfound.project.config.seed.SeedClaims;
import com.lostfound.project.config.seed.SeedContent;
import com.lostfound.project.config.seed.SeedContext;
import com.lostfound.project.config.seed.SeedItems;
import com.lostfound.project.config.seed.SeedMatches;
import com.lostfound.project.entity.SysConfig;
import com.lostfound.project.entity.User;
import com.lostfound.project.entity.UserProfile;
import com.lostfound.project.mapper.ClaimMapper;
import com.lostfound.project.mapper.DepotItemMapper;
import com.lostfound.project.mapper.FoundItemMapper;
import com.lostfound.project.mapper.GuideMapper;
import com.lostfound.project.mapper.LostItemMapper;
import com.lostfound.project.mapper.MatchRecordMapper;
import com.lostfound.project.mapper.NoticeMapper;
import com.lostfound.project.mapper.NotificationMapper;
import com.lostfound.project.mapper.SysConfigMapper;
import com.lostfound.project.mapper.ThanksMapper;
import com.lostfound.project.mapper.UserMapper;
import com.lostfound.project.mapper.UserProfileMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

/**
 * 引导数据播种器：应用启动后自动执行一次（CommandLineRunner）。
 * 完整初始数据由 database/init.sql 导入，包含播种版本标记，避免重复补种。
 * 幂等设计：sys_config 记录 seed.version 标记整体已播种，且每类数据均按业务键做存在性检查，
 * 任意一步失败后重启可断点续种，不会产生重复数据；密码统一由 passwordEncoder 生成，不在源码中存放明文哈希
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class DataSeeder implements CommandLineRunner {

    private static final String SEED_VERSION_KEY = "seed.version";
    /** 种子数据版本：调整种子内容后递增，即可在下次启动时补种 */
    private static final String SEED_VERSION = "1.2.0";
    private static final String DEFAULT_PASSWORD = "123456";

    private final UserMapper userMapper;
    private final UserProfileMapper userProfileMapper;
    private final com.lostfound.project.mapper.CategoryMapper categoryMapper;
    private final com.lostfound.project.mapper.LocationMapper locationMapper;
    private final FoundItemMapper foundItemMapper;
    private final LostItemMapper lostItemMapper;
    private final MatchRecordMapper matchRecordMapper;
    private final ClaimMapper claimMapper;
    private final DepotItemMapper depotItemMapper;
    private final ThanksMapper thanksMapper;
    private final NoticeMapper noticeMapper;
    private final GuideMapper guideMapper;
    private final NotificationMapper notificationMapper;
    private final SysConfigMapper sysConfigMapper;
    private final PasswordEncoder passwordEncoder;

    @Override
    public void run(String... args) {
        if (seeded()) {
            log.info("[Seed] seed.version={} 演示数据已播种，跳过", SEED_VERSION);
            return;
        }
        log.info("[Seed] 开始播种演示数据 ...");
        try {
            SeedContext ctx = new SeedContext();
            seedUsers(ctx);
            // 字典与平台参数（与 init.sql 字典段一致，缺失自愈，保证种子物品分类/地点引用不悬空）
            new SeedCatalog(categoryMapper, locationMapper, sysConfigMapper, noticeMapper).seed(ctx);
            new SeedItems(foundItemMapper, lostItemMapper).seed(ctx);
            new SeedMatches(matchRecordMapper, notificationMapper, foundItemMapper, lostItemMapper).seed(ctx);
            new SeedClaims(claimMapper, depotItemMapper, thanksMapper, notificationMapper, foundItemMapper).seed(ctx);
            new SeedContent(noticeMapper, guideMapper, notificationMapper, userMapper).seed(ctx);
            markSeeded();
            log.info("[Seed] 演示数据播种完成：用户 / 招领 / 寻物 / 匹配 / 认领 / 台账 / 感谢 / 公告 / 指南");
        } catch (Exception e) {
            // 播种失败不阻断应用启动，重启后按存在性检查断点续种
            log.error("[Seed] 演示数据播种中断：{}", e.getMessage(), e);
        }
    }

    // ---------------------------------------------------------------- 播种标记

    private boolean seeded() {
        SysConfig config = sysConfigMapper.selectOne(Wrappers.<SysConfig>lambdaQuery()
                .eq(SysConfig::getConfigKey, SEED_VERSION_KEY)
                .last("LIMIT 1"));
        return config != null && SEED_VERSION.equals(config.getConfigValue());
    }

    private void markSeeded() {
        SysConfig config = sysConfigMapper.selectOne(Wrappers.<SysConfig>lambdaQuery()
                .eq(SysConfig::getConfigKey, SEED_VERSION_KEY)
                .last("LIMIT 1"));
        if (config == null) {
            config = new SysConfig();
            config.setConfigKey(SEED_VERSION_KEY);
            config.setConfigValue(SEED_VERSION);
            config.setDescription("演示数据播种版本标记（由 DataSeeder 维护，请勿删除）");
            config.setDeleted(0);
            sysConfigMapper.insert(config);
        } else {
            config.setConfigValue(SEED_VERSION);
            sysConfigMapper.updateById(config);
        }
    }

    // ---------------------------------------------------------------- 用户与档案

    /**
     * 用户播种：admin / staff / user 三个引导账号（init.sql）补全为演示角色，
     * 另建 13 名师生用户与 1 名招领处核验员工，密码统一为 123456（BCrypt 编码）
     */
    private void seedUsers(SeedContext ctx) {
        // 引导账号 → 演示角色（用户名 admin/staff/user 保留供 README 与开发清单引用；头像统一换真实网络头像）
        upsert(ctx, "admin", "系统管理员", "admin", "M", 35, "平台管理员账号",
                "https://img0.baidu.com/it/u=891437600,1120368072&fm=253&fmt=auto&app=138&f=JPEG?w=500&h=500", "13800000001",
                "admin@lostfound.edu.cn", null, "失物招领处");
        upsert(ctx, "staff", "王建国", "staff", "M", 41, "失物招领处值班老师，负责实物登记与证件核验",
                "https://img2.baidu.com/it/u=3860474024,2448638288&fm=253&fmt=auto&app=138&f=JPEG?w=500&h=500", "13800000002",
                "wangjianguo@lostfound.edu.cn", null, "失物招领处");
        upsert(ctx, "user", "体验用户", "user", "M", 21, "平台演示账号",
                "https://img2.baidu.com/it/u=1167210865,82153054&fm=253&fmt=auto&app=138&f=JPEG?w=500&h=500", "13800000003",
                "user@stu.edu.cn", "202399999", "计算机学院");

        // 师生用户（13 名）：用户名/昵称为大学生风格网名（中文为主，少量英文/科幻元素），
        // 邮箱按高校惯例用学号前缀，头像按性别取真实网络头像
        upsert(ctx, "墨涵不摸鱼", "墨涵不摸鱼", "user", "M", 21, "计算机学院 2023 级本科生",
                "https://img1.baidu.com/it/u=3846716704,2766467650&fm=253&fmt=auto&app=138&f=JPEG?w=500&h=500", "13812340001",
                "202311501@stu.edu.cn", "202311501", "计算机学院");
        upsert(ctx, "雨凝不是雨", "雨凝不是雨", "user", "F", 20, "计算机学院 2023 级本科生",
                "https://img0.baidu.com/it/u=3621150585,625032093&fm=253&fmt=auto&app=138&f=JPEG?w=500&h=500", "13812340002",
                "202311502@stu.edu.cn", "202311502", "计算机学院");
        upsert(ctx, "雨桐的英语笔记", "雨桐的英语笔记", "user", "F", 20, "外国语学院 2023 级本科生",
                "https://img2.baidu.com/it/u=636544042,2720245012&fm=253&fmt=auto&app=138&f=JPEG?w=500&h=500", "13812340003",
                "202321603@stu.edu.cn", "202321603", "外国语学院");
        upsert(ctx, "婉晴爱看三体", "婉晴爱看三体", "user", "F", 21, "经济管理学院 2023 级本科生",
                "https://img1.baidu.com/it/u=3603924738,273921639&fm=253&fmt=auto&app=138&f=JPEG?w=500&h=500", "13812340004",
                "202331704@stu.edu.cn", "202331704", "经济管理学院");
        upsert(ctx, "俊逸在改bug", "俊逸在改bug", "user", "M", 21, "软件学院 2023 级本科生",
                "https://img2.baidu.com/it/u=3834999458,3821840406&fm=253&fmt=auto&app=138&f=JPEG?w=500&h=500", "13812340005",
                "202311805@stu.edu.cn", "202311805", "软件学院");
        upsert(ctx, "浩然同学不秃头", "浩然同学不秃头", "user", "M", 22, "软件学院 2022 级本科生",
                "https://img2.baidu.com/it/u=2120844595,1211851230&fm=253&fmt=auto&app=138&f=JPEG?w=500&h=500", "13812340006",
                "202311806@stu.edu.cn", "202311806", "软件学院");
        upsert(ctx, "思雨的机械图纸", "思雨的机械图纸", "user", "F", 20, "机械工程学院 2023 级本科生",
                "https://img1.baidu.com/it/u=3368045019,2047878901&fm=253&fmt=auto&app=138&f=JPEG?w=500&h=500", "13812340007",
                "202341107@stu.edu.cn", "202341107", "机械工程学院");
        upsert(ctx, "子辰是三体人", "子辰是三体人", "user", "M", 21, "材料科学与工程学院 2023 级本科生",
                "https://img2.baidu.com/it/u=1301878666,3522822377&fm=253&fmt=auto&app=120&f=JPEG?w=800&h=800", "13812340008",
                "202351108@stu.edu.cn", "202351108", "材料科学与工程学院");
        upsert(ctx, "嘉旭的三分球", "嘉旭的三分球", "user", "M", 20, "软件学院 2023 级本科生",
                "https://img1.baidu.com/it/u=2907521993,3901518141&fm=253&fmt=auto&app=138&f=JPEG?w=500&h=500", "13812340009",
                "202311809@stu.edu.cn", "202311809", "软件学院");
        upsert(ctx, "立扬在画电路", "立扬在画电路", "user", "M", 22, "电气工程学院 2022 级本科生",
                "https://img0.baidu.com/it/u=1446259525,351217089&fm=253&fmt=auto&app=138&f=JPEG?w=500&h=500", "13812340010",
                "202361110@stu.edu.cn", "202361110", "电气工程学院");
        upsert(ctx, "运豪的公路车", "运豪的公路车", "user", "M", 21, "土木工程学院 2023 级本科生",
                "https://img0.baidu.com/it/u=874126560,201987805&fm=253&fmt=auto&app=138&f=JPEG?w=500&h=500", "13812340011",
                "202371111@stu.edu.cn", "202371111", "土木工程学院");
        upsert(ctx, "艺霖的观影手记", "艺霖的观影手记", "user", "F", 20, "人文学院 2023 级本科生",
                "https://img1.baidu.com/it/u=723103864,2877421529&fm=253&fmt=auto&app=138&f=JPEG?w=500&h=500", "13812340012",
                "202381112@stu.edu.cn", "202381112", "人文学院");
        upsert(ctx, "Jiaxin要过专四", "Jiaxin要过专四", "user", "F", 21, "外国语学院 2023 级本科生",
                "https://img0.baidu.com/it/u=61445774,3060630866&fm=253&fmt=auto&app=138&f=JPEG?w=500&h=500", "13812340013",
                "202321613@stu.edu.cn", "202321613", "外国语学院");

        // 招领处核验员工
        upsert(ctx, "liuyan", "刘燕", "staff", "F", 32, "失物招领处核验专员，负责证件类认领核验",
                "https://img2.baidu.com/it/u=2294702446,3660728193&fm=253&fmt=auto&app=138&f=JPEG?w=500&h=500", "13812340014",
                "liuyan@lostfound.edu.cn", null, "失物招领处");
    }

    /**
     * 幂等建号：已存在则仅补全资料（保留原密码），不存在则新建并编码默认密码；
     * studentNo 非空时同步维护用户档案（user_profile）
     */
    private void upsert(SeedContext ctx, String username, String nickname, String role, String gender,
                        int age, String bio, String avatar, String phone, String email,
                        String studentNo, String department) {
        User user = userMapper.selectOne(Wrappers.<User>lambdaQuery()
                .eq(User::getUsername, username)
                .last("LIMIT 1"));
        boolean exists = user != null;
        if (!exists) {
            user = new User();
            user.setUsername(username);
            user.setPassword(passwordEncoder.encode(DEFAULT_PASSWORD));
        }
        user.setNickname(nickname);
        user.setRole(role);
        user.setGender(gender);
        user.setAge(age);
        user.setBio(bio);
        // 补种只为新账号设置初始头像，保留已有用户自行维护的头像。
        if (!exists) user.setAvatar(avatar);
        user.setPhone(phone);
        user.setEmail(email);
        user.setStatus(1);
        if (exists) {
            userMapper.updateById(user);
        } else {
            userMapper.insert(user);
        }
        ctx.users.put(username, user.getId());

        if (studentNo != null || department != null) {
            UserProfile profile = userProfileMapper.selectOne(Wrappers.<UserProfile>lambdaQuery()
                    .eq(UserProfile::getUserId, user.getId())
                    .last("LIMIT 1"));
            boolean profileExists = profile != null;
            if (!profileExists) {
                profile = new UserProfile();
                profile.setUserId(user.getId());
            }
            profile.setStudentNo(studentNo);
            profile.setDepartment(department);
            profile.setContactPhone(phone);
            if (profileExists) {
                userProfileMapper.updateById(profile);
            } else {
                userProfileMapper.insert(profile);
            }
        }
    }
}
