package com.lostfound.project.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Knife4j配置类（OpenAPI 3规范）
 * 
 */
@Configuration
public class SwaggerConfig {
    
    @Bean
    public OpenAPI customOpenAPI() {
        return new OpenAPI()
                .info(new Info()
                        .title("拾光寻物 - 校园失物招领平台 API")
                        .description("拾光寻物校园失物招领平台后端接口文档")
                        .version("1.0.0")
                        .contact(new Contact()
                                .name("lostfound")
                                .email("")
                                .url(""))
                );
    }
}
