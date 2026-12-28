package com.agri.suitability.infrastructure.config;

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
    public OpenAPI suitabilityOpenAPI() {
        return new OpenAPI()
                .info(new Info()
                        .title("agri-suitability 农业适宜性评估微服务 API")
                        .description("作物适宜性评分、种植区划研判、风险预警计算；事件驱动自动重算 + 结果回写 agri-resource")
                        .version("1.0.0")
                        .contact(new Contact().name("smart-agri")))
                .servers(Collections.singletonList(new Server().url("http://127.0.0.1:8087").description("直连")));
    }
}
