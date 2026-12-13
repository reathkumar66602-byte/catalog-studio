package com.catalogstudio.auth.dto;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record RegisterRequest(
        @Size(max = 80, message = "Username must be at most 80 characters")
        String username,
        @Size(max = 120) String fullName,
        @Size(max = 200) String businessName,
        @NotBlank(message = "Email is required")
        @Email(message = "Enter a valid email address")
        @Size(max = 255) String email,
        @Size(max = 255) String confirmEmail,
        @NotBlank(message = "Mobile number is required")
        @Pattern(regexp = "^[0-9+]{10,15}$", message = "Enter a valid 10-digit Indian mobile number")
        String mobile,
        /** SMS or WHATSAPP when OTP templates are ready; server may fall back to EMAIL. */
        @Size(max = 16) String otpChannel,
        @Size(max = 40) String referralCode,
        @NotBlank(message = "Password is required")
        @Size(min = 8, max = 72, message = "Password must be 8–72 characters")
        String password,
        @NotBlank(message = "Confirm password is required") String confirmPassword,
        @AssertTrue(message = "You must accept the Terms of Service and Privacy Policy")
        boolean termsAccepted
) {}
