package com.agri.meteo.infrastructure.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.servers.Server;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.Collections;

/**
 * OpenAPI 3.0 文档配置
 */
@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI meteoOpenAPI() {
        return new OpenAPI()
                .info(new Info()
                        .title("agri-meteo 区域气象中台 API")
                        .description("城市/区县检索、实况与历史时序、未来预报置信区间、7 日逐日气象、"
                                + "区域气象驱动的推演边界修正；数据分权威实况/商业预报/缓存兜底三档可信度")
                        .version("1.0.0")
                        .contact(new Contact().name("smart-agri")))
                .servers(Collections.singletonList(new Server().url("http://127.0.0.1:8090").description("直连")));
    }
}