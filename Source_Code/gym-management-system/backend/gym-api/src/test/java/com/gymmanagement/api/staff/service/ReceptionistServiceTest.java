package com.gymmanagement.api.staff.service;

import com.gymmanagement.api.auth.entity.AppUser;
import com.gymmanagement.api.auth.entity.UserRole;
import com.gymmanagement.api.auth.repository.AppUserRepository;
import com.gymmanagement.api.auth.repository.RefreshTokenRepository;
import com.gymmanagement.api.auth.service.TemporaryPasswordGenerator;
import com.gymmanagement.api.auth.service.email.EmailService;
import com.gymmanagement.api.shared.exception.DuplicateResourceException;
import com.gymmanagement.api.staff.dto.ReceptionistDtos.ProfileRequest;
import com.gymmanagement.api.staff.entity.Receptionist;
import com.gymmanagement.api.staff.repository.ReceptionistRepository;
import com.gymmanagement.api.staff.repository.StaffRepository;
import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.SimpleTransactionStatus;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;

class ReceptionistServiceTest {
    private final ReceptionistRepository receptionists = mock(ReceptionistRepository.class);
    private final StaffRepository staff = mock(StaffRepository.class);
    private final AppUserRepository accounts = mock(AppUserRepository.class);
    private final RefreshTokenRepository tokens = mock(RefreshTokenRepository.class);
    private final PasswordEncoder encoder = mock(PasswordEncoder.class);
    private final TemporaryPasswordGenerator passwords = mock(TemporaryPasswordGenerator.class);
    private final EmailService email = mock(EmailService.class);
    private final PlatformTransactionManager manager = mock(PlatformTransactionManager.class);
    private ReceptionistService service;
    private final UUID id = UUID.randomUUID();
    private final UUID accountId = UUID.randomUUID();
    private final ProfileRequest request = new ProfileRequest(" Nguyễn An ", "0901234567", "AN@EXAMPLE.COM", "lt-001", LocalDate.now(), "Sáng");

    @BeforeEach
    void setUp() {
        service = new ReceptionistService(receptionists, staff, accounts, tokens, encoder, passwords, email, manager, "smtp");
        when(manager.getTransaction(any(TransactionDefinition.class))).thenReturn(new SimpleTransactionStatus());
    }

    @Test
    void createsReceptionistWithHashedTemporaryPasswordAndSendsOnlyAfterCommit() {
        when(passwords.generate()).thenReturn("Temporary123!");
        when(encoder.encode("Temporary123!")).thenReturn("hashed");
        var response = service.create(request);
        var captor = org.mockito.ArgumentCaptor.forClass(AppUser.class);
        verify(accounts).saveAndFlush(captor.capture());
        assertThat(captor.getValue().getRole()).isEqualTo(UserRole.RECEPTIONIST);
        assertThat(captor.getValue().getPasswordHash()).isEqualTo("hashed");
        assertThat(captor.getValue().isMustChangePassword()).isTrue();
        assertThat(response.receptionist().fullName()).isEqualTo("Nguyễn An");
        assertThat(response.receptionist().employeeCode()).isEqualTo("LT-001");
        var order = inOrder(manager, email);
        order.verify(manager).commit(any());
        order.verify(email).sendReceptionistTemporaryPassword("an@example.com", "Nguyễn An", "0901234567", "Temporary123!");
        assertThat(response.emailSent()).isTrue();
    }

    @Test
    void rejectsEmployeeCodeAlreadyUsedByAnotherStaffTypeBeforeSaving() {
        when(staff.existsByEmployeeCode("LT-001")).thenReturn(true);
        assertThatThrownBy(() -> service.create(request)).isInstanceOf(DuplicateResourceException.class);
        verify(accounts, never()).saveAndFlush(any());
        verify(receptionists, never()).saveAndFlush(any());
        verify(manager).rollback(any());
        verifyNoInteractions(email);
    }

    @Test
    void duplicatePhoneIsCheckedAcrossAllRoles() {
        when(accounts.existsByPhone("0901234567")).thenReturn(true);
        assertThatThrownBy(() -> service.create(request)).isInstanceOf(DuplicateResourceException.class).hasMessageContaining("điện thoại");
        verify(accounts, never()).saveAndFlush(any());
    }

    @Test
    void databaseConflictRollsBackAndDoesNotSendEmail() {
        when(accounts.saveAndFlush(any())).thenThrow(new org.springframework.dao.DataIntegrityViolationException("unique"));
        assertThatThrownBy(() -> service.create(request)).isInstanceOf(DuplicateResourceException.class);
        verify(manager).rollback(any());
        verifyNoInteractions(email);
    }

    @Test
    void deliveryFailureReturnsCommittedAccountAndWarning() {
        doThrow(new IllegalStateException("SMTP failed")).when(email).sendReceptionistTemporaryPassword(any(), any(), any(), any());
        var response = service.create(request);
        assertThat(response.emailSent()).isFalse();
        assertThat(response.message()).contains("Đã tạo", "Chưa gửi");
        verify(manager).commit(any());
        verify(manager, never()).rollback(any());
    }

    @Test
    void consoleDeliveryDoesNotClaimEmailWasSent() {
        service = new ReceptionistService(receptionists, staff, accounts, tokens, encoder, passwords, email, manager, "console");
        assertThat(service.create(request).emailSent()).isFalse();
    }

    @Test
    void updateExcludesOwnAccountAndStaffId() {
        var person = existing();
        service.update(id, request);
        verify(accounts).existsByPhoneAndIdNot("0901234567", accountId);
        verify(accounts).existsByEmailAndIdNot("an@example.com", accountId);
        verify(staff).existsByEmployeeCodeAndIdNot("LT-001", id);
        assertThat(person.getAccount().getDisplayName()).isEqualTo("Nguyễn An");
        assertThat(person.getShift()).isEqualTo("Sáng");
    }

    @Test
    void deactivationRevokesCredentialsAndPreservesProfile() {
        var person = existing();
        service.updateStatus(id, false);
        assertThat(person.getAccount().isEnabled()).isFalse();
        assertThat(person.getAccount().getCredentialVersion()).isEqualTo(1);
        verify(tokens).deleteByUserId(accountId);
        verify(receptionists, never()).delete(any(Receptionist.class));
    }

    @Test
    void activationDoesNotUnlockAccount() {
        var person = existing();
        person.getAccount().setEnabled(false); person.getAccount().setLocked(true);
        service.updateStatus(id, true);
        assertThat(person.getAccount().isEnabled()).isTrue();
        assertThat(person.getAccount().isLocked()).isTrue();
    }

    @Test
    void resetInvalidatesCredentialsAndRequiresPasswordChange() {
        var person = existing();
        when(passwords.generate()).thenReturn("NewTemporary123!");
        when(encoder.encode("NewTemporary123!")).thenReturn("new-hash");
        service.resetPassword(id);
        assertThat(person.getAccount().getPasswordHash()).isEqualTo("new-hash");
        assertThat(person.getAccount().isMustChangePassword()).isTrue();
        assertThat(person.getAccount().getCredentialVersion()).isEqualTo(1);
        verify(tokens).deleteByUserId(accountId);
    }

    private Receptionist existing() {
        var account = new AppUser("0901234567", "an@example.com", "old-hash", UserRole.RECEPTIONIST, false);
        ReflectionTestUtils.setField(account, "id", accountId);
        var person = new Receptionist(account, "LT-001", LocalDate.now(), "Tối");
        when(receptionists.findForUpdate(id)).thenReturn(Optional.of(person));
        return person;
    }
}
