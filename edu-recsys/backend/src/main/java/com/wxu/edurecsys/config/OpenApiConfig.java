package com.wxu.edurecsys.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI eduRecsysOpenAPI() {
        return new OpenAPI().info(new Info()
                .title("大学生教育资源推荐系统 API")
                .description("基于混合协同过滤的教育资源推荐系统后端接口文档")
                .version("0.0.1"));
    }
}
