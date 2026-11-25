package org.mahedi.order.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.mahedi.order.dto.CustomerIdentity;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.util.Base64;

@Service
@RequiredArgsConstructor
public class JwtClaimsService {
    private final ObjectMapper objectMapper;

    public CustomerIdentity extract(String authorization) {
        if (authorization == null || !authorization.startsWith("Bearer ")) {
            throw new IllegalArgumentException("Missing Bearer token");
        }

        String[] parts = authorization.substring(7).split("\\.", -1);
        if (parts.length != 3) {
            throw new IllegalArgumentException("Malformed JWT");
        }

        try {
            JsonNode claims = objectMapper.readTree(Base64.getUrlDecoder().decode(parts[1]));

            String rawUserId = textClaim(claims, "userId");
            if (rawUserId == null) {
                rawUserId = textClaim(claims, "sub");
            }

            if (rawUserId == null) {
                throw new IllegalArgumentException("JWT is missing userId/sub");
            }

            return new CustomerIdentity(
                    Long.parseLong(rawUserId),
                    requiredClaim(claims, "email"),
                    requiredClaim(claims, "name"));
        } catch (IOException | NumberFormatException e) {
            throw new IllegalArgumentException("Invalid JWT claims", e);
        }
    }

    private String requiredClaim(JsonNode claims, String name) {
        String value = textClaim(claims, name);
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("JWT is missing " + name);
        }
        return value;
    }

    private String textClaim(JsonNode claims, String name) {
        JsonNode value = claims.get(name);
        return value == null || value.isNull() ? null : value.asText();
    }

}