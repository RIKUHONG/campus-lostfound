package com.lostfound.project.common;

/**
 * 系统常量类
 * 
 */
public class Constants {
    
    /**
     * 用户角色（三角色：师生用户 / 失物招领处工作人员 / 管理员）
     */
    public static final String ROLE_ADMIN = "admin";
    public static final String ROLE_STAFF = "staff";
    public static final String ROLE_USER = "user";
    
    /**
     * JWT相关常量
     */
    public static final String JWT_HEADER = "Authorization";
    public static final String JWT_PREFIX = "Bearer ";
    
    /**
     * 文件上传相关
     */
    public static final String FILE_TYPE_IMAGE = "image";
    public static final String FILE_TYPE_DOCUMENT = "document";
    
    /**
     * 默认头像
     */
    public static final String DEFAULT_AVATAR = "https://img2.baidu.com/it/u=923444017,642453127&fm=253&fmt=auto&app=138&f=JPEG?w=800&h=1067";
    
    /**
     * 系统配置
     */
    public static final String SYSTEM_NAME = "拾光寻物 - 校园失物招领平台";
    public static final String SYSTEM_VERSION = "1.0.0";
    
}