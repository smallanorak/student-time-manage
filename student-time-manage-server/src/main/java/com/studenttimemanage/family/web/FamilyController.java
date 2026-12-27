package com.studenttimemanage.family.web;

import com.studenttimemanage.common.context.UserContext;
import com.studenttimemanage.common.exception.BizException;
import com.studenttimemanage.common.exception.ErrorCode;
import com.studenttimemanage.common.web.ApiResponse;
import com.studenttimemanage.family.repository.FamilyRepository.MemberRow;
import com.studenttimemanage.family.service.FamilyService;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * 家庭与成员接口：创建、加入码、加入、确认、列表、移除。
 */
@RestController
@RequestMapping("/api/v1/families")
public class FamilyController {

    private final FamilyService familyService;

    public FamilyController(FamilyService familyService) {
        this.familyService = familyService;
    }

    @PostMapping
    public ApiResponse<Map<String, Object>> createFamily(@Validated @RequestBody CreateFamilyRequest req) {
        long userId = currentUserId();
        var family = familyService.createFamily(req.name(), userId);
        return ApiResponse.ok(Map.of(
                "family", Map.of("id", family.id(), "name", family.name(), "ownerId", family.ownerId())));
    }

    @PostMapping("/join-code")
    public ApiResponse<Map<String, Object>> joinCode() {
        long userId = currentUserId();
        long familyId = familyService.currentActiveFamilyId(userId);
        FamilyService.JoinCodeIssue issue = familyService.generateJoinCode(familyId, userId);
        return ApiResponse.ok(Map.of("joinCode", issue.joinCode(), "expireAt", issue.expireAt().toString()));
    }

    @PostMapping("/join")
    public ApiResponse<Map<String, Object>> join(@Validated @RequestBody JoinRequest req) {
        long userId = currentUserId();
        MemberRow member = familyService.joinFamily(req.joinCode(), req.role(), userId);
        return ApiResponse.ok(Map.of("member", toMap(member)));
    }

    @PostMapping("/members/{userId}/confirm")
    public ApiResponse<Void> confirm(@PathVariable("userId") long targetUserId) {
        long operatorId = currentUserId();
        long familyId = familyService.currentActiveFamilyId(operatorId);
        familyService.confirmMember(familyId, targetUserId, operatorId);
        return ApiResponse.ok(null);
    }

    @GetMapping("/members")
    public ApiResponse<Map<String, Object>> members() {
        long userId = currentUserId();
        long familyId = familyService.currentActiveFamilyId(userId);
        List<Map<String, Object>> members = familyService.listMembers(familyId, userId).stream()
                .map(FamilyController::toMap)
                .toList();
        return ApiResponse.ok(Map.of("members", members));
    }

    @DeleteMapping("/members/{userId}")
    public ApiResponse<Void> remove(@PathVariable("userId") long targetUserId) {
        long operatorId = currentUserId();
        long familyId = familyService.currentActiveFamilyId(operatorId);
        familyService.removeMember(familyId, targetUserId, operatorId);
        return ApiResponse.ok(null);
    }

    private static Map<String, Object> toMap(MemberRow m) {
        return Map.of(
                "id", m.id(),
                "familyId", m.familyId(),
                "userId", m.userId(),
                "role", m.role(),
                "alias", m.alias() == null ? "" : m.alias(),
                "status", m.status());
    }

    private long currentUserId() {
        Long userId = UserContext.currentUserId();
        if (userId == null) {
            throw new BizException(ErrorCode.UNAUTHORIZED);
        }
        return userId;
    }

    public record CreateFamilyRequest(String name) {
    }

    public record JoinRequest(@NotBlank String joinCode, @NotNull Integer role) {
    }
}
