package com.ayushstwt.supportdesk.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/** @param adminApiKey the key of the operator, sent as {@code X-Admin-Key} */
@ConfigurationProperties("supportdesk.security")
public record ApiSecurityProperties(@DefaultValue("") String adminApiKey) {

    @Override
    public String toString() {
        return "ApiSecurityProperties[]";
    }
}
