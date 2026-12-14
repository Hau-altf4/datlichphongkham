package com.phongkham.desktop.models;

import java.io.Serializable;

public class User implements Serializable {
    public static final String ROLE_PATIENT = "PATIENT";
    public static final String ROLE_DOCTOR = "DOCTOR";
    public static final String ROLE_STAFF = "STAFF";
    public static final String ROLE_NURSE = "NURSE";
    public static final String ROLE_ADMIN = "ADMIN";
    public static final String ROLE_ACCOUNTANT = "ACCOUNTANT";
    public static final String ROLE_OWNER = "OWNER";
    public static final String ROLE_HR_MANAGER = "HR_MANAGER";
    public static final String ROLE_OPS_MANAGER = "OPS_MANAGER";
    public static final String ROLE_FACILITY = "FACILITY";

    private int id;
    private String userCode;
    private String fullName;
    private String email;
    private String phone;
    private String role;
    private boolean isLocked;
    private boolean mustChangePassword;

    public User() {}

    public int getId() { return id; }
    public void setId(int id) {
        this.id = id;
        if (this.userCode == null) this.userCode = "ND" + String.format("%03d", id);
    }

    public String getUserCode() { return userCode != null ? userCode : "ND" + String.format("%03d", id); }
    public void setUserCode(String userCode) { this.userCode = userCode; }

    public String getFullName() { return fullName; }
    public void setFullName(String fullName) { this.fullName = fullName; }

    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }

    public String getPhone() { return phone; }
    public void setPhone(String phone) { this.phone = phone; }

    public String getRole() { return role; }
    public void setRole(String role) { this.role = role; }

    public boolean isLocked() { return isLocked; }
    public void setLocked(boolean locked) { isLocked = locked; }

    public boolean isMustChangePassword() { return mustChangePassword; }
    public void setMustChangePassword(boolean mustChangePassword) { this.mustChangePassword = mustChangePassword; }
}
