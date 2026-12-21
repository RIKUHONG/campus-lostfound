package com.lostfound.project.service.impl;

import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.lostfound.project.entity.SysConfig;
import com.lostfound.project.exception.CustomException;
import com.lostfound.project.mapper.SysConfigMapper;
import com.lostfound.project.service.SysConfigService;
import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;

/**
 * 平台参数服务实现：内存缓存 + 更新即时刷新；
 * 匹配推送（match.push.threshold）与逾期计算（depot.overdue.days）读取本服务。
 */
@Slf4j
@Service
public class SysConfigServiceImpl extends ServiceImpl<SysConfigMapper, SysConfig> implements SysConfigService {

    public static final String KEY_MATCH_PUSH_THRESHOLD = "match.push.threshold";
    public static final String KEY_DEPOT_OVERDUE_DAYS = "depot.overdue.days";

    /**
     * 内置参数（启动时缺失则自动补齐默认值，key 由系统保留不可删除）
     */
    private static final Map<String, String[]> BUILTINS = new LinkedHashMap<>();

    static {
        BUILTINS.put(KEY_MATCH_PUSH_THRESHOLD, new String[]{"75", "匹配推送阈值：AI 匹配总分达到该值的记录将向失主与拾获者双方推送通知（0-100 整数）"});
        BUILTINS.put(KEY_DEPOT_OVERDUE_DAYS, new String[]{"90", "实物保管逾期天数：招领处入库超过该天数未领出，台账自动转逾期上交并下架对应招领信息（1-3650 整数）"});
    }

    private static final Pattern KEY_PATTERN = Pattern.compile("^[a-z][a-z0-9]*(\\.[a-z][a-z0-9]*){1,3}$");

    private final Map<String, String> cache = new ConcurrentHashMap<>();

    @PostConstruct
    public void init() {
        ensureBuiltinConfigs();
        reloadCache();
    }

    @Override
    public String getValue(String key) {
        if (StrUtil.isBlank(key)) {
            return null;
        }
        String value = cache.get(key);
        if (value != null) {
            return value;
        }
        SysConfig config = this.getByKey(key);
        if (config != null) {
            cache.put(key, config.getConfigValue());
            return config.getConfigValue();
        }
        return null;
    }

    @Override
    public String getValue(String key, String defaultValue) {
        String value = getValue(key);
        return StrUtil.isBlank(value) ? defaultValue : value;
    }

    @Override
    public int getIntValue(String key, int defaultValue) {
        String value = getValue(key);
        if (StrUtil.isBlank(value)) {
            return defaultValue;
        }
        try {
            return Integer.parseInt(value.trim());
        } catch (NumberFormatException e) {
            log.warn("平台参数 {} 的值「{}」不是合法整数，回退默认值 {}", key, value, defaultValue);
            return defaultValue;
        }
    }

    @Override
    public List<SysConfig> listAll() {
        return this.list(Wrappers.<SysConfig>lambdaQuery()
                .orderByAsc(SysConfig::getId));
    }

    @Override
    public SysConfig updateValue(String key, String value) {
        if (StrUtil.isBlank(key)) {
            throw new CustomException("参数键不能为空");
        }
        validateValue(key, value);
        SysConfig config = this.getByKey(key);
        if (config == null) {
            throw new CustomException("参数「" + key + "」不存在，请先创建");
        }
        config.setConfigValue(value.trim());
        this.updateById(config);
        cache.put(key, config.getConfigValue());
        log.info("平台参数已更新并即时生效：{} = {}", key, config.getConfigValue());
        return config;
    }

    @Override
    public SysConfig create(SysConfig param) {
        String key = StrUtil.trimToEmpty(param.getConfigKey()).toLowerCase();
        if (!KEY_PATTERN.matcher(key).matches()) {
            throw new CustomException("参数键格式不正确，应为 2-4 段小写字母数字点分格式（如 custom.switch.enabled）");
        }
        if (BUILTINS.containsKey(key)) {
            throw new CustomException("该参数键为系统内置参数，请直接修改其值");
        }
        validateValue(key, param.getConfigValue());
        if (this.getByKey(key) != null) {
            throw new CustomException("参数键「" + key + "」已存在");
        }
        SysConfig config = new SysConfig();
        config.setConfigKey(key);
        config.setConfigValue(StrUtil.trimToEmpty(param.getConfigValue()));
        config.setDescription(StrUtil.blankToDefault(StrUtil.trimToNull(param.getDescription()), "自定义参数"));
        config.setDeleted(0);
        this.save(config);
        cache.put(key, config.getConfigValue());
        return config;
    }

    @Override
    public void delete(String key) {
        if (BUILTINS.containsKey(key)) {
            throw new CustomException("内置参数不允许删除，如不再生效可联系开发调整");
        }
        SysConfig config = this.getByKey(key);
        if (config == null) {
            throw new CustomException("参数不存在或已删除");
        }
        this.removeById(config.getId());
        cache.remove(key);
    }

    @Override
    public boolean isBuiltin(String key) {
        return BUILTINS.containsKey(key);
    }

    /**
     * 内置参数兜底：库中缺失时补插默认值（幂等，不覆盖已配置的值）
     */
    private void ensureBuiltinConfigs() {
        BUILTINS.forEach((key, def) -> {
            if (this.getByKey(key) == null) {
                SysConfig config = new SysConfig();
                config.setConfigKey(key);
                config.setConfigValue(def[0]);
                config.setDescription(def[1]);
                config.setDeleted(0);
                this.save(config);
                log.info("已补齐内置平台参数 {} = {}", key, def[0]);
            }
        });
    }

    private void reloadCache() {
        cache.clear();
        this.list().forEach(config -> cache.put(config.getConfigKey(), config.getConfigValue()));
    }

    private SysConfig getByKey(String key) {
        return this.getOne(Wrappers.<SysConfig>lambdaQuery().eq(SysConfig::getConfigKey, key), false);
    }

    /**
     * 通用校验 + 内置参数取值范围校验（防止误配置破坏匹配推送/逾期计算）
     */
    private void validateValue(String key, String value) {
        if (StrUtil.isBlank(value) || value.length() > 200) {
            throw new CustomException("参数值不能为空且不超过 200 字");
        }
        switch (key) {
            case KEY_MATCH_PUSH_THRESHOLD -> {
                int v = parseInt(key, value.trim());
                if (v < 0 || v > 100) {
                    throw new CustomException("匹配推送阈值需在 0-100 之间");
                }
            }
            case KEY_DEPOT_OVERDUE_DAYS -> {
                int v = parseInt(key, value.trim());
                if (v < 1 || v > 3650) {
                    throw new CustomException("实物保管逾期天数需在 1-3650 天之间");
                }
            }
            default -> {
            }
        }
    }

    private int parseInt(String key, String value) {
        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException e) {
            throw new CustomException("参数「" + key + "」的值必须为整数");
        }
    }
}
