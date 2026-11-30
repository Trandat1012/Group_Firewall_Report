package com.gymmanagement.api.booking.entity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.gymmanagement.api.auth.entity.AppUser;
import com.gymmanagement.api.auth.entity.UserRole;
import com.gymmanagement.api.member.entity.Gender;
import com.gymmanagement.api.member.entity.Member;
import com.gymmanagement.api.membership.entity.MemberSubscription;
import com.gymmanagement.api.membership.entity.MembershipPackage;
import com.gymmanagement.api.trainer.entity.Trainer;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;

class BookingRulesTest {

    @Test
    void completedSessionConsumesExactlyOnePtTurn() {
        Fixture fixture = new Fixture(2, Instant.now().minusSeconds(7_200));
        Booking booking = fixture.booking;
        booking.confirm(Instant.now().minusSeconds(7_000));

        booking.complete(Instant.now());

        assertThat(booking.getStatus()).isEqualTo(BookingStatus.COMPLETED);
        assertThat(fixture.subscription.getRemainingPtSessions()).isEqualTo(1);
        assertThatThrownBy(() -> booking.complete(Instant.now()))
                .isInstanceOf(IllegalStateException.class);
        assertThat(fixture.subscription.getRemainingPtSessions()).isEqualTo(1);
    }

    @Test
    void memberMustCancelAtLeastSixtyMinutesBeforeStart() {
        Fixture tooLate = new Fixture(2, Instant.now().plusSeconds(3_599));
        assertThatThrownBy(() -> tooLate.booking.cancelByMember(
                tooLate.memberAccount, "Bận đột xuất", Instant.now()))
                .isInstanceOf(IllegalStateException.class);

        Fixture inTime = new Fixture(2, Instant.now().plusSeconds(7_200));
        inTime.booking.cancelByMember(inTime.memberAccount, "Bận đột xuất", Instant.now());
        assertThat(inTime.booking.getStatus()).isEqualTo(BookingStatus.CANCELLED_BY_MEMBER);
        assertThat(inTime.booking.getCancelReason()).isEqualTo("Bận đột xuất");
    }

    @Test
    void reviewRequiresCompletedBookingAndRatingCanBeEdited() {
        Fixture fixture = new Fixture(1, Instant.now().minusSeconds(7_200));
        assertThatThrownBy(() -> new Review(fixture.booking, 5, null))
                .isInstanceOf(IllegalStateException.class);

        fixture.booking.confirm(Instant.now().minusSeconds(7_000));
        fixture.booking.complete(Instant.now());
        Review review = new Review(fixture.booking, 5, null);
        review.update(4, "Buổi tập tốt");

        assertThat(review.getRatingStars()).isEqualTo(4);
        assertThat(review.getComment()).isEqualTo("Buổi tập tốt");
        assertThatThrownBy(() -> review.update(0, null))
                .isInstanceOf(IllegalArgumentException.class);
    }

    private static final class Fixture {
        private final AppUser memberAccount;
        private final MemberSubscription subscription;
        private final Booking booking;

        private Fixture(int ptSessions, Instant startAt) {
            AppUser admin = user("0900000099", "admin@test.local", UserRole.ADMIN);
            memberAccount = user("0900000001", "member@test.local", UserRole.MEMBER);
            AppUser trainerAccount = user("0900000002", "trainer@test.local", UserRole.TRAINER);
            Member member = new Member(
                    "Hội viên test", memberAccount.getPhone(), memberAccount.getEmail(),
                    LocalDate.of(2000, 1, 1), Gender.MALE, "012345678901",
                    "TP.HCM", null, memberAccount);
            Trainer trainer = new Trainer(
                    trainerAccount, "PT-TEST", LocalDate.now(), "Gym", 3, "NASM", "Test");
            MembershipPackage membershipPackage = new MembershipPackage(
                    "PKG-TEST", "Gói test", "Dùng để kiểm tra quy tắc", 30,
                    BigDecimal.valueOf(1_000_000), ptSessions, admin);
            subscription = new MemberSubscription(
                    member, membershipPackage, admin, LocalDate.now().minusDays(1), LocalDate.now().plusDays(30));
            booking = new Booking(member, trainer, subscription, new PTAvailability(trainer, startAt));
        }

        private static AppUser user(String phone, String email, UserRole role) {
            AppUser user = new AppUser(phone, email, "hash", role, false);
            user.setDisplayName(email);
            return user;
        }
    }
}
