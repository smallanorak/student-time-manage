package com.studenttimemanage.points.service;

import com.studenttimemanage.common.enums.MemberRole;
import com.studenttimemanage.common.enums.MemberStatus;
import com.studenttimemanage.common.exception.BizException;
import com.studenttimemanage.common.exception.ErrorCode;
import com.studenttimemanage.family.repository.FamilyRepository;
import com.studenttimemanage.family.repository.FamilyRepository.MemberRow;
import com.studenttimemanage.points.repository.PointsRepository;
import com.studenttimemanage.points.repository.PointsRepository.DetailRow;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/**
 * 积分账户与流水：余额以流水求和为唯一依据；流水不可变；扣减不为负。
 */
@Service
public class PointsService {

    private final PointsRepository pointsRepository;
    private final FamilyRepository familyRepository;

    public PointsService(PointsRepository pointsRepository, FamilyRepository familyRepository) {
        this.pointsRepository = pointsRepository;
        this.familyRepository = familyRepository;
    }

    /**
     * 写入一笔积分变动。changePoints 正增负减；负向导致余额为负时拒绝。
     *
     * @return 变动后余额
     */
    @Transactional
    public int adjust(long familyId, long studentId, int changeType, int changePoints,
                      String refType, Long refId, String remark, Long operatorId) {
        assertStudentInFamily(familyId, studentId);

        int current = pointsRepository.sumBalance(familyId, studentId);
        int after = current + changePoints;
        if (after < 0) {
            throw new BizException(ErrorCode.POINTS_NOT_ENOUGH);
        }

        var account = pointsRepository.findAccount(familyId, studentId)
                .orElseGet(() -> {
                    long id = pointsRepository.createAccount(familyId, studentId);
                    return new PointsRepository.AccountRow(id, 0);
                });
        pointsRepository.insertDetail(familyId, studentId, changeType, changePoints, after,
                refType, refId, remark, operatorId);
        pointsRepository.updateAccountTotal(account.id(), after);
        return after;
    }

    /** 账户视图：总额与今日/本周/本月积分，周期值按流水时间聚合。 */
    public AccountView account(long familyId, long operatorId, long studentId) {
        assertMember(familyId, operatorId);
        assertStudentInFamily(familyId, studentId);

        LocalDate today = LocalDate.now();
        LocalDateTime todayStart = today.atStartOfDay();
        LocalDateTime weekStart = today.with(DayOfWeek.MONDAY).atStartOfDay();
        LocalDateTime monthStart = today.withDayOfMonth(1).atStartOfDay();

        int total = pointsRepository.sumBalance(familyId, studentId);
        return new AccountView(
                total,
                pointsRepository.sumSince(familyId, studentId, todayStart),
                pointsRepository.sumSince(familyId, studentId, weekStart),
                pointsRepository.sumSince(familyId, studentId, monthStart));
    }

    /** 流水分页，倒序。 */
    public PageView details(long familyId, long operatorId, long studentId, int page, int size) {
        assertMember(familyId, operatorId);
        assertStudentInFamily(familyId, studentId);
        int safeSize = Math.min(Math.max(size, 1), 50);
        int safePage = Math.max(page, 1);
        int offset = (safePage - 1) * safeSize;
        long total = pointsRepository.countDetails(familyId, studentId);
        List<DetailRow> list = pointsRepository.listDetails(familyId, studentId, offset, safeSize);
        return new PageView(list, total, safePage, safeSize);
    }

    private void assertMember(long familyId, long operatorId) {
        MemberRow member = familyRepository.findMember(familyId, operatorId)
                .orElseThrow(() -> new BizException(ErrorCode.FORBIDDEN));
        if (member.status() != MemberStatus.ACTIVE) {
            throw new BizException(ErrorCode.FORBIDDEN, "待确认成员无该操作权限");
        }
    }

    private void assertStudentInFamily(long familyId, long studentId) {
        Optional<MemberRow> student = familyRepository.findMember(familyId, studentId)
                .filter(m -> m.role() == MemberRole.CHILD && m.status() == MemberStatus.ACTIVE);
        if (student.isEmpty()) {
            throw new BizException(ErrorCode.FORBIDDEN, "孩子不属于该家庭");
        }
    }

    public record AccountView(int total, int today, int week, int month) {
    }

    public record PageView(List<DetailRow> list, long total, int page, int size) {
    }
}
