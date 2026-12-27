package com.studenttimemanage.account.service;

import com.studenttimemanage.account.crypto.PasswordHasher;
import com.studenttimemanage.account.repository.UserRepository;
import com.studenttimemanage.common.context.UserContext;
import com.studenttimemanage.common.enums.IdentityType;
import com.studenttimemanage.common.exception.BizException;
import com.studenttimemanage.common.exception.ErrorCode;
import com.studenttimemanage.family.repository.FamilyRepository;
import com.studenttimemanage.family.repository.FamilyRepository.MemberRow;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 账号登录与身份归并：按 identity_type + identifier 归并到同一 user，签发会话 token。
 */
@Service
public class AccountService {

    private final UserRepository userRepository;
    private final SessionService sessionService;
    private final WechatSessionClient wechatClient;
    private final PasswordHasher passwordHasher;
    private final FamilyRepository familyRepository;

    public AccountService(UserRepository userRepository,
                          SessionService sessionService,
                          WechatSessionClient wechatClient,
                          PasswordHasher passwordHasher,
                          FamilyRepository familyRepository) {
        this.userRepository = userRepository;
        this.sessionService = sessionService;
        this.wechatClient = wechatClient;
        this.passwordHasher = passwordHasher;
        this.familyRepository = familyRepository;
    }

    /** 微信小程序免密登录：code 换 openid，归并用户并签发 token。 */
    @Transactional
    public AuthResult loginWechat(String code, String nickname, String avatarUrl) {
        String openid = wechatClient.resolveOpenid(code);
        Long userId = userRepository.findIdentity(IdentityType.WECHAT_MINIPROGRAM, openid)
                .orElseGet(() -> {
                    long id = userRepository.insertUser(nickname, avatarUrl);
                    userRepository.bindIdentity(id, IdentityType.WECHAT_MINIPROGRAM, openid);
                    return id;
                });
        return issue(userId, IdentityType.WECHAT_MINIPROGRAM);
    }

    /**
     * Android 登录：phone+password 校验凭证；无账号建档并写凭证；仅 nickname+deviceId 免密首登建档。
     */
    @Transactional
    public AuthResult loginAndroid(String phone, String password, String nickname, String deviceId) {
        boolean hasPassword = phone != null && !phone.isBlank() && password != null && !password.isBlank();
        Long userId;

        if (hasPassword) {
            var credential = userRepository.findCredentialByPhone(phone);
            if (credential.isPresent()) {
                if (!passwordHasher.matches(password, credential.get().passwordHash())) {
                    throw new BizException(ErrorCode.AUTH_FAILED);
                }
                userId = credential.get().userId();
            } else {
                // 无账号首登：建档、绑定身份并写入口令凭证
                long id = userRepository.insertUser(nickname, null);
                userRepository.bindIdentity(id, IdentityType.APP_ANDROID, "phone:" + phone.trim());
                userRepository.upsertCredential(id, IdentityType.APP_ANDROID, phone.trim(),
                        passwordHasher.hash(password));
                userId = id;
            }
        } else {
            String identifier = "device:" + (deviceId == null ? "" : deviceId.trim());
            userId = userRepository.findIdentity(IdentityType.APP_ANDROID, identifier)
                    .orElseGet(() -> {
                        long id = userRepository.insertUser(nickname, null);
                        userRepository.bindIdentity(id, IdentityType.APP_ANDROID, identifier);
                        return id;
                    });
        }

        return issue(userId, IdentityType.APP_ANDROID);
    }

    private AuthResult issue(Long userId, String identityType) {
        UserRepository.UserRow user = userRepository.findUserById(userId)
                .orElseThrow(() -> new BizException(ErrorCode.SYSTEM_ERROR));
        MemberRow membership = familyRepository.findActiveMemberships(userId).stream()
                .findFirst().orElse(null);
        MemberView member = membership == null ? null : new MemberView(
                membership.familyId(), membership.userId(), membership.role(), membership.status(), membership.alias());
        UserContext.LoginUser loginUser = new UserContext.LoginUser(
                user.id(), null, null, identityType, UserContext.newTraceId());
        String token = sessionService.createToken(loginUser);
        return new AuthResult(token, user.id(), user.nickname(), user.avatarUrl(), member);
    }

    /** 登录响应：token、用户信息与当前生效家庭归属；未加入家庭时 member 为空。 */
    public record AuthResult(String token, Long userId, String nickname, String avatarUrl, MemberView member) {
    }

    /** 登录返回的家庭成员视图；role 为 0 主家长 / 1 共管家长 / 2 孩子。 */
    public record MemberView(Long familyId, Long userId, int role, int status, String alias) {
    }
}
