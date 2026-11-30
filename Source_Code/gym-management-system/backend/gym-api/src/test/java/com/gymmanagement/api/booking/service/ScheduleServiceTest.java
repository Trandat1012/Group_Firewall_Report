package com.gymmanagement.api.booking.service;

import com.gymmanagement.api.auth.entity.AppUser;
import com.gymmanagement.api.auth.entity.UserRole;
import com.gymmanagement.api.booking.dto.ScheduleBookingRow;
import com.gymmanagement.api.booking.dto.ScheduleDtos.ScheduleDetailResponse;
import com.gymmanagement.api.booking.dto.ScheduleDtos.ScheduleResponse;
import com.gymmanagement.api.booking.entity.Booking;
import com.gymmanagement.api.booking.entity.PTAvailability;
import com.gymmanagement.api.booking.repository.BookingRepository;
import com.gymmanagement.api.member.entity.Gender;
import com.gymmanagement.api.member.entity.Member;
import com.gymmanagement.api.membership.entity.MemberSubscription;
import com.gymmanagement.api.membership.entity.MembershipPackage;
import com.gymmanagement.api.trainer.entity.Trainer;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ScheduleServiceTest {

    private static final ZoneId VIETNAM = ZoneId.of("Asia/Ho_Chi_Minh");

    @Mock
    private BookingRepository bookingRepository;

    private ScheduleService scheduleService;

    @BeforeEach
    void setUp() {
        scheduleService = new ScheduleService(bookingRepository);
    }

    @Test
    void searchesByTrainerNameAccentInsensitiveAndByEmployeeCode() throws Exception {
        Booking b1 = sampleBooking("Nguyễn Minh Quân", "PT-0001AAAA",
                LocalDate.of(2026, 11, 28).atTime(8, 0).atZone(VIETNAM).toInstant());
        Booking b2 = sampleBooking("Trần Hoàng Nam", "PT-0002BBBB",
                LocalDate.of(2026, 11, 28).atTime(10, 0).atZone(VIETNAM).toInstant());

        when(bookingRepository.findScheduleRowsBetween(any(), any()))
                .thenReturn(List.of(toRow(b1), toRow(b2)));

        ScheduleResponse byUnaccentedName = scheduleService.dailySchedule(
                LocalDate.of(2026, 11, 28), "nguyen minh", null, null);
        assertThat(byUnaccentedName.totalBookings()).isEqualTo(1);
        assertThat(byUnaccentedName.columns().get(0).trainerRows().get(0).trainerName())
                .isEqualTo("Nguyễn Minh Quân");

        ScheduleResponse byCode = scheduleService.dailySchedule(
                LocalDate.of(2026, 11, 28), "pt-0002", null, null);
        assertThat(byCode.totalBookings()).isEqualTo(1);
        assertThat(byCode.columns().get(0).trainerRows().get(0).trainerName())
                .isEqualTo("Trần Hoàng Nam");
    }

    @Test
    void rangeScheduleValidatesDateOrderAndGroupsActiveDaysOnly() throws Exception {
        assertThatThrownBy(() -> scheduleService.rangeSchedule(
                LocalDate.of(2026, 11, 30), LocalDate.of(2026, 11, 1), null, null, null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Ngày bắt đầu không được lớn hơn ngày kết thúc");

        Booking b1 = sampleBooking("Nguyễn Minh Quân", "PT-0001AAAA",
                LocalDate.of(2026, 11, 5).atTime(9, 0).atZone(VIETNAM).toInstant());
        Booking b2 = sampleBooking("Nguyễn Minh Quân", "PT-0001AAAA",
                LocalDate.of(2026, 11, 20).atTime(15, 0).atZone(VIETNAM).toInstant());

        when(bookingRepository.findScheduleRowsBetween(any(), any()))
                .thenReturn(List.of(toRow(b1), toRow(b2)));

        ScheduleResponse range = scheduleService.rangeSchedule(
                LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 30), null, null, null);

        assertThat(range.totalBookings()).isEqualTo(2);
        assertThat(range.columns()).hasSize(2);
        assertThat(range.days()).containsExactly(LocalDate.of(2026, 11, 5), LocalDate.of(2026, 11, 20));
    }

    @Test
    void mapsAll13BookingDetailFieldsInVietnamTimezone() throws Exception {
        Instant slotStart = LocalDate.of(2026, 12, 10).atTime(14, 0).atZone(VIETNAM).toInstant();
        Booking booking = sampleBooking("Đặng Tuấn Kiệt", "PT-99887766", slotStart);
        UUID bookingId = UUID.fromString("12345678-aaaa-bbbb-cccc-ddddeeeeffff");
        ReflectionTestUtils.setField(booking, "id", bookingId);
        ReflectionTestUtils.setField(booking, "createdAt",
                LocalDate.of(2026, 12, 1).atTime(9, 30).atZone(VIETNAM).toInstant());

        booking.confirm(LocalDate.of(2026, 12, 1).atTime(10, 0).atZone(VIETNAM).toInstant());
        booking.cancelByMember(booking.getMember().getAccount(), "Bận lịch thi học kỳ",
                LocalDate.of(2026, 12, 9).atTime(18, 45).atZone(VIETNAM).toInstant());

        when(bookingRepository.findWithDetailsById(bookingId)).thenReturn(Optional.of(booking));

        ScheduleDetailResponse detail = scheduleService.getBookingDetail(bookingId);

        assertThat(detail.bookingCode()).isEqualTo("PTB-12345678");
        assertThat(detail.memberName()).isEqualTo("Hội Viên Mẫu");
        assertThat(detail.memberCode()).isEqualTo("MEM-ABCDEF123456");
        assertThat(detail.trainerName()).isEqualTo("Đặng Tuấn Kiệt");
        assertThat(detail.trainerCode()).isEqualTo("PT-99887766");
        assertThat(detail.trainingDate()).isEqualTo(LocalDate.of(2026, 12, 10));
        assertThat(detail.startTime()).hasToString("14:00");
        assertThat(detail.endTime()).hasToString("15:00");
        assertThat(detail.statusLabel()).isEqualTo("HV hủy");
        assertThat(detail.bookedAt()).hasToString("2026-12-01T09:30");
        assertThat(detail.confirmedAt()).hasToString("2026-12-01T10:00");
        assertThat(detail.cancelledAt()).hasToString("2026-12-09T18:45");
        assertThat(detail.cancelReason()).isEqualTo("Bận lịch thi học kỳ");
        assertThat(detail.rejectedInsteadOfCancelled()).isFalse();
    }

    private Booking sampleBooking(String trainerName, String trainerCode, Instant startAt) {
        AppUser admin = new AppUser("0900000099", "admin@test.local", "hash", UserRole.ADMIN, false);
        AppUser memberAcc = new AppUser("0900000001", "member@test.local", "hash", UserRole.MEMBER, false);
        memberAcc.setDisplayName("Hội Viên Mẫu");
        ReflectionTestUtils.setField(memberAcc, "id", UUID.randomUUID());

        AppUser trainerAcc = new AppUser("0900000002", trainerCode + "@test.local", "hash", UserRole.TRAINER, false);
        trainerAcc.setDisplayName(trainerName);
        ReflectionTestUtils.setField(trainerAcc, "id", UUID.randomUUID());

        Member member = new Member(
                "Hội Viên Mẫu", "0900000001", "member@test.local",
                LocalDate.of(2001, 5, 10), Gender.FEMALE, "079123456789",
                "TP.HCM", null, memberAcc);
        ReflectionTestUtils.setField(member, "id", UUID.randomUUID());
        ReflectionTestUtils.setField(member, "memberCode", "MEM-ABCDEF123456");

        Trainer trainer = new Trainer(trainerAcc, trainerCode, LocalDate.of(2025, 1, 1), "Fitness", 4, "ACE", "Bio");
        ReflectionTestUtils.setField(trainer, "id", UUID.randomUUID());

        MembershipPackage pkg = new MembershipPackage(
                "PKG-01", "Gói VIP", "Mô tả", 30, BigDecimal.valueOf(2_000_000), 10, admin);
        MemberSubscription sub = new MemberSubscription(
                member, pkg, admin, LocalDate.of(2026, 11, 1), LocalDate.of(2026, 12, 31));
        ReflectionTestUtils.setField(sub, "id", UUID.randomUUID());

        PTAvailability slot = new PTAvailability(trainer, startAt);
        ReflectionTestUtils.setField(slot, "id", UUID.randomUUID());

        Booking booking = new Booking(member, trainer, sub, slot);
        ReflectionTestUtils.setField(booking, "id", UUID.randomUUID());
        ReflectionTestUtils.setField(booking, "createdAt", startAt.minusSeconds(86_400));
        return booking;
    }

    private ScheduleBookingRow toRow(Booking b) {
        return new ScheduleBookingRow(
                b.getId(),
                b.getScheduledStartAt(),
                b.getScheduledEndAt(),
                b.getStatus(),
                b.getMember().getId(),
                b.getMember().getFullName(),
                b.getMember().getPhone(),
                b.getMember().getAvatarUrl(),
                b.getTrainer().getId(),
                b.getTrainer().getEmployeeCode(),
                b.getTrainer().getAvatarUrl(),
                b.getTrainer().getAccount().getDisplayName());
    }
}
