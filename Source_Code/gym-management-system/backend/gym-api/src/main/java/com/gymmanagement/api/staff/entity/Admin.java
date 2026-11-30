package com.gymmanagement.api.staff.entity;

import com.gymmanagement.api.auth.entity.AppUser;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.time.LocalDate;

@Entity
@Table(name = "admins")
public class Admin extends Staff {
    @Column(name = "admin_level", length = 50)
    private String adminLevel;

    protected Admin() {
    }

    public Admin(AppUser account, String employeeCode, LocalDate hireDate, String adminLevel) {
        super(account, employeeCode, hireDate);
        this.adminLevel = adminLevel;
    }

    public String getAdminLevel() { return adminLevel; }
    public void setAdminLevel(String adminLevel) { this.adminLevel = adminLevel; }
}
