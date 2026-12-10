package com.bit.springblogdemo.jwt;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.SignatureAlgorithm;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

import java.util.Date;
import java.util.HashMap;
import java.util.Map;

@SpringBootTest
public class JwtTest {
    public static final long EXPIRATION_TIME = 1 * 60 *60 * 1000;

    @Test
    public void testGenerateToken() {
        Map<String, Object> claimMap = new HashMap<>();
        claimMap.put("userId", 1);
        claimMap.put("username", "admin");

        String compact = Jwts.builder()
                .claims(claimMap)
                .issuedAt(new Date())
                .expiration(new Date(System.currentTimeMillis() + EXPIRATION_TIME))
                .signWith(SignatureAlgorithm.HS256, "secret")
                .compact();
        System.out.println(compact);
    }
}
