package com.gymmanagement.api.staff.service;

import com.gymmanagement.api.auth.entity.AppUser;
import com.gymmanagement.api.auth.entity.UserRole;
import com.gymmanagement.api.auth.repository.AppUserRepository;
import com.gymmanagement.api.auth.repository.RefreshTokenRepository;
import com.gymmanagement.api.auth.service.TemporaryPasswordGenerator;
import com.gymmanagement.api.auth.service.email.EmailService;
import com.gymmanagement.api.shared.cache.AdminLookupCache;
import com.gymmanagement.api.shared.exception.DuplicateResourceException;
import com.gymmanagement.api.shared.exception.ResourceNotFoundException;
import com.gymmanagement.api.staff.dto.ReceptionistDtos.*;
import com.gymmanagement.api.staff.entity.Receptionist;
import com.gymmanagement.api.staff.repository.ReceptionistRepository;
import com.gymmanagement.api.staff.repository.StaffRepository;
import java.util.Locale;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

@Service
public class ReceptionistService {
    private static final Logger log = LoggerFactory.getLogger(ReceptionistService.class);
    private final ReceptionistRepository receptionists;
    private final StaffRepository staff;
    private final AppUserRepository accounts;
    private final RefreshTokenRepository refreshTokens;
    private final PasswordEncoder encoder;
    private final TemporaryPasswordGenerator passwords;
    private final EmailService email;
    private final TransactionTemplate transactions;
    private final boolean smtp;
    private final AdminLookupCache lookupCache;

    public ReceptionistService(ReceptionistRepository receptionists, StaffRepository staff,
            AppUserRepository accounts, RefreshTokenRepository refreshTokens, PasswordEncoder encoder,
            TemporaryPasswordGenerator passwords, EmailService email, PlatformTransactionManager manager,
            @Value("${mail.delivery:console}") String delivery) {
        this(receptionists, staff, accounts, refreshTokens, encoder, passwords, email, manager, delivery, (AdminLookupCache) null);
    }

    @Autowired
    public ReceptionistService(ReceptionistRepository receptionists, StaffRepository staff,
            AppUserRepository accounts, RefreshTokenRepository refreshTokens, PasswordEncoder encoder,
            TemporaryPasswordGenerator passwords, EmailService email, PlatformTransactionManager manager,
            @Value("${mail.delivery:console}") String delivery,
            ObjectProvider<AdminLookupCache> lookupCacheProvider) {
        this(receptionists, staff, accounts, refreshTokens, encoder, passwords, email, manager, delivery,
                lookupCacheProvider == null ? null : lookupCacheProvider.getIfAvailable());
    }

    private ReceptionistService(ReceptionistRepository receptionists, StaffRepository staff,
            AppUserRepository accounts, RefreshTokenRepository refreshTokens, PasswordEncoder encoder,
            TemporaryPasswordGenerator passwords, EmailService email, PlatformTransactionManager manager,
            String delivery, AdminLookupCache lookupCache) {
        this.receptionists = receptionists;
        this.staff = staff;
        this.accounts = accounts;
        this.refreshTokens = refreshTokens;
        this.encoder = encoder;
        this.passwords = passwords;
        this.email = email;
        this.transactions = new TransactionTemplate(manager);
        this.smtp = "smtp".equals(delivery);
        this.lookupCache = lookupCache;
    }

    @Transactional(readOnly = true)
    public ReceptionistPage findAll(String query, String status, String shift, int page, int size) {
        if (page < 0 || size < 1 || size > 100) throw new IllegalArgumentException("Phân trang không hợp lệ");
        if (status != null && !status.isBlank() && !java.util.Set.of("ACTIVE", "INACTIVE", "LOCKED").contains(status))
            throw new IllegalArgumentException("Trạng thái tài khoản không hợp lệ");
        String keyword = query == null ? "" : query.trim().toLowerCase(Locale.ROOT);
        Specification<Receptionist> filter = (root, cq, cb) -> {
            var predicates = new java.util.ArrayList<jakarta.persistence.criteria.Predicate>();
            var account = root.join("account");
            if (!keyword.isEmpty()) {
                String pattern = "%" + keyword.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + "%";
                predicates.add(cb.or(cb.like(cb.lower(account.get("displayName")), pattern, '\\'),
                        cb.like(cb.lower(account.get("phone")), pattern, '\\'),
                        cb.like(cb.lower(account.get("email")), pattern, '\\')));
            }
            if ("ACTIVE".equals(status)) predicates.add(cb.and(cb.isTrue(account.get("enabled")), cb.isFalse(account.get("locked"))));
            if ("INACTIVE".equals(status)) predicates.add(cb.isFalse(account.get("enabled")));
            if ("LOCKED".equals(status)) predicates.add(cb.isTrue(account.get("locked")));
            if (shift != null && !shift.isBlank()) predicates.add(cb.equal(root.get("shift"), shift.trim()));
            return cb.and(predicates.toArray(jakarta.persistence.criteria.Predicate[]::new));
        };
        return ReceptionistPage.from(receptionists.findAll(filter,
                PageRequest.of(page, size, Sort.by("account.displayName").and(Sort.by("id")))));
    }

    @Transactional(readOnly = true)
    public ReceptionistResponse findById(UUID id) { return ReceptionistResponse.from(require(id)); }

    // Commit account and profile together before attempting delivery. A mail failure must not undo a created account.
    public AccountOperationResponse create(ProfileRequest request) {
        String password = passwords.generate();
        ReceptionistResponse response;
        try {
            response = transactions.execute(tx -> {
                ProfileRequest clean = normalize(request, generateEmployeeCode());
                checkDuplicates(clean, null, null);
                AppUser account = new AppUser(clean.phone(), clean.email(), encoder.encode(password), UserRole.RECEPTIONIST, true);
                account.setDisplayName(clean.fullName());
                accounts.saveAndFlush(account);
                Receptionist receptionist = new Receptionist(account, clean.employeeCode(), clean.hireDate(), clean.shift());
                receptionists.saveAndFlush(receptionist);
                return ReceptionistResponse.from(receptionist);
            });
        } catch (DataIntegrityViolationException ex) {
            throw duplicate(ex);
        }
        return deliver(response, password, "Đã tạo tài khoản lễ tân.");
    }

    @Transactional
    public ReceptionistResponse update(UUID id, ProfileRequest request) {
        Receptionist receptionist = requireForUpdate(id);
        AppUser account = receptionist.getAccount();
        ProfileRequest clean = normalize(request, receptionist.getEmployeeCode());
        checkDuplicates(clean, id, account.getId());
        account.setDisplayName(clean.fullName());
        account.setPhone(clean.phone());
        account.setEmail(clean.email());
        receptionist.setHireDate(clean.hireDate());
        if (request.shift() != null) receptionist.setShift(clean.shift());
        try {
            accounts.flush();
            receptionists.flush();
        } catch (DataIntegrityViolationException ex) { throw duplicate(ex); }
        if (lookupCache != null) lookupCache.evictAccount(account.getId());
        return ReceptionistResponse.from(receptionist);
    }

    @Transactional
    public ReceptionistResponse updateStatus(UUID id, boolean active) {
        Receptionist receptionist = requireForUpdate(id);
        AppUser account = receptionist.getAccount();
        if (account.isEnabled() != active) {
            account.setEnabled(active);
            if (!active) {
                account.invalidateCredentials();
                refreshTokens.deleteByUserId(account.getId());
            }
        }
        accounts.flush();
        if (lookupCache != null) lookupCache.evictAccount(account.getId());
        return ReceptionistResponse.from(receptionist);
    }

    public AccountOperationResponse resetPassword(UUID id) {
        String password = passwords.generate();
        ReceptionistResponse response = transactions.execute(tx -> {
            Receptionist receptionist = requireForUpdate(id);
            AppUser account = receptionist.getAccount();
            account.setPasswordHash(encoder.encode(password));
            account.setMustChangePassword(true);
            account.invalidateCredentials();
            refreshTokens.deleteByUserId(account.getId());
            accounts.flush();
            if (lookupCache != null) lookupCache.evictAccount(account.getId());
            return ReceptionistResponse.from(receptionist);
        });
        return deliver(response, password, "Đã đặt lại mật khẩu lễ tân.");
    }

    private AccountOperationResponse deliver(ReceptionistResponse response, String password, String message) {
        try {
            email.sendReceptionistTemporaryPassword(response.email(), response.fullName(), response.phone(), password);
            if (smtp) return new AccountOperationResponse(response, true, message + " Đã gửi mật khẩu tạm qua email.");
            return new AccountOperationResponse(response, false,
                    message + " Chế độ email console chưa gửi mật khẩu. Hãy cấu hình SMTP và cấp lại mật khẩu.");
        } catch (RuntimeException ex) {
            log.warn("Receptionist password email delivery failed for account profile {}", response.id());
            return new AccountOperationResponse(response, false,
                    message + " Chưa gửi được email. Hãy kiểm tra cấu hình email và cấp lại mật khẩu từ trang chi tiết.");
        }
    }

    private Receptionist require(UUID id) {
        return receptionists.findById(id).orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy lễ tân"));
    }

    private Receptionist requireForUpdate(UUID id) {
        return receptionists.findForUpdate(id).orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy lễ tân"));
    }

    private ProfileRequest normalize(ProfileRequest request, String fallbackEmployeeCode) {
        String employeeCode = request.employeeCode() == null || request.employeeCode().isBlank()
                ? fallbackEmployeeCode
                : request.employeeCode().trim().toUpperCase(Locale.ROOT);
        return new ProfileRequest(request.fullName().trim(), request.phone().trim(),
                request.email().trim().toLowerCase(Locale.ROOT), employeeCode,
                request.hireDate(), request.shift() == null || request.shift().isBlank() ? null : request.shift().trim());
    }

    private void checkDuplicates(ProfileRequest request, UUID id, UUID accountId) {
        boolean phoneUsed = accountId == null ? accounts.existsByPhone(request.phone()) : accounts.existsByPhoneAndIdNot(request.phone(), accountId);
        boolean emailUsed = accountId == null ? accounts.existsByEmail(request.email()) : accounts.existsByEmailAndIdNot(request.email(), accountId);
        if (phoneUsed) throw new DuplicateResourceException("Số điện thoại đã được sử dụng");
        if (emailUsed) throw new DuplicateResourceException("Email đã được sử dụng");
    }

    private DuplicateResourceException duplicate(Exception ex) {
        return new DuplicateResourceException("Số điện thoại hoặc email đã được sử dụng", ex);
    }

    private String generateEmployeeCode() {
        String code;
        do {
            code = "LT-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase(Locale.ROOT);
        } while (staff.existsByEmployeeCode(code));
        return code;
    }
}
