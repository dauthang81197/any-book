package app.anybook.config;

import java.util.List;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpStatus;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.oauth2.client.oidc.userinfo.OidcUserRequest;
import org.springframework.security.oauth2.client.oidc.userinfo.OidcUserService;
import org.springframework.security.oauth2.client.userinfo.OAuth2UserService;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

@Configuration
public class SecurityConfig {

    @Bean
    SecurityFilterChain chain(HttpSecurity http, AppProps props,
                              OAuth2UserService<OidcUserRequest, OidcUser> userService) throws Exception {
        http
            .cors(Customizer.withDefaults())
            .csrf(c -> c.disable()) // personal app; session cookie is SameSite=Lax
            .authorizeHttpRequests(a -> a
                .requestMatchers("/api/me").permitAll()
                .requestMatchers("/api/**").authenticated()
                .anyRequest().permitAll())
            .exceptionHandling(e -> e.defaultAuthenticationEntryPointFor(
                new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED),
                r -> r.getRequestURI().startsWith("/api/")))
            .oauth2Login(o -> o
                .userInfoEndpoint(u -> u.oidcUserService(userService))
                .defaultSuccessUrl(props.frontendUrl(), true)
                .failureHandler((req, res, ex) -> res.sendRedirect(props.frontendUrl() + "/?login_error=1")))
            .logout(l -> l.logoutUrl("/api/logout")
                .logoutSuccessHandler((req, res, auth) -> res.setStatus(204)));
        return http.build();
    }

    /** Only whitelisted Google accounts may log in. */
    @Bean
    OAuth2UserService<OidcUserRequest, OidcUser> oidcUserService(AppProps props) {
        OidcUserService delegate = new OidcUserService();
        return req -> {
            OidcUser user = delegate.loadUser(req);
            if (!isAllowed(user.getEmail(), props)) {
                throw new OAuth2AuthenticationException(new OAuth2Error("access_denied", "Email not allowed", null));
            }
            return user;
        };
    }

    static boolean isAllowed(String email, AppProps props) {
        return email != null && props.allowedEmailList().contains(email.toLowerCase());
    }

    @Bean
    CorsConfigurationSource cors(AppProps props) {
        CorsConfiguration c = new CorsConfiguration();
        c.setAllowedOrigins(List.of(props.frontendUrl()));
        c.setAllowedMethods(List.of("GET", "POST", "PUT", "DELETE"));
        c.setAllowedHeaders(List.of("*"));
        c.setAllowCredentials(true);
        UrlBasedCorsConfigurationSource s = new UrlBasedCorsConfigurationSource();
        s.registerCorsConfiguration("/api/**", c);
        return s;
    }
}
