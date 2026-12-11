
package com.ubaid.queuepilot.utils;

import java.util.Calendar;
import java.util.regex.Pattern;

public final class InputValidator {

    private InputValidator() {
    }

    private static final Pattern EMAIL_PATTERN =
            Pattern.compile(
                    "^[A-Za-z0-9._%+\\-]+@" +
                            "[A-Za-z0-9\\-]+(?:\\.[A-Za-z0-9\\-]+)+$"
            );

    private static final String SPECIAL_CHARACTERS =
            "^$*.[]{}()?\"!@#%&/\\,><':;|_~`-";

    public static boolean isNotBlank(String value) {
        return value != null && !value.trim().isEmpty();
    }

    public static boolean isValidFullName(String name) {

        if (!isNotBlank(name)) {
            return false;
        }

        int length = name.trim().length();

        return length >= 2 && length <= 100;
    }

    public static boolean isValidEmail(String email) {

        return isNotBlank(email)
                && email.trim().length() <= 254
                && EMAIL_PATTERN.matcher(
                email.trim()).matches();
    }

    public static boolean hasUppercase(String password) {

        if (password == null) {
            return false;
        }

        for (char c : password.toCharArray()) {
            if (c >= 'A' && c <= 'Z') {
                return true;
            }
        }

        return false;
    }

    public static boolean hasLowercase(String password) {

        if (password == null) {
            return false;
        }

        for (char c : password.toCharArray()) {
            if (c >= 'a' && c <= 'z') {
                return true;
            }
        }

        return false;
    }

    public static boolean hasNumber(String password) {

        if (password == null) {
            return false;
        }

        for (char c : password.toCharArray()) {
            if (c >= '0' && c <= '9') {
                return true;
            }
        }

        return false;
    }

    public static boolean hasSpecialCharacter(
            String password) {

        if (password == null) {
            return false;
        }

        for (char c : password.toCharArray()) {
            if (SPECIAL_CHARACTERS.indexOf(c) >= 0) {
                return true;
            }
        }

        return false;
    }

    public static boolean isValidPassword(
            String password) {

        return password != null
                && password.length() >= 8
                && password.length() <= 4096
                && hasUppercase(password)
                && hasLowercase(password)
                && hasNumber(password)
                && hasSpecialCharacter(password);
    }

    public static boolean passwordsMatch(
            String password,
            String confirmPassword) {

        return isNotBlank(password)
                && password.equals(confirmPassword);
    }

    public static boolean isValidPhoneNumber(
            String phoneNumber) {

        if (!isNotBlank(phoneNumber)) {
            return false;
        }

        String normalized = phoneNumber.trim()
                .replace(" ", "")
                .replace("-", "");

        return normalized.matches("\\+?[0-9]{7,15}");
    }

    public static boolean isValidRegistrationNumber(
            String registrationNumber) {

        if (!isNotBlank(registrationNumber)) {
            return false;
        }

        String normalized = registrationNumber.trim();

        return normalized.length() >= 2
                && normalized.length() <= 20
                && normalized.matches("[A-Za-z0-9 -]+")
                && normalized.matches(".*[A-Za-z0-9].*");
    }

    public static boolean isValidVehicleYear(Long year) {

        int currentYear = Calendar.getInstance()
                .get(Calendar.YEAR);

        return year != null
                && year >= 1900
                && year <= currentYear + 1;
    }

    public static boolean isValidRating(Long rating) {

        return rating != null
                && rating >= 1
                && rating <= 5;
    }

    public static boolean isValidPrice(Long price) {

        return price != null && price >= 0;
    }

    public static boolean isValidDuration(Long minutes) {

        return minutes != null && minutes > 0;
    }

    public static boolean isValidDocumentId(String id) {

        return isNotBlank(id)
                && id.equals(id.trim())
                && !id.contains("/")
                && !".".equals(id)
                && !"..".equals(id);
    }
}
