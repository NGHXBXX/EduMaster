package org.example.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * 跨域配置：默认仅允许本地 Vite 开发服务器（http://localhost:5173）。
 *
 * 正常情况下前端通过 Vite 的 /api 代理访问后端（同源，无需 CORS），
 * 只有在前端与后端不同源部署、且直接跨域调用时才需要。
 * 允许的来源通过环境变量 CORS_ALLOWED_ORIGINS 配置，多个用逗号分隔。
 */
@Configuration
public class WebConfig implements WebMvcConfigurer {

    @Value("${cors.allowed-origins:http://localhost:5173,http://127.0.0.1:5173}")
    private String[] allowedOrigins;

    @Override
    public void addCorsMappings(CorsRegistry registry) {
        registry.addMapping("/api/**")
                .allowedOrigins(allowedOrigins)
                .allowedMethods("GET", "POST", "PUT", "DELETE", "OPTIONS")
                .allowCredentials(true)
                .maxAge(3600);
    }
}
