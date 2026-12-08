package com.ban.vehicle_management.entrypoint.export;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
public class DataExportWebConfiguration implements WebMvcConfigurer {
    private final DataExportInterceptor interceptor;
    public DataExportWebConfiguration(DataExportInterceptor interceptor) { this.interceptor = interceptor; }
    @Override public void addInterceptors(InterceptorRegistry registry) { registry.addInterceptor(interceptor).addPathPatterns("/api/**"); }
}
