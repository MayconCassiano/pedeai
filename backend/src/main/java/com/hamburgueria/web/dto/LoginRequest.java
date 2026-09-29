package com.hamburgueria.web.dto;

import com.hamburgueria.validation.AdminEmail;
import jakarta.validation.constraints.NotBlank;

public class LoginRequest {
    @AdminEmail
    private String email;

    @NotBlank
    private String password;

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public String getPassword() {
        return password;
    }

    public void setPassword(String password) {
        this.password = password;
    }
}
