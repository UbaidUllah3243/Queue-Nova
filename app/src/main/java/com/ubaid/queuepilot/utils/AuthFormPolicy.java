package com.ubaid.queuepilot.utils;

/** Presentation-only password checklist; Firebase and InputValidator enforce policy. */
public final class AuthFormPolicy {
    private AuthFormPolicy() {}
    public static int passwordScore(String value) {
        if (value == null || value.isEmpty()) return 0;
        int score = value.length() >= 8 ? 1 : 0;
        if (InputValidator.hasUppercase(value)) score++;
        if (InputValidator.hasLowercase(value)) score++;
        if (InputValidator.hasNumber(value)) score++;
        if (InputValidator.hasSpecialCharacter(value)) score++;
        return score;
    }
    public static boolean canRegister(String email, String password, String confirmation) {
        return InputValidator.isValidEmail(email) && InputValidator.isValidPassword(password)
                && InputValidator.passwordsMatch(password, confirmation);
    }
}
