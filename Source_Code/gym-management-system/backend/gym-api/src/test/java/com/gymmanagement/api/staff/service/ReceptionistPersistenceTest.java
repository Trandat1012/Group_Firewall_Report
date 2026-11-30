package com.gymmanagement.api.staff.service;

import com.gymmanagement.api.auth.entity.AppUser;
import com.gymmanagement.api.auth.entity.UserRole;
import com.gymmanagement.api.auth.repository.AppUserRepository;
import com.gymmanagement.api.auth.repository.RefreshTokenRepository;
import com.gymmanagement.api.auth.service.TemporaryPasswordGenerator;
import com.gymmanagement.api.auth.service.email.EmailService;
import com.gymmanagement.api.shared.exception.DuplicateResourceException;
import com.gymmanagement.api.staff.dto.ReceptionistDtos.ProfileRequest;
import com.gymmanagement.api.staff.entity.Admin;
import com.gymmanagement.api.staff.entity.Receptionist;
import com.gymmanagement.api.staff.repository.*;
import java.time.LocalDate;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

@DataJpaTest(properties = {"spring.jpa.hibernate.ddl-auto=create-drop", "spring.config.import=", "spring.profiles.active=test"}, showSql = false)
class ReceptionistPersistenceTest {
    @Autowired ReceptionistRepository receptionists;
    @Autowired StaffRepository staff;
    @Autowired AppUserRepository accounts;
    @Autowired RefreshTokenRepository tokens;
    @Autowired PlatformTransactionManager manager;
    private ReceptionistService service;
    private EmailService email;

    @BeforeEach void setUp() {
        email = mock(EmailService.class);
        service = new ReceptionistService(receptionists, staff, accounts, tokens, new BCryptPasswordEncoder(),
                new TemporaryPasswordGenerator(), email, manager, "smtp");
    }

    @Test void joinedProfilePersistsAndSearchCombinesFiltersWithPaging() {
        service.create(request("LT-001", "0901234567", "one@example.com", "Sáng"));
        service.create(request("LT-002", "0901234568", "two@example.com", "Tối"));
        service.create(request("LT-003", "0901234569", "three@example.com", "Sáng"));
        var page = service.findAll("NGUYỄN", "ACTIVE", "Sáng", 0, 1);
        assertThat(page.totalElements()).isEqualTo(2);
        assertThat(page.totalPages()).isEqualTo(2);
        assertThat(page.content()).hasSize(1);
        assertThat(page.content().getFirst().employeeCode()).isEqualTo("LT-001");
        assertThat(page.content().getFirst().fullName()).isEqualTo("Nguyễn An");
        assertThat(page.last()).isFalse();
        assertThat(service.findAll("%", null, null, 0, 15).totalElements()).isZero();
    }

    @Test void codeCollisionWithAdminIsRejected() {
        AppUser admin = accounts.saveAndFlush(new AppUser("0900000000", "admin@example.com", "hash", UserRole.ADMIN, false));
        staff.saveAndFlush(new Admin(admin, "LT-001", LocalDate.now(), "SYSTEM"));
        assertThatThrownBy(() -> service.create(request("lt-001", "0901234567", "one@example.com", "Sáng")))
                .isInstanceOf(DuplicateResourceException.class);
        assertThat(receptionists.count()).isZero();
        assertThat(accounts.count()).isEqualTo(1);
        verifyNoInteractions(email);
    }

    @Test void lockedQueryUpdatesJoinedProfileAndDoesNotUnlockIt() {
        var created = service.create(request("LT-001", "0901234567", "one@example.com", "Sáng"));
        var id = created.receptionist().id();
        var account = receptionists.findById(id).orElseThrow().getAccount();
        account.setLocked(true);
        service.updateStatus(id, false);
        service.updateStatus(id, true);
        service.update(id, request("LT-001", "0901234567", "one@example.com", "Tối"));
        assertThat(service.findById(id).shift()).isEqualTo("Tối");
        assertThat(service.findById(id).locked()).isTrue();
        assertThat(account.getCredentialVersion()).isEqualTo(1);
        assertThat(accounts.count()).isEqualTo(1);
    }

    private ProfileRequest request(String code, String phone, String email, String shift) {
        return new ProfileRequest("Nguyễn An", phone, email, code, LocalDate.now(), shift);
    }
}
