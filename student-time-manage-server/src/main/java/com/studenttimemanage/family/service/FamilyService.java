package com.studenttimemanage.family.service;

import com.studenttimemanage.common.enums.MemberRole;
import com.studenttimemanage.common.enums.MemberStatus;
import com.studenttimemanage.common.exception.BizException;
import com.studenttimemanage.common.exception.ErrorCode;
import com.studenttimemanage.family.repository.FamilyRepository;
import com.studenttimemanage.family.repository.FamilyRepository.FamilyRow;
import com.studenttimemanage.family.repository.FamilyRepository.MemberRow;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/**
 * 家庭与成员：创建、加入码、加入、确认、移除与权限校验。家庭间数据隔离，越权访问返回 1003。
 */
@Service
public class FamilyService {

    private static final String JOIN_KEY_PREFIX = "student-time-manage:join:";
    private static final Duration JOIN_CODE_TTL = Duration.ofHours(24);
    private static final String CODE_CHARS = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    private static final SecureRandom RANDOM = new SecureRandom();

    private final FamilyRepository familyRepository;
    private final AuditService auditService;
    private final StringRedisTemplate redisTemplate;

    public FamilyService(FamilyRepository familyRepository,
                         AuditService auditService,
                         StringRedisTemplate redisTemplate) {
        this.familyRepository = familyRepository;
        this.auditService = auditService;
        this.redisTemplate = redisTemplate;
    }

    @Transactional
    public FamilyRow createFamily(String name, long userId) {
        String familyName = (name == null || name.isBlank()) ? "我的家庭" : name.trim();
        long familyId = familyRepository.insertFamily(familyName, userId);
        familyRepository.insertMember(familyId, userId, MemberRole.PRIMARY_PARENT, familyName, MemberStatus.ACTIVE);
        auditService.record(familyId, userId, "FAMILY_CREATE", "FAMILY", familyId, "创建家庭并成为主家长");
        return familyRepository.findFamily(familyId).orElseThrow(() -> new BizException(ErrorCode.SYSTEM_ERROR));
    }

    public JoinCodeIssue generateJoinCode(long familyId, long operatorId) {
        requireActiveMember(familyId, operatorId);
        String code;
        do {
            code = randomCode();
        } while (Boolean.TRUE.equals(redisTemplate.hasKey(JOIN_KEY_PREFIX + code)));
        redisTemplate.opsForValue().set(JOIN_KEY_PREFIX + code, String.valueOf(familyId), JOIN_CODE_TTL);
        LocalDateTime expireAt = LocalDateTime.now().plus(JOIN_CODE_TTL);
        return new JoinCodeIssue(code, expireAt);
    }

    @Transactional
    public MemberRow joinFamily(String joinCode, int role, long userId) {
        if (role != MemberRole.CHILD && role != MemberRole.GUARDIAN_PARENT) {
            throw new BizException(ErrorCode.PARAM_INVALID, "加入角色不合法");
        }
        String familyIdStr = redisTemplate.opsForValue().get(JOIN_KEY_PREFIX + joinCode);
        if (familyIdStr == null) {
            throw new BizException(ErrorCode.INVITE_CODE_INVALID);
        }
        long familyId = Long.parseLong(familyIdStr);
        FamilyRow family = familyRepository.findFamily(familyId)
                .orElseThrow(() -> new BizException(ErrorCode.INVITE_CODE_INVALID));
        if (family.status() != 0) {
            throw new BizException(ErrorCode.INVITE_CODE_INVALID, "家庭已解散");
        }

        Optional<MemberRow> existing = familyRepository.findMember(familyId, userId);
        if (existing.isPresent() && existing.get().status() == MemberStatus.ACTIVE) {
            return existing.get();
        }

        if (role == MemberRole.CHILD) {
            List<MemberRow> active = familyRepository.findActiveMemberships(userId);
            if (!active.isEmpty()) {
                throw new BizException(ErrorCode.FORBIDDEN, "一个孩子仅能归属一个家庭");
            }
        }

        int status = role == MemberRole.CHILD ? MemberStatus.ACTIVE : MemberStatus.PENDING;
        long memberId = existing
                .map(m -> {
                    familyRepository.updateMemberStatus(m.id(), status);
                    return m.id();
                })
                .orElseGet(() -> familyRepository.insertMember(familyId, userId, role, null, status));

        auditService.record(familyId, userId,
                role == MemberRole.CHILD ? "MEMBER_JOIN_CHILD" : "MEMBER_JOIN_PENDING",
                "MEMBER", memberId, role == MemberRole.CHILD ? "孩子直接加入家庭" : "家长待主家长确认");
        return familyRepository.findMember(familyId, userId).orElseThrow(() -> new BizException(ErrorCode.SYSTEM_ERROR));
    }

    @Transactional
    public void confirmMember(long familyId, long targetUserId, long operatorId) {
        requirePrimaryParent(familyId, operatorId);
        MemberRow target = familyRepository.findMember(familyId, targetUserId)
                .orElseThrow(() -> new BizException(ErrorCode.FORBIDDEN, "成员不存在"));
        if (target.status() != MemberStatus.PENDING) {
            throw new BizException(ErrorCode.PARAM_INVALID, "该成员不在待确认状态");
        }
        familyRepository.updateMemberStatus(target.id(), MemberStatus.ACTIVE);
        auditService.record(familyId, operatorId, "MEMBER_CONFIRM", "MEMBER", target.id(), "确认家长加入");
    }

    public List<MemberRow> listMembers(long familyId, long operatorId) {
        requireActiveMember(familyId, operatorId);
        return familyRepository.listMembers(familyId);
    }

    /** 当前用户首个生效家庭；未加入任何家庭时抛 1003。多家庭切换后续扩展。 */
    public long currentActiveFamilyId(long userId) {
        return familyRepository.findActiveMemberships(userId).stream()
                .map(MemberRow::familyId)
                .findFirst()
                .orElseThrow(() -> new BizException(ErrorCode.FORBIDDEN, "尚未加入家庭"));
    }

    @Transactional
    public void removeMember(long familyId, long targetUserId, long operatorId) {
        requirePrimaryParent(familyId, operatorId);
        if (targetUserId == operatorId) {
            throw new BizException(ErrorCode.PARAM_INVALID, "不能移除自己");
        }
        MemberRow target = familyRepository.findMember(familyId, targetUserId)
                .orElseThrow(() -> new BizException(ErrorCode.FORBIDDEN, "成员不存在"));
        if (target.role() == MemberRole.PRIMARY_PARENT
                && familyRepository.countActivePrimary(familyId) <= 1) {
            throw new BizException(ErrorCode.PARAM_INVALID, "不能移除最后一名主家长");
        }
        familyRepository.updateMemberStatus(target.id(), MemberStatus.REMOVED);
        auditService.record(familyId, operatorId, "MEMBER_REMOVE", "MEMBER", target.id(), "移除家庭成员");
    }

    private MemberRow requireActiveMember(long familyId, long userId) {
        MemberRow member = familyRepository.findMember(familyId, userId)
                .orElseThrow(() -> new BizException(ErrorCode.FORBIDDEN));
        if (member.status() != MemberStatus.ACTIVE) {
            throw new BizException(ErrorCode.FORBIDDEN, "待确认成员无该操作权限");
        }
        return member;
    }

    private void requirePrimaryParent(long familyId, long userId) {
        MemberRow member = requireActiveMember(familyId, userId);
        if (member.role() != MemberRole.PRIMARY_PARENT) {
            throw new BizException(ErrorCode.FORBIDDEN, "仅主家长可执行该操作");
        }
    }

    private String randomCode() {
        StringBuilder sb = new StringBuilder(6);
        for (int i = 0; i < 6; i++) {
            sb.append(CODE_CHARS.charAt(RANDOM.nextInt(CODE_CHARS.length())));
        }
        return sb.toString();
    }

    public record JoinCodeIssue(String joinCode, LocalDateTime expireAt) {
    }
}
