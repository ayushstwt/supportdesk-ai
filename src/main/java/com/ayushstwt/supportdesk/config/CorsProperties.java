package com.ayushstwt.supportdesk.config;

import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/** @param allowedOrigins browser origins that may call the API; none by default */
@ConfigurationProperties("supportdesk.cors")
public record CorsProperties(@DefaultValue List<String> allowedOrigins) {
}
