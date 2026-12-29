package com.studenttimemanage.account.web;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.studenttimemanage.account.service.SessionService;
import com.studenttimemanage.common.context.UserContext;
import com.studenttimemanage.common.exception.ErrorCode;
import com.studenttimemanage.common.web.ApiResponse;
import com.studenttimemanage.family.repository.FamilyRepository;
import com.studenttimemanage.family.repository.FamilyRepository.MemberRow;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Optional;
import java.util.Set;

/**
 * 鉴权过滤器：解析 Bearer token，注入登录上下文；白名单外未登录返回 1001。
 * 会话只存 userId，家庭与角色每次请求按会员关系实时回填，关系变更即时生效。
 * 请求结束清除 ThreadLocal，避免线程复用串号。
 */
@Component
public class AuthFilter extends OncePerRequestFilter {

    /** 精确路径白名单：不做前缀匹配，避免未来新增 /api/v1/auth/ 下接口被无意放行 */
    private static final Set<String> WHITELIST = Set.of(
            "/api/v1/auth/login/android",
            "/api/v1/auth/login/wechat",
            "/api/v1/ping"
    );

    private final SessionService sessionService;
    private final ObjectMapper objectMapper;
    private final FamilyRepository familyRepository;

    public AuthFilter(SessionService sessionService, ObjectMapper objectMapper,
                      FamilyRepository familyRepository) {
        this.sessionService = sessionService;
        this.objectMapper = objectMapper;
        this.familyRepository = familyRepository;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String path = request.getRequestURI();
        String token = extractToken(request);
        UserContext.LoginUser user = sessionService.resolve(token);

        if (user == null && !isWhitelisted(path)) {
            writeUnauthorized(response);
            return;
        }

        if (user != null) {
            Optional<MemberRow> membership = familyRepository.findActiveMemberships(user.userId())
                    .stream().findFirst();
            Long familyId = membership.map(MemberRow::familyId).orElse(null);
            String role = membership.map(m -> String.valueOf(m.role())).orElse(null);
            UserContext.set(new UserContext.LoginUser(
                    user.userId(), familyId, role, user.identityType(), UserContext.newTraceId()));
        }
        try {
            chain.doFilter(request, response);
        } finally {
            UserContext.clear();
        }
    }

    private boolean isWhitelisted(String path) {
        return WHITELIST.contains(path);
    }

    private String extractToken(HttpServletRequest request) {
        String header = request.getHeader("Authorization");
        if (header != null && header.startsWith("Bearer ")) {
            return header.substring(7).trim();
        }
        return null;
    }

    private void writeUnauthorized(HttpServletResponse response) throws IOException {
        response.setStatus(HttpStatus.UNAUTHORIZED.value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding("UTF-8");
        ApiResponse<Void> body = ApiResponse.fail(ErrorCode.UNAUTHORIZED, ErrorCode.UNAUTHORIZED.message());
        response.getWriter().write(objectMapper.writeValueAsString(body));
    }
}
