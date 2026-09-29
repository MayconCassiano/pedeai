package com.hamburgueria.web.dto;

import com.hamburgueria.validation.AdminEmail;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public final class AdminAccountDtos {

    private AdminAccountDtos() {}

    public static class AccountResponse {
        private String email;

        public AccountResponse() {}

        public AccountResponse(String email) {
            this.email = email;
        }

        public String getEmail() {
            return email;
        }
    }

    public static class ChangeEmailRequest {
        @AdminEmail
        private String email;

        @NotBlank(message = "Informe a senha atual")
        private String currentPassword;

        public String getEmail() {
            return email;
        }

        public void setEmail(String email) {
            this.email = email;
        }

        public String getCurrentPassword() {
            return currentPassword;
        }

        public void setCurrentPassword(String currentPassword) {
            this.currentPassword = currentPassword;
        }
    }

    public static class ChangePasswordRequest {
        @NotBlank(message = "Informe a senha atual")
        private String currentPassword;

        @NotBlank(message = "Informe a nova senha")
        @Size(min = 8, max = 72, message = "A nova senha deve ter entre 8 e 72 caracteres")
        private String newPassword;

        public String getCurrentPassword() {
            return currentPassword;
        }

        public void setCurrentPassword(String currentPassword) {
            this.currentPassword = currentPassword;
        }

        public String getNewPassword() {
            return newPassword;
        }

        public void setNewPassword(String newPassword) {
            this.newPassword = newPassword;
        }
    }
}
