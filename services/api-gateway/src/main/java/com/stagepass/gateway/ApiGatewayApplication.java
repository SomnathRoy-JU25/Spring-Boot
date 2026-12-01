package com.stagepass.gateway;

import com.stagepass.common.security.JwtTokenProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;

@SpringBootApplication
public class ApiGatewayApplication {

    public static void main(String[] args) {
        SpringApplication.run(ApiGatewayApplication.class, args);
    }

    @Bean
    public JwtTokenProvider jwtTokenProvider(@Value("${stagepass.jwt.secret}") String secret) {
        return new JwtTokenProvider(secret, 900);
    }
}
