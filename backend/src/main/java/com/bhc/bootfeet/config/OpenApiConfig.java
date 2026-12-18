package com.bhc.bootfeet.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
public class OpenApiConfig implements WebMvcConfigurer {
    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        // Only the UI library is public. The specification is under /api/admin.
        registry.addResourceHandler("/api/public/swagger-assets/**")
                .addResourceLocations("classpath:/META-INF/resources/webjars/swagger-ui/5.17.14/");
    }

    @Bean
    OpenAPI bootfeteApi() {
        return new OpenAPI().info(new Info().title("BOOTFETE API").version("2027"))
                .components(new Components()
                        .addSecuritySchemes("JWT", new SecurityScheme().type(SecurityScheme.Type.HTTP)
                                .scheme("bearer").bearerFormat("JWT"))
                        .addSecuritySchemes("Webhook", new SecurityScheme().type(SecurityScheme.Type.APIKEY)
                                .in(SecurityScheme.In.HEADER).name("X-FORM-SECRET")));
    }

    @Bean
    OpenApiCustomizer endpointSecurity() {
        return api -> api.getPaths().forEach((path, item) -> {
            if (path.startsWith("/api/public/") || path.equals("/api/admin/auth/login")
                    || path.equals("/api/auth/login")) return;
            String scheme = path.equals("/api/integrations/google-form") ? "Webhook" : "JWT";
            item.readOperations().forEach(op -> op.addSecurityItem(new SecurityRequirement().addList(scheme)));
        });
    }
}
