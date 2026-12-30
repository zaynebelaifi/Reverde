package com.reverde.resource.config;

import com.reverde.resource.security.CallerInterceptor;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.web.config.EnableSpringDataWebSupport;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * Serializes Page results as a stable JSON shape: {"content": [...], "page": {size, number, totalElements, totalPages}},
 * and applies the login and role check to every business endpoint. /hello and /v3/api-docs stay public.
 */
@Configuration
@EnableSpringDataWebSupport(pageSerializationMode = EnableSpringDataWebSupport.PageSerializationMode.VIA_DTO)
public class WebConfig implements WebMvcConfigurer {

    private final CallerInterceptor callerInterceptor;

    public WebConfig(CallerInterceptor callerInterceptor) {
        this.callerInterceptor = callerInterceptor;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(callerInterceptor).addPathPatterns("/api/**");
    }
}
