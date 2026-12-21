package com.lostfound.project.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.lostfound.project.entity.SysConfig;

import java.util.List;

/**
 * 平台参数服务（内存缓存，更新即时刷新供匹配推送/逾期计算读取）
 */
public interface SysConfigService extends IService<SysConfig> {

    /**
     * 按 key 取值（未配置返回 null）
     */
    String getValue(String key);

    /**
     * 按 key 取值，未配置返回默认值
     */
    String getValue(String key, String defaultValue);

    /**
     * 按 key 取整数值，未配置或格式非法返回默认值
     */
    int getIntValue(String key, int defaultValue);

    /**
     * 全部参数（管理端列表）
     */
    List<SysConfig> listAll();

    /**
     * 更新参数值（不存在则创建），缓存即时刷新
     */
    SysConfig updateValue(String key, String value);

    /**
     * 新增自定义参数（key 唯一，内置参数 key 由系统保留）
     */
    SysConfig create(SysConfig config);

    /**
     * 删除自定义参数（内置参数不可删），缓存即时刷新
     */
    void delete(String key);

    /**
     * 是否内置参数（随代码演进，不可删除）
     */
    boolean isBuiltin(String key);
}
