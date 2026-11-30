package com.gymmanagement.api.staff.entity;

import com.gymmanagement.api.auth.entity.AppUser;
import com.gymmanagement.api.shared.entity.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Inheritance;
import jakarta.persistence.InheritanceType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import java.time.LocalDate;

@Entity
@Table(name = "staff")
@Inheritance(strategy = InheritanceType.JOINED)
public abstract class Staff extends BaseEntity {
    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "account_id", nullable = false, unique = true)
    private AppUser account;

    @Column(name = "employee_code", nullable = false, unique = true, length = 30)
    private String employeeCode;

    @Column(name = "hire_date", nullable = false)
    private LocalDate hireDate;

    protected Staff() {
    }

    protected Staff(AppUser account, String employeeCode, LocalDate hireDate) {
        this.account = account;
        this.employeeCode = employeeCode;
        this.hireDate = hireDate;
    }

    public AppUser getAccount() { return account; }
    public String getEmployeeCode() { return employeeCode; }
    public LocalDate getHireDate() { return hireDate; }

    public void setEmployeeCode(String employeeCode) { this.employeeCode = employeeCode; }
    public void setHireDate(LocalDate hireDate) { this.hireDate = hireDate; }
}
