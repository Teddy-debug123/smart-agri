package com.agri.resource.infrastructure.config;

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
    public OpenAPI resourceOpenAPI() {
        return new OpenAPI()
                .info(new Info()
                        .title("agri-resource 农业资源主微服务 API")
                        .description("地块台账、土壤/气象/环境指标元数据；RESTful + 统一错误码/分页/排序/过滤规范")
                        .version("1.0.0")
                        .contact(new Contact().name("smart-agri")))
                .servers(Collections.singletonList(new Server().url("http://127.0.0.1:8084").description("直连")));
    }
}
