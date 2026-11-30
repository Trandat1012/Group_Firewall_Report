package com.gymmanagement.api.staff.entity;

import com.gymmanagement.api.auth.entity.AppUser;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.time.LocalDate;

@Entity
@Table(name = "receptionists")
public class Receptionist extends Staff {
    @Column(length = 100)
    private String shift;

    protected Receptionist() {
    }

    public Receptionist(AppUser account, String employeeCode, LocalDate hireDate, String shift) {
        super(account, employeeCode, hireDate);
        this.shift = shift;
    }

    public String getShift() { return shift; }
    public void setShift(String shift) { this.shift = shift; }
}
