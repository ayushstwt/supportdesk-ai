package com.ayushstwt.supportdesk.security;

import com.ayushstwt.supportdesk.config.ApiSecurityProperties;
import com.ayushstwt.supportdesk.config.CorsProperties;
import com.ayushstwt.supportdesk.service.ApiKeyService;
import jakarta.servlet.DispatcherType;
import java.util.List;
import java.util.function.Supplier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.security.authorization.AuthorizationDecision;
import org.springframework.security.authorization.AuthorizationResult;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.Authentication;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.intercept.RequestAuthorizationContext;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

/** Stateless API key security. Anything not listed here is denied. */
@Configuration
@EnableWebSecurity
@EnableConfigurationProperties({ApiSecurityProperties.class, CorsProperties.class})
public class SecurityConfig {

    private static final int MIN_ADMIN_KEY_LENGTH = 32;
    private static final String[] DOCS = {
            "/v3/api-docs", "/v3/api-docs/**", "/v3/api-docs.yaml", "/swagger-ui.html", "/swagger-ui/**"};

    private final ApiSecurityProperties properties;
    private final CorsProperties corsProperties;

    public SecurityConfig(ApiSecurityProperties properties, CorsProperties corsProperties, Environment environment) {
        // Checked here and not by bean validation, whose failure report would print the key
        if (!environment.acceptsProfiles(Profiles.of("test"))
                && properties.adminApiKey().length() < MIN_ADMIN_KEY_LENGTH) {
            throw new InvalidAdminKeyException(MIN_ADMIN_KEY_LENGTH);
        }
        this.properties = properties;
        this.corsProperties = corsProperties;
    }

    @Bean
    SecurityFilterChain apiSecurity(HttpSecurity http, ApiKeyService apiKeyService, SecurityErrorWriter errors,
            @Value("${supportdesk.docs.public:true}") boolean docsPublic) {
        http
                .csrf(AbstractHttpConfigurer::disable)
                .formLogin(AbstractHttpConfigurer::disable)
                .httpBasic(AbstractHttpConfigurer::disable)
                .logout(AbstractHttpConfigurer::disable)
                .requestCache(AbstractHttpConfigurer::disable)
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .cors(cors -> cors.configurationSource(corsSource()))
                .exceptionHandling(handling -> handling
                        .authenticationEntryPoint(errors)
                        .accessDeniedHandler(errors))
                .addFilterBefore(new ApiKeyFilter(apiKeyService, properties.adminApiKey()),
                        UsernamePasswordAuthenticationFilter.class)
                .authorizeHttpRequests(requests -> {
                    // The container's own follow-ups to a request that was already checked: rendering an
                    // error without turning it into a 401, and finishing a stream
                    requests.dispatcherTypeMatchers(DispatcherType.ERROR, DispatcherType.ASYNC).permitAll();
                    requests.requestMatchers(HttpMethod.GET, "/actuator/health").permitAll();
                    if (docsPublic) {
                        requests.requestMatchers(HttpMethod.GET, DOCS).permitAll();
                    }
                    requests.requestMatchers(HttpMethod.POST, "/api/v1/tenants").hasRole("ADMIN");
                    requests.requestMatchers(HttpMethod.GET, "/api/v1/tenants").hasRole("ADMIN");
                    // Before the tenant rule, so that a leaked tenant key cannot create or revoke keys
                    requests.requestMatchers("/api/v1/tenants/{tenantId}/api-keys/**").hasRole("ADMIN");
                    requests.requestMatchers("/api/v1/tenants/{tenantId}/**").access(SecurityConfig::ownTenant);
                    requests.anyRequest().denyAll();
                });
        return http.build();
    }

    // The admin, or a key of exactly the tenant in the path, whether or not that tenant exists
    private static AuthorizationResult ownTenant(Supplier<? extends Authentication> authentication,
                                                 RequestAuthorizationContext context) {
        boolean allowed = authentication.get().getPrincipal() instanceof ApiPrincipal principal
                && (principal.isAdmin()
                || principal.tenantId().toString().equals(context.getVariables().get("tenantId")));
        return new AuthorizationDecision(allowed);
    }

    // Always registered: with an empty list of origins, every cross-origin request is refused
    private CorsConfigurationSource corsSource() {
        CorsConfiguration cors = new CorsConfiguration();
        cors.setAllowedOrigins(corsProperties.allowedOrigins());
        cors.setAllowedMethods(List.of("GET", "POST", "PUT", "DELETE"));
        cors.setAllowedHeaders(List.of(HttpHeaders.CONTENT_TYPE, ApiKeyFilter.TENANT_HEADER,
                ApiKeyFilter.ADMIN_HEADER));
        cors.setExposedHeaders(List.of(HttpHeaders.LOCATION, HttpHeaders.RETRY_AFTER));
        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", cors);
        return source;
    }
}
