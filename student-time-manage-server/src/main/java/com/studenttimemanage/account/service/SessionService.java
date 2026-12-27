package com.studenttimemanage.account.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.studenttimemanage.common.context.UserContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.UUID;

/**
 * 登录会话：token 作为 Redis 会话键，值为登录用户快照；过期由 Redis TTL 兜底。
 * 会话可重建，不作为唯一账目；token 不携带可解析的身份信息。
 */
@Service
public class SessionService {

    private static final Logger log = LoggerFactory.getLogger(SessionService.class);
    private static final String KEY_PREFIX = "student-time-manage:session:";

    private final StringRedisTemplate redisTemplate;
    private final ObjectMapper objectMapper;
    private final Duration ttl;

    public SessionService(StringRedisTemplate redisTemplate,
                          ObjectMapper objectMapper,
                          @Value("${smtm.token.ttl:7d}") Duration ttl) {
        this.redisTemplate = redisTemplate;
        this.objectMapper = objectMapper;
        this.ttl = ttl;
    }

    /** 签发会话 token，写入 Redis 并返回。 */
    public String createToken(UserContext.LoginUser user) {
        String token = UUID.randomUUID().toString().replace("-", "");
        try {
            String value = objectMapper.writeValueAsString(user);
            redisTemplate.opsForValue().set(KEY_PREFIX + token, value, ttl);
        } catch (Exception ex) {
            log.error("会话写入失败", ex);
            throw new IllegalStateException("会话创建失败", ex);
        }
        return token;
    }

    /** 按 token 解析登录用户；失效或不存在返回 null。 */
    public UserContext.LoginUser resolve(String token) {
        if (token == null || token.isBlank()) {
            return null;
        }
        String value = redisTemplate.opsForValue().get(KEY_PREFIX + token);
        if (value == null) {
            return null;
        }
        try {
            return objectMapper.readValue(value, UserContext.LoginUser.class);
        } catch (Exception ex) {
            log.error("会话解析失败", ex);
            return null;
        }
    }

    /** 注销会话。 */
    public void invalidate(String token) {
        if (token != null && !token.isBlank()) {
            redisTemplate.delete(KEY_PREFIX + token);
        }
    }
}
