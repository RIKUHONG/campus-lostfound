package com.lostfound.project.config.seed;

import com.lostfound.project.entity.Category;
import com.lostfound.project.entity.Location;
import com.lostfound.project.entity.Notice;
import com.lostfound.project.entity.SysConfig;
import com.lostfound.project.mapper.CategoryMapper;
import com.lostfound.project.mapper.LocationMapper;
import com.lostfound.project.mapper.NoticeMapper;
import com.lostfound.project.mapper.SysConfigMapper;

import java.time.LocalDateTime;

/**
 * 字典与平台参数基础种子（与 database/init.sql 字典段完全一致，id 显式固定，
 * 供 SeedItems/SeedClaims/SeedMatches 按固定 id 引用）。
 * 幂等：按 id 逐条 upsert——已存在仅校正名称/排序/标记，缺失则补插。
 * 目的：保证"后端启动即具备完整字典"，即使数据库只用旧版 init.sql 建过表
 * （字典段缺失）也能自愈，避免种子物品的分类/地点悬空导致功能链断裂。
 */
public class SeedCatalog {

    private final CategoryMapper categoryMapper;
    private final LocationMapper locationMapper;
    private final SysConfigMapper sysConfigMapper;
    private final NoticeMapper noticeMapper;

    public SeedCatalog(CategoryMapper categoryMapper, LocationMapper locationMapper,
                       SysConfigMapper sysConfigMapper, NoticeMapper noticeMapper) {
        this.categoryMapper = categoryMapper;
        this.locationMapper = locationMapper;
        this.sysConfigMapper = sysConfigMapper;
        this.noticeMapper = noticeMapper;
    }

    public void seed(SeedContext ctx) {
        seedCategories();
        seedLocations();
        seedConfigs();
        seedBootstrapNotice(ctx);
    }

    // ---------------------------------------------------------------- 物品分类（9 大类 + 41 子类，证件卡类 sensitive=1）

    private void seedCategories() {
        // {id, parentId, name, sortOrder, sensitive}
        Object[][] rows = {
                {1L, 0L, "证件卡类", 1, 1},
                {101L, 1L, "校园卡", 1, 1},
                {102L, 1L, "身份证", 2, 1},
                {103L, 1L, "银行卡", 3, 1},
                {104L, 1L, "学生证", 4, 1},
                {105L, 1L, "社保卡", 5, 1},
                {106L, 1L, "工作证", 6, 1},
                {10L, 0L, "电子设备", 2, 0},
                {201L, 10L, "耳机", 1, 0},
                {202L, 10L, "充电宝", 2, 0},
                {203L, 10L, "手机", 3, 0},
                {204L, 10L, "平板电脑", 4, 0},
                {205L, 10L, "笔记本电脑", 5, 0},
                {206L, 10L, "U盘/存储卡", 6, 0},
                {207L, 10L, "数据线/充电器", 7, 0},
                {208L, 10L, "智能穿戴设备", 8, 0},
                {20L, 0L, "钥匙", 3, 0},
                {301L, 20L, "门禁钥匙", 1, 0},
                {302L, 20L, "车钥匙", 2, 0},
                {303L, 20L, "钥匙串", 3, 0},
                {30L, 0L, "书籍资料", 4, 0},
                {401L, 30L, "教材课本", 1, 0},
                {402L, 30L, "笔记本/笔记", 2, 0},
                {403L, 30L, "文件资料", 3, 0},
                {404L, 30L, "其他图书", 4, 0},
                {40L, 0L, "衣物", 5, 0},
                {501L, 40L, "上衣/外套", 1, 0},
                {502L, 40L, "裤装", 2, 0},
                {503L, 40L, "帽子/围巾/手套", 3, 0},
                {504L, 40L, "鞋子", 4, 0},
                {50L, 0L, "水杯", 6, 0},
                {601L, 50L, "保温杯", 1, 0},
                {602L, 50L, "运动水壶", 2, 0},
                {603L, 50L, "普通水杯", 3, 0},
                {60L, 0L, "首饰手表", 7, 0},
                {701L, 60L, "手表", 1, 0},
                {702L, 60L, "手链/项链", 2, 0},
                {703L, 60L, "戒指", 3, 0},
                {704L, 60L, "耳饰", 4, 0},
                {70L, 0L, "运动器材", 8, 0},
                {801L, 70L, "球类", 1, 0},
                {802L, 70L, "球拍", 2, 0},
                {803L, 70L, "运动护具", 3, 0},
                {80L, 0L, "其他物品", 9, 0},
                {901L, 80L, "雨伞", 1, 0},
                {902L, 80L, "眼镜", 2, 0},
                {903L, 80L, "钱包/卡包", 3, 0},
                {904L, 80L, "背包/箱包", 4, 0},
                {905L, 80L, "文具", 5, 0},
                {906L, 80L, "其他物品", 6, 0},
        };
        for (Object[] row : rows) {
            Long id = (Long) row[0];
            Category exists = categoryMapper.selectById(id);
            Category category = exists != null ? exists : new Category();
            category.setId(id);
            category.setParentId((Long) row[1]);
            category.setName((String) row[2]);
            category.setSortOrder((Integer) row[3]);
            category.setSensitive((Integer) row[4]);
            category.setStatus(1);
            category.setDeleted(0);
            if (exists != null) {
                categoryMapper.updateById(category);
            } else {
                categoryMapper.insert(category);
            }
        }
    }

    // ---------------------------------------------------------------- 地点字典（2 校区 + 21 建筑/区域）

    private void seedLocations() {
        // {id, parentId, name, type, sortOrder}
        Object[][] rows = {
                {1L, 0L, "主校区", "campus", 1},
                {101L, 1L, "第一教学楼", "building", 1},
                {102L, 1L, "第二教学楼", "building", 2},
                {103L, 1L, "图书馆", "building", 3},
                {104L, 1L, "实验楼A座", "building", 4},
                {105L, 1L, "实验楼B座", "building", 5},
                {106L, 1L, "一食堂", "building", 6},
                {107L, 1L, "二食堂", "building", 7},
                {108L, 1L, "三食堂", "building", 8},
                {109L, 1L, "行政楼", "building", 9},
                {110L, 1L, "大学生活动中心", "building", 10},
                {111L, 1L, "风雨操场", "zone", 11},
                {112L, 1L, "桃李宿舍区", "zone", 12},
                {113L, 1L, "银杏公寓区", "zone", 13},
                {114L, 1L, "中心花园", "zone", 14},
                {2L, 0L, "东校区", "campus", 2},
                {201L, 2L, "东教学楼", "building", 1},
                {202L, 2L, "东区图书馆", "building", 2},
                {203L, 2L, "东食堂", "building", 3},
                {204L, 2L, "东门校车站", "zone", 4},
                {205L, 2L, "紫荆宿舍区", "zone", 5},
                {206L, 2L, "东区运动场", "zone", 6},
                {207L, 2L, "大学城地铁口", "zone", 7},
        };
        for (Object[] row : rows) {
            Long id = (Long) row[0];
            Location exists = locationMapper.selectById(id);
            Location location = exists != null ? exists : new Location();
            location.setId(id);
            location.setParentId((Long) row[1]);
            location.setName((String) row[2]);
            location.setType((String) row[3]);
            location.setSortOrder((Integer) row[4]);
            location.setStatus(1);
            location.setDeleted(0);
            if (exists != null) {
                locationMapper.updateById(location);
            } else {
                locationMapper.insert(location);
            }
        }
    }

    // ---------------------------------------------------------------- 平台参数（缺失补齐；已存在交由管理端维护，不覆盖）

    private void seedConfigs() {
        upsertConfig("match.push.threshold", "75",
                "匹配推送阈值：AI 匹配总分达到该值的记录将向失主与拾获者双方推送通知（0-100 整数）");
        upsertConfig("depot.overdue.days", "90",
                "实物保管逾期天数：招领处入库超过该天数未领出，台账自动转逾期上交并下架对应招领信息（1-3650 整数）");
    }

    private void upsertConfig(String key, String value, String description) {
        SysConfig exists = sysConfigMapper.selectOne(
                com.baomidou.mybatisplus.core.toolkit.Wrappers.<SysConfig>lambdaQuery()
                        .eq(SysConfig::getConfigKey, key).last("LIMIT 1"));
        if (exists != null) {
            return;
        }
        SysConfig config = new SysConfig();
        config.setConfigKey(key);
        config.setConfigValue(value);
        config.setDescription(description);
        config.setDeleted(0);
        sysConfigMapper.insert(config);
    }

    // ---------------------------------------------------------------- 引导公告（init.sql 同款，按标题幂等）

    private void seedBootstrapNotice(SeedContext ctx) {
        String title = "关于证件卡类物品集中招领与线下核验的公告";
        Long count = noticeMapper.selectCount(com.baomidou.mybatisplus.core.toolkit.Wrappers.<Notice>lambdaQuery()
                .eq(Notice::getTitle, title));
        if (count != null && count > 0) {
            return;
        }
        Notice notice = new Notice();
        notice.setTitle(title);
        notice.setContent("<p>近期失物招领处已集中登记多张校园卡、身份证等证件类物品。请丢失证件的师生尽快前往<b>各校区失物招领处</b>核验认领，认领时请携带本人有效证件，配合工作人员完成证件核验留痕登记。</p>"
                + "<p>平台内证件卡类信息均已脱敏展示，线上仅提供信息检索，实物认领需线下人工核验。长期无人认领的实物将按平台规则逾期上交处理。</p>"
                + "<p>如有疑问，可通过平台消息中心咨询，或前往失物招领处现场办理。</p>");
        notice.setType("platform");
        notice.setPublisherId(ctx.users.get("admin"));
        notice.setIsTop(1);
        notice.setStatus(1);
        notice.setPublishTime(LocalDateTime.now().withNano(0));
        notice.setDeleted(0);
        noticeMapper.insert(notice);
    }
}
