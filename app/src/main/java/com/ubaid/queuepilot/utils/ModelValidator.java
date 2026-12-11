
package com.ubaid.queuepilot.utils;

import com.ubaid.queuepilot.constants.AppointmentStatus;
import com.ubaid.queuepilot.constants.AutomotiveConstants;
import com.ubaid.queuepilot.constants.IndustryTypes;
import com.ubaid.queuepilot.constants.OperationalConstants;
import com.ubaid.queuepilot.constants.UserRoles;

import com.ubaid.queuepilot.models.ActiveTokenLockModel;
import com.ubaid.queuepilot.models.AppointmentModel;
import com.ubaid.queuepilot.models.AppointmentSlotModel;
import com.ubaid.queuepilot.models.FeedbackModel;
import com.ubaid.queuepilot.models.MembershipModel;
import com.ubaid.queuepilot.models.OrganizationModel;
import com.ubaid.queuepilot.models.ServiceModel;
import com.ubaid.queuepilot.models.UserModel;
import com.ubaid.queuepilot.models.VehicleModel;

public final class ModelValidator {

    private ModelValidator() {
    }

    public static boolean isValidUser(UserModel user) {

        return user != null
                && InputValidator.isValidDocumentId(
                user.getUid())
                && InputValidator.isValidFullName(
                user.getFullName())
                && InputValidator.isValidEmail(
                user.getEmail())
                && UserRoles.isValid(user.getRole())
                && OperationalConstants.AccountStatus
                .isValid(user.getAccountStatus())
                && (user.getPhoneNumber() == null
                || user.getPhoneNumber().isEmpty()
                || InputValidator.isValidPhoneNumber(
                user.getPhoneNumber()));
    }

    public static boolean isValidMembership(
            MembershipModel membership) {

        return membership != null
                && InputValidator.isValidDocumentId(
                membership.getUserId())
                && InputValidator.isValidDocumentId(
                membership.getOrganizationId())
                && UserRoles.isPrivileged(
                membership.getRole())
                && membership.getIsActive() != null
                && membership.getAssignedServiceIds()
                != null;
    }

    public static boolean isValidOrganization(
            OrganizationModel organization) {

        return organization != null
                && InputValidator.isValidDocumentId(
                organization.getOrganizationId())
                && InputValidator.isNotBlank(
                organization.getName())
                && IndustryTypes.isSupported(
                organization.getIndustry())
                && InputValidator.isNotBlank(
                organization.getAddress())
                && InputValidator.isNotBlank(
                organization.getTimeZone())
                && organization.getIsActive() != null;
    }

    public static boolean isValidVehicle(
            VehicleModel vehicle) {

        return vehicle != null
                && InputValidator.isValidDocumentId(
                vehicle.getVehicleId())
                && InputValidator.isValidDocumentId(
                vehicle.getUserId())
                && InputValidator.isNotBlank(
                vehicle.getManufacturer())
                && InputValidator.isNotBlank(
                vehicle.getModel())
                && InputValidator.isValidVehicleYear(
                vehicle.getManufacturingYear())
                && InputValidator.isValidRegistrationNumber(
                vehicle.getRegistrationNumber())
                && AutomotiveConstants.VehicleType
                .isValid(vehicle.getVehicleType())
                && AutomotiveConstants.FuelType
                .isValid(vehicle.getFuelType())
                && vehicle.getIsActive() != null;
    }

    public static boolean isValidService(
            ServiceModel service) {

        if (service == null
                || !InputValidator.isValidDocumentId(
                service.getServiceId())
                || !InputValidator.isValidDocumentId(
                service.getOrganizationId())
                || !InputValidator.isNotBlank(
                service.getName())
                || !InputValidator.isValidDuration(
                service.getEstimatedDurationMinutes())
                || !InputValidator.isValidPrice(
                service.getPriceMinorUnits())
                || service.getCurrencyCode() == null
                || !service.getCurrencyCode()
                .matches("[A-Z]{3}")
                || service.getMaximumDailyTokens() == null
                || service.getMaximumDailyTokens() <= 0
                || service.getSupportsAppointments() == null
                || service.getSupportsWalkIns() == null
                || service.getIsActive() == null
                || service.getSupportedVehicleTypes() == null
                || service.getSupportedVehicleTypes().isEmpty()) {

            return false;
        }

        for (String type :
                service.getSupportedVehicleTypes()) {

            if (!AutomotiveConstants.VehicleType
                    .isValid(type)) {

                return false;
            }
        }

        return true;
    }

    public static boolean isValidAppointment(
            AppointmentModel appointment) {

        return appointment != null
                && InputValidator.isValidDocumentId(
                appointment.getAppointmentId())
                && InputValidator.isValidDocumentId(
                appointment.getUserId())
                && InputValidator.isValidDocumentId(
                appointment.getVehicleId())
                && InputValidator.isValidDocumentId(
                appointment.getOrganizationId())
                && InputValidator.isValidDocumentId(
                appointment.getServiceId())
                && InputValidator.isValidDocumentId(
                appointment.getSlotId())
                && InputValidator.isValidDocumentId(
                appointment.getCounterId())
                && appointment.getStartTime() != null
                && appointment.getEndTime() != null
                && appointment.getStartTime().compareTo(
                appointment.getEndTime()) < 0
                && AppointmentStatus.isValid(
                appointment.getStatus());
    }

    public static boolean isValidAppointmentSlot(
            AppointmentSlotModel slot) {

        if (slot == null
                || !InputValidator.isValidDocumentId(
                slot.getSlotId())
                || !InputValidator.isValidDocumentId(
                slot.getOrganizationId())
                || !InputValidator.isValidDocumentId(
                slot.getServiceId())
                || !InputValidator.isValidDocumentId(
                slot.getCounterId())
                || slot.getStartTime() == null
                || slot.getEndTime() == null
                || slot.getStartTime().compareTo(
                slot.getEndTime()) >= 0
                || !OperationalConstants.SlotStatus
                .isValid(slot.getStatus())) {

            return false;
        }

        if (OperationalConstants.SlotStatus.RESERVED
                .equals(slot.getStatus())) {

            return InputValidator.isValidDocumentId(
                    slot.getAppointmentId());
        }

        return slot.getAppointmentId() == null;
    }

    public static boolean isValidFeedback(
            FeedbackModel feedback) {

        return feedback != null
                && InputValidator.isValidDocumentId(
                feedback.getFeedbackId())
                && InputValidator.isValidDocumentId(
                feedback.getUserId())
                && InputValidator.isValidDocumentId(
                feedback.getOrganizationId())
                && InputValidator.isValidDocumentId(
                feedback.getServiceId())
                && InputValidator.isValidDocumentId(
                feedback.getReferenceId())
                && InputValidator.isValidRating(
                feedback.getRating())
                && (feedback.getComment() == null
                || feedback.getComment().length() <= 500);
    }

    public static boolean isValidActiveTokenLock(
            ActiveTokenLockModel lock) {

        return lock != null
                && InputValidator.isValidDocumentId(
                lock.getUserId())
                && InputValidator.isValidDocumentId(
                lock.getTokenId())
                && InputValidator.isValidDocumentId(
                lock.getVehicleId());
    }
}
