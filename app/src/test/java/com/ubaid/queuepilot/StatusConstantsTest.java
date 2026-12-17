
package com.ubaid.queuepilot;

import com.ubaid.queuepilot.constants.*;

import org.junit.Test;

import static org.junit.Assert.*;

public class StatusConstantsTest {

    @Test
    public void validUserRolesAreAccepted() {

        assertTrue(UserRoles.isValid(UserRoles.CUSTOMER));
        assertTrue(UserRoles.isValid(UserRoles.STAFF));
        assertTrue(UserRoles.isValid(UserRoles.ADMIN));

        assertFalse(UserRoles.isValid("UNKNOWN"));
        assertFalse(UserRoles.isValid(null));
    }

    @Test
    public void privilegedRolesAreIdentified() {

        assertTrue(UserRoles.isPrivileged(UserRoles.ADMIN));
        assertTrue(UserRoles.isPrivileged(UserRoles.STAFF));

        assertFalse(
                UserRoles.isPrivileged(UserRoles.CUSTOMER));
    }

    @Test
    public void automotiveIsOnlySupportedIndustry() {

        assertTrue(IndustryTypes.isSupported(
                IndustryTypes.AUTOMOTIVE));

        assertFalse(IndustryTypes.isSupported(
                IndustryTypes.HEALTHCARE));

        assertFalse(IndustryTypes.isSupported(
                IndustryTypes.EDUCATION));
    }

    @Test
    public void onlyOpenQueueAcceptsTokens() {

        assertTrue(QueueStatus.canAcceptTokens(
                QueueStatus.OPEN));

        assertFalse(QueueStatus.canAcceptTokens(
                QueueStatus.PAUSED));

        assertFalse(QueueStatus.canAcceptTokens(
                QueueStatus.CLOSED));
    }

    @Test
    public void normalTokenLifecycleIsValid() {

        assertTrue(TokenStatus.canTransition(
                TokenStatus.WAITING,
                TokenStatus.CALLED));

        assertFalse(TokenStatus.canTransition(
                TokenStatus.CALLED,
                TokenStatus.SERVING));
        assertTrue(com.ubaid.queuepilot.domain.Decisions.tokenTransition(
                TokenStatus.CALLED, TokenStatus.SERVING, true, true));

        assertTrue(TokenStatus.canTransition(
                TokenStatus.SERVING,
                TokenStatus.COMPLETED));
    }

    @Test
    public void invalidTokenTransitionsAreRejected() {

        assertFalse(TokenStatus.canTransition(
                TokenStatus.WAITING,
                TokenStatus.COMPLETED));

        assertFalse(TokenStatus.canTransition(
                TokenStatus.COMPLETED,
                TokenStatus.WAITING));

        assertFalse(TokenStatus.canTransition(
                TokenStatus.CANCELLED,
                TokenStatus.SERVING));
    }

    @Test
    public void terminalTokenStatusesAreIdentified() {

        assertTrue(TokenStatus.isTerminal(
                TokenStatus.COMPLETED));

        assertTrue(TokenStatus.isTerminal(
                TokenStatus.CANCELLED));

        assertTrue(TokenStatus.isTerminal(
                TokenStatus.NO_SHOW));

        assertFalse(TokenStatus.isTerminal(
                TokenStatus.WAITING));
    }

    @Test
    public void tokenCancellationRulesWork() {

        assertTrue(TokenStatus.canTransition(
                TokenStatus.WAITING,
                TokenStatus.CANCELLED));

        assertFalse(TokenStatus.canTransition(
                TokenStatus.SERVING,
                TokenStatus.CANCELLED));
    }

    @Test
    public void normalAppointmentLifecycleIsValid() {

        assertTrue(AppointmentStatus.canTransition(
                AppointmentStatus.CONFIRMED,
                AppointmentStatus.CHECKED_IN));

        assertTrue(AppointmentStatus.canTransition(
                AppointmentStatus.CHECKED_IN,
                AppointmentStatus.COMPLETED));
    }

    @Test
    public void appointmentReschedulingRulesWork() {

        assertTrue(AppointmentStatus.canReschedule(
                AppointmentStatus.CONFIRMED));

        assertFalse(AppointmentStatus.canReschedule(
                AppointmentStatus.COMPLETED));

        assertFalse(AppointmentStatus.canReschedule(
                AppointmentStatus.CHECKED_IN));
    }

    @Test
    public void vehicleTypesAreValidated() {

        assertTrue(AutomotiveConstants.VehicleType.isValid(
                AutomotiveConstants.VehicleType.CAR));

        assertTrue(AutomotiveConstants.VehicleType.isValid(
                AutomotiveConstants.VehicleType.MOTORCYCLE));

        assertFalse(AutomotiveConstants.VehicleType.isValid(
                "UNKNOWN"));
    }

    @Test
    public void operationalStatusesAreValidated() {

        assertTrue(
                OperationalConstants.CounterStatus.isValid(
                        "AVAILABLE"));

        assertTrue(
                OperationalConstants.SlotStatus.isValid(
                        "RESERVED"));

        assertFalse(
                OperationalConstants.CounterStatus.isValid(
                        "UNKNOWN"));
    }
}
