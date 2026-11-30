package com.gymmanagement.api.staff.dto;

import com.gymmanagement.api.staff.entity.Receptionist;
import jakarta.validation.constraints.*;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Page;

public final class ReceptionistDtos {
    private ReceptionistDtos() {}

    public record ProfileRequest(
            @NotBlank(message = "Vui lòng nhập họ tên") @Size(max = 120) String fullName,
            @NotBlank @Pattern(regexp = "^[0-9+]{9,15}$", message = "Số điện thoại không hợp lệ") String phone,
            @NotBlank @Email(message = "Email không hợp lệ") @Size(max = 255) String email,
            @Size(max = 30) String employeeCode,
            @NotNull @PastOrPresent(message = "Ngày vào làm không thể nằm trong tương lai") LocalDate hireDate,
            @Size(max = 100) String shift) {}

    public record StatusRequest(@NotNull Boolean active) {}

    public record ReceptionistResponse(UUID id, String fullName, String phone, String email,
            String employeeCode, LocalDate hireDate, String shift, boolean active, boolean locked,
            boolean mustChangePassword, Instant createdAt, Instant updatedAt) {
        public static ReceptionistResponse from(Receptionist receptionist) {
            var account = receptionist.getAccount();
            return new ReceptionistResponse(receptionist.getId(), account.getDisplayName(), account.getPhone(),
                    account.getEmail(), receptionist.getEmployeeCode(), receptionist.getHireDate(),
                    receptionist.getShift(), account.isEnabled(), account.isLocked(),
                    account.isMustChangePassword(), account.getCreatedAt(), account.getUpdatedAt());
        }
    }

    public record ReceptionistPage(List<ReceptionistResponse> content, int number, int totalPages,
            long totalElements, boolean first, boolean last) {
        public static ReceptionistPage from(Page<Receptionist> page) {
            return new ReceptionistPage(page.getContent().stream().map(ReceptionistResponse::from).toList(),
                    page.getNumber(), page.getTotalPages(), page.getTotalElements(), page.isFirst(), page.isLast());
        }
    }

    public record AccountOperationResponse(ReceptionistResponse receptionist, boolean emailSent, String message) {}
}
