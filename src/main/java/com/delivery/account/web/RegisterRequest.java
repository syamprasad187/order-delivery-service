package com.delivery.account.web;

import com.delivery.account.application.NewAccount;
import com.delivery.shared.geo.GeoPoint;
import com.delivery.shared.security.Role;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.jspecify.annotations.Nullable;

record RegisterRequest(
        @NotBlank @Email @Size(max = 254) String email,
        // BCrypt only accepts 72 bytes, and an ASCII character is always one byte.
        @NotNull @Pattern(regexp = "[ -~]{8,72}", message = "must be 8 to 72 letters, digits or symbols") String password,
        @NotBlank @Size(max = 100) @Pattern(regexp = "\\P{Cntrl}*", message = "must not contain control characters") String name,
        @NotNull Role role,
        @Nullable @Valid GeoPoint location,
        @Nullable @Min(1) @Max(10) Integer capacity) {

    NewAccount toNewAccount() {
        return new NewAccount(email, password, name.strip(), role, location, capacity);
    }

    @Override
    public String toString() {
        return "RegisterRequest[email=" + email + ", password=<hidden>, role=" + role + "]";
    }
}
