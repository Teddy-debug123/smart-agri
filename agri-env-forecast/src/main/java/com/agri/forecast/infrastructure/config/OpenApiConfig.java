package com.agri.forecast.infrastructure.config;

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
    public OpenAPI forecastOpenAPI() {
        return new OpenAPI()
                .info(new Info()
                        .title("agri-env-forecast 温室环境推演与调控预案微服务 API")
                        .description("6/12/24h 逐点环境推演、预胁迫窗口、三套调控预案、异步任务持久化；"
                                + "与 agri-stress 双向协同，气象源中断时降级为本地趋势外推")
                        .version("1.0.0")
                        .contact(new Contact().name("smart-agri")))
                .servers(Collections.singletonList(new Server().url("http://127.0.0.1:8089").description("直连")));
    }
}
