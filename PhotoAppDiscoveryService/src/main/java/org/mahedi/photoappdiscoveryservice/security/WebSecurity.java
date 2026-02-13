package org.mahedi.photoappdiscoveryservice.security;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.web.SecurityFilterChain;

import static org.springframework.security.config.Customizer.withDefaults;

@EnableWebSecurity
@Configuration
public class WebSecurity {
    @Bean
    public SecurityFilterChain configure(HttpSecurity http) throws Exception {

        //authorizeHttpRequests: Controls access rules for endpoints.
        //httpBasic: Specifies the authentication mechanism (Basic Auth) to use for those endpoints.
        http.csrf(csrfConfig -> csrfConfig.disable())
                .authorizeHttpRequests(authManager -> authManager.anyRequest().authenticated())
                .httpBasic(withDefaults());

        return http.build();
    }
}
