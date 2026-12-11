
package com.ubaid.queuepilot;

import com.ubaid.queuepilot.utils.InputValidator;

import org.junit.Test;

import static org.junit.Assert.*;

public class InputValidatorTest {

    @Test
    public void validNameIsAccepted() {
        assertTrue(InputValidator.isValidFullName(
                "Example Customer"));
    }

    @Test
    public void emptyNameIsRejected() {
        assertFalse(InputValidator.isValidFullName(""));
        assertFalse(InputValidator.isValidFullName(null));
    }

    @Test
    public void validEmailIsAccepted() {
        assertTrue(InputValidator.isValidEmail(
                "customer@example.com"));
    }

    @Test
    public void invalidEmailIsRejected() {
        assertFalse(InputValidator.isValidEmail(
                "invalid-email"));
        assertFalse(InputValidator.isValidEmail(null));
    }

    @Test
    public void strongPasswordIsAccepted() {
        assertTrue(InputValidator.isValidPassword(
                "QueueNova@123"));
    }

    @Test
    public void shortPasswordIsRejected() {
        assertFalse(InputValidator.isValidPassword("Ab1@"));
    }

    @Test
    public void passwordWithoutUppercaseIsRejected() {
        assertFalse(InputValidator.isValidPassword(
                "queuenova@123"));
    }

    @Test
    public void passwordWithoutLowercaseIsRejected() {
        assertFalse(InputValidator.isValidPassword(
                "QUEUENOVA@123"));
    }

    @Test
    public void passwordWithoutNumberIsRejected() {
        assertFalse(InputValidator.isValidPassword(
                "QueueNova@"));
    }

    @Test
    public void passwordWithoutSpecialCharacterIsRejected() {
        assertFalse(InputValidator.isValidPassword(
                "QueueNova123"));
    }

    @Test
    public void passwordsMustMatch() {
        assertTrue(InputValidator.passwordsMatch(
                "QueueNova@123", "QueueNova@123"));

        assertFalse(InputValidator.passwordsMatch(
                "QueueNova@123", "Different@123"));

        assertFalse(InputValidator.passwordsMatch(
                null, null));
    }

    @Test
    public void phoneNumberValidationWorks() {
        assertTrue(InputValidator.isValidPhoneNumber(
                "03001234567"));

        assertTrue(InputValidator.isValidPhoneNumber(
                "+923001234567"));

        assertFalse(InputValidator.isValidPhoneNumber(
                "abc123"));
    }

    @Test
    public void registrationNumberValidationWorks() {
        assertTrue(
                InputValidator.isValidRegistrationNumber(
                        "ABC-123"));

        assertFalse(
                InputValidator.isValidRegistrationNumber(
                        "@@@"));
    }

    @Test
    public void vehicleYearValidationWorks() {
        assertTrue(InputValidator.isValidVehicleYear(
                2022L));

        assertFalse(InputValidator.isValidVehicleYear(
                1800L));

        assertFalse(InputValidator.isValidVehicleYear(
                3000L));
    }

    @Test
    public void ratingValidationWorks() {
        assertTrue(InputValidator.isValidRating(1L));
        assertTrue(InputValidator.isValidRating(5L));
        assertFalse(InputValidator.isValidRating(0L));
        assertFalse(InputValidator.isValidRating(6L));
    }

    @Test
    public void priceValidationWorks() {
        assertTrue(InputValidator.isValidPrice(250000L));
        assertTrue(InputValidator.isValidPrice(0L));
        assertFalse(InputValidator.isValidPrice(-100L));
    }

    @Test
    public void durationValidationWorks() {
        assertTrue(InputValidator.isValidDuration(30L));
        assertFalse(InputValidator.isValidDuration(0L));
        assertFalse(InputValidator.isValidDuration(-30L));
    }

    @Test
    public void documentIdValidationWorks() {
        assertTrue(InputValidator.isValidDocumentId(
                "vehicle_001"));

        assertFalse(InputValidator.isValidDocumentId(
                "vehicles/001"));

        assertFalse(InputValidator.isValidDocumentId(""));
        assertFalse(InputValidator.isValidDocumentId(null));
    }
}
