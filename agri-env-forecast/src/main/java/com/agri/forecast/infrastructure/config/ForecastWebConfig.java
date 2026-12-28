package com.agri.forecast.infrastructure.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * 注册推演域写接口权限拦截器
 */
@Configuration
public class ForecastWebConfig implements WebMvcConfigurer {

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(new RoleGuardInterceptor()).addPathPatterns("/api/v1/forecast/**");
    }
}
