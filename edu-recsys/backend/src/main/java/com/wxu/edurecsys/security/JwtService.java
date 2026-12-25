package com.wxu.edurecsys.security;

import com.auth0.jwt.JWT;
import com.auth0.jwt.algorithms.Algorithm;
import com.auth0.jwt.interfaces.DecodedJWT;
import com.wxu.edurecsys.config.JwtProperties;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.time.temporal.ChronoUnit;

@Service
@RequiredArgsConstructor
public class JwtService {

    private final JwtProperties props;

    public String generate(Long studentId, String username, String role) {
        Instant now = Instant.now();
        return JWT.create()
                .withSubject(String.valueOf(studentId))
                .withClaim("username", username)
                .withClaim("role", role)
                .withIssuedAt(now)
                .withExpiresAt(now.plus(props.getExpirationHours(), ChronoUnit.HOURS))
                .sign(Algorithm.HMAC256(props.getSecret()));
    }

    public DecodedJWT verify(String token) {
        return JWT.require(Algorithm.HMAC256(props.getSecret()))
                .build()
                .verify(token);
    }
}
