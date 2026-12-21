package com.lostfound.project;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * 拾光寻物校园失物招领平台 - 主启动类
 * 
 * @version 1.0.0
 * @since 2026
 */
@SpringBootApplication
@MapperScan("com.lostfound.project.mapper")
public class Application {

    public static void main(String[] args) {
        SpringApplication.run(Application.class, args);
        System.out.println("拾光寻物 lostfound-backend started successfully!");
    }

}