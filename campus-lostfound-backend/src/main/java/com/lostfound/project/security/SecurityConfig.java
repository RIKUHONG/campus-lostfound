package com.lostfound.project.security;

import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.method.configuration.EnableGlobalMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;

import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfigurationSource;

/**
 * Spring Security配置类
 * 
 */
@Configuration
@EnableWebSecurity
@EnableGlobalMethodSecurity(prePostEnabled = true)
@RequiredArgsConstructor
public class SecurityConfig {

        private final JwtAuthenticationFilter jwtAuthenticationFilter;
        private final JwtAuthenticationEntryPoint jwtAuthenticationEntryPoint;
        private final CorsConfigurationSource corsConfigurationSource;

        /**
         * 安全过滤器链配置
         */
        @Bean
        public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
                http
                                // 禁用CSRF，使用JWT不需要CSRF保护
                                .csrf().disable()

                                // CORS配置
                                .cors().configurationSource(corsConfigurationSource)
                                .and()

                                // 配置异常处理
                                .exceptionHandling()
                                .authenticationEntryPoint(jwtAuthenticationEntryPoint)
                                .and()

                                // 配置会话管理为无状态
                                .sessionManagement()
                                .sessionCreationPolicy(SessionCreationPolicy.STATELESS)
                                .and()

                                // 配置请求授权规则：项目约定接口层不做 Spring Security 登录拦截（见开发清单·代码组织约定），
                                // 用户身份由 JwtAuthenticationFilter 解析 token 注入上下文（SecurityUtils.getCurrentUserId()），
                                // staff/admin 专属接口由 @RequireRole 注解切面（RoleCheckAspect）校验角色
                                .authorizeHttpRequests(authz -> authz
                                                .anyRequest().permitAll())

                                // 添加JWT过滤器
                                .addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class);

                return http.build();
        }

}
