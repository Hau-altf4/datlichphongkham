package com.phongkham.desktop.utils;

import com.phongkham.desktop.models.User;

public class SessionManager {
    private boolean loggedIn = false;
    private int userId = -1;
    private String fullName = "";
    private String email = "";
    private String phone = "";
    private String role = "";

    public synchronized void createLoginSession(User user) {
        this.loggedIn = true;
        this.userId = user.getId();
        this.fullName = safe(user.getFullName());
        this.email = safe(user.getEmail());
        this.phone = safe(user.getPhone());
        this.role = safe(user.getRole());
    }

    public synchronized boolean isLoggedIn() {
        return loggedIn;
    }

    public synchronized int getUserId() {
        return userId;
    }

    public synchronized String getFullName() {
        return fullName;
    }

    public synchronized String getRole() {
        return role;
    }

    public synchronized String getPhone() {
        return phone;
    }

    public synchronized String getEmail() {
        return email;
    }

    public synchronized void logout() {
        loggedIn = false;
        userId = -1;
        fullName = "";
        email = "";
        phone = "";
        role = "";
    }

    private static String safe(String value) {
        return value == null ? "" : value;
    }
}
