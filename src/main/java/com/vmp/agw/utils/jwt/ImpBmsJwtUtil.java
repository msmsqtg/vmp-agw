package com.vmp.agw.utils.jwt;

import io.jsonwebtoken.*;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.util.Date;
@Service
public class ImpBmsJwtUtil {
    //后台管理token校验
    private String secret;
    private Integer expire;
    public ImpBmsJwtUtil(Environment environment){
        this.secret = environment.getProperty("imp-bms-jwt.secret");
        this.expire = Integer.valueOf(environment.getProperty("imp-bms-jwt.expire"));
    }
//    public String generateToken(Map<String, Object> claims) {
//        Header header = Jwts.header()
//                .setType("JWT");
//        claims.put("iss","open.integral");
//        return Jwts.builder()
//                .setHeader((Map<String, Object>) header)
//                .setClaims(claims)
//                .setExpiration(new Date(System.currentTimeMillis() + 1000 * 60 * 60 * expire)) // 10 hours expiration
//                .signWith(SignatureAlgorithm.HS256, secret.getBytes(StandardCharsets.UTF_8))
//                .compact();
//    }

    /**
     * 解包和校验 JWT
     *
     * @param token JWT
     * @throws ExpiredJwtException      如果 JWT 已过期
     * @throws SignatureException       如果签名校验失败
     * @throws IllegalArgumentException 如果 token 无效
     */
    public Claims parseToken(String token) throws ExpiredJwtException, SignatureException, IllegalArgumentException {
        // 解析 JWT
        Claims claims = Jwts.parser()
                .setSigningKey(secret.getBytes(StandardCharsets.UTF_8)) // 设置签名密钥
                .parseClaimsJws(token) // 解析 token
                .getBody(); // 获取 claims

        // 校验有效时间
        Date expiration = claims.getExpiration();
        if (expiration.before(new Date())) {
            throw new ExpiredJwtException(null, claims, "Token has expired");
        }
        // 校验token对应角色
        int roleType = (int) claims.get("businessType");
        if (roleType != 2) {
            throw new ExpiredJwtException(null, claims, "后台角色不是商城");
        }
        // 返回 claims
        return claims;
    }
}
