package com.ec.platform.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI ecOpenAPI() {
        return new OpenAPI().info(new Info()
                .title("轻量级电商系统 API")
                .version("v0.7")
                .description("消费者、商家、管理员三角色的会话认证接口；金额单位为整数分。"));
    }
}
