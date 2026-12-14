package com.catalogstudio.user;

import com.catalogstudio.common.exception.ApiException;
import org.springframework.util.StringUtils;

/** Indian mobile normalization shared by auth, settings, and checkout. */
public final class MobileNumbers {

    private MobileNumbers() {}

    /** Returns 10-digit local Indian mobile, or throws. */
    public static String requireIndian10(String raw) {
        String digits = normalizeCandidate(raw);
        if (digits.startsWith("91") && digits.length() == 12) {
            digits = digits.substring(2);
        }
        if (digits.length() != 10 || digits.charAt(0) < '6') {
            throw ApiException.badRequest("Enter a valid 10-digit Indian mobile number");
        }
        return digits;
    }

    /**
     * Register / verify mobile: India → 10 local digits; other countries → E.164 digits (no +).
     * Strips trunk {@code 0} and {@code 91} country prefix when present.
     */
    public static String requireMobile(String raw) {
        String digits = normalizeCandidate(raw);
        if (digits.startsWith("91") && digits.length() == 12) {
            digits = digits.substring(2);
        }
        if (digits.length() == 10 && digits.charAt(0) >= '6') {
            return digits;
        }
        if (digits.length() >= 10 && digits.length() <= 15) {
            return digits;
        }
        throw ApiException.badRequest("Enter a valid mobile number with country code");
    }

    private static String normalizeCandidate(String raw) {
        String digits = digitsOnly(raw);
        // Trunk prefix: 0XXXXXXXXXX → XXXXXXXXXX
        if (digits.length() == 11 && digits.startsWith("0")) {
            digits = digits.substring(1);
        }
        while (digits.startsWith("0") && digits.length() > 10) {
            digits = digits.substring(1);
        }
        return digits;
    }

    public static boolean looksLikeIndian10(String raw) {
        try {
            requireIndian10(raw);
            return true;
        } catch (RuntimeException ex) {
            return false;
        }
    }

    public static String mask(String mobile) {
        String digits = digitsOnly(mobile);
        if (digits.length() < 4) {
            return "****";
        }
        return "******" + digits.substring(digits.length() - 4);
    }

    public static String digitsOnly(String raw) {
        if (!StringUtils.hasText(raw)) {
            return "";
        }
        return raw.replaceAll("[^0-9]", "");
    }
}
