package com.agri.stress.infrastructure.config;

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
    public OpenAPI stressOpenAPI() {
        return new OpenAPI()
                .info(new Info()
                        .title("agri-stress 作物环境胁迫诊断微服务 API")
                        .description("生理累积胁迫模型、五类胁迫识别、根因溯源、分级农事处方、脏数据甄别；"
                                + "实时流式诊断 + 自定义区间回溯复盘，缓存不可用时回退传统阈值告警")
                        .version("1.0.0")
                        .contact(new Contact().name("smart-agri")))
                .servers(Collections.singletonList(new Server().url("http://127.0.0.1:8088").description("直连")));
    }
}
