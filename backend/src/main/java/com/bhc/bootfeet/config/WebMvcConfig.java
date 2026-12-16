package com.bhc.bootfeet.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
public class WebMvcConfig implements WebMvcConfigurer {
    // Public /uploads/** static serving removed; uploaded files are stored outside web root
    // and served exclusively through authorized controller endpoints.
}
