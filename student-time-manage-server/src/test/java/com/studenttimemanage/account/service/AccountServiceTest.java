package com.studenttimemanage.account.service;

import com.studenttimemanage.account.crypto.PasswordHasher;
import com.studenttimemanage.account.repository.UserRepository;
import com.studenttimemanage.common.enums.IdentityType;
import com.studenttimemanage.common.enums.MemberRole;
import com.studenttimemanage.common.enums.MemberStatus;
import com.studenttimemanage.common.exception.BizException;
import com.studenttimemanage.family.repository.FamilyRepository;
import com.studenttimemanage.family.repository.FamilyRepository.MemberRow;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AccountServiceTest {

    @Mock
    UserRepository userRepository;
    @Mock
    SessionService sessionService;
    @Mock
    WechatSessionClient wechatClient;
    @Mock
    PasswordHasher passwordHasher;
    @Mock
    FamilyRepository familyRepository;
    @InjectMocks
    AccountService accountService;

    private static final long USER = 1L;
    private static final long FAMILY = 10L;

    @Test
    void loginReturnsActiveMembershipAsMember() {
        when(wechatClient.resolveOpenid("code")).thenReturn("openid");
        when(userRepository.findIdentity(IdentityType.WECHAT_MINIPROGRAM, "openid")).thenReturn(Optional.empty());
        when(userRepository.insertUser(anyString(), any())).thenReturn(USER);
        when(userRepository.findUserById(USER)).thenReturn(Optional.of(new UserRepository.UserRow(USER, "小", "av")));
        when(sessionService.createToken(any())).thenReturn("token");
        when(familyRepository.findActiveMemberships(USER)).thenReturn(List.of(
                new MemberRow(1L, FAMILY, USER, MemberRole.PRIMARY_PARENT, "爸", MemberStatus.ACTIVE)));

        AccountService.AuthResult result = accountService.loginWechat("code", "小", "av");

        assertNotNull(result.member());
        assertEquals(FAMILY, result.member().familyId());
        assertEquals(MemberRole.PRIMARY_PARENT, result.member().role());
        assertEquals(MemberStatus.ACTIVE, result.member().status());
    }

    @Test
    void loginReturnsNullMemberWhenNoMembership() {
        when(wechatClient.resolveOpenid("code")).thenReturn("openid");
        when(userRepository.findIdentity(IdentityType.WECHAT_MINIPROGRAM, "openid")).thenReturn(Optional.empty());
        when(userRepository.insertUser(anyString(), any())).thenReturn(USER);
        when(userRepository.findUserById(USER)).thenReturn(Optional.of(new UserRepository.UserRow(USER, "小", "av")));
        when(sessionService.createToken(any())).thenReturn("token");
        when(familyRepository.findActiveMemberships(USER)).thenReturn(List.of());

        AccountService.AuthResult result = accountService.loginWechat("code", "小", "av");

        assertNull(result.member());
    }

    @Test
    void loginAndroidCreatesCredentialWhenPhoneNotFound() {
        when(userRepository.findCredentialByPhone("13800000000")).thenReturn(Optional.empty());
        when(userRepository.insertUser(anyString(), any())).thenReturn(USER);
        when(userRepository.findUserById(USER)).thenReturn(Optional.of(new UserRepository.UserRow(USER, "小", null)));
        when(passwordHasher.hash("pw")).thenReturn("hash");
        when(sessionService.createToken(any())).thenReturn("token");
        when(familyRepository.findActiveMemberships(USER)).thenReturn(List.of());

        AccountService.AuthResult result = accountService.loginAndroid("13800000000", "pw", "小", "dev-1");

        assertNotNull(result.token());
        verify(userRepository).bindIdentity(USER, IdentityType.APP_ANDROID, "phone:13800000000");
        verify(userRepository).upsertCredential(USER, IdentityType.APP_ANDROID, "13800000000", "hash");
    }

    @Test
    void loginAndroidRejectsWrongPassword() {
        when(userRepository.findCredentialByPhone("13800000000"))
                .thenReturn(Optional.of(new UserRepository.CredentialRow(USER, "13800000000", "stored")));
        when(passwordHasher.matches("bad", "stored")).thenReturn(false);

        assertThrows(BizException.class,
                () -> accountService.loginAndroid("13800000000", "bad", "小", "dev-1"));
    }
}
