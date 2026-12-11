
package com.ubaid.queuepilot;

import com.ubaid.queuepilot.constants.*;
import com.ubaid.queuepilot.models.*;
import com.ubaid.queuepilot.utils.ModelValidator;

import org.junit.Test;

import java.util.Arrays;

import static org.junit.Assert.*;

public class ModelValidatorTest {

    private VehicleModel createValidVehicle() {

        VehicleModel vehicle = new VehicleModel();

        vehicle.setVehicleId("vehicle_001");
        vehicle.setUserId("customer_001");
        vehicle.setManufacturer("Toyota");
        vehicle.setModel("Corolla");
        vehicle.setManufacturingYear(2022L);
        vehicle.setRegistrationNumber("ABC-123");
        vehicle.setVehicleType(
                AutomotiveConstants.VehicleType.CAR);
        vehicle.setFuelType(
                AutomotiveConstants.FuelType.PETROL);
        vehicle.setColor("White");
        vehicle.setIsActive(true);

        return vehicle;
    }

    private ServiceModel createValidService() {

        ServiceModel service = new ServiceModel();

        service.setServiceId("service_001");
        service.setOrganizationId("organization_001");
        service.setName("Oil Change");
        service.setEstimatedDurationMinutes(30L);
        service.setPriceMinorUnits(250000L);
        service.setCurrencyCode("PKR");
        service.setMaximumDailyTokens(50L);
        service.setSupportsAppointments(true);
        service.setSupportsWalkIns(true);
        service.setIsActive(true);

        service.setSupportedVehicleTypes(
                Arrays.asList(
                        AutomotiveConstants.VehicleType.CAR,
                        AutomotiveConstants.VehicleType.SUV
                )
        );

        return service;
    }

    @Test
    public void validUserIsAccepted() {

        UserModel user = new UserModel();

        user.setUid("customer_001");
        user.setFullName("Example Customer");
        user.setEmail("customer@example.com");
        user.setRole(UserRoles.CUSTOMER);
        user.setAccountStatus(
                OperationalConstants.AccountStatus.ACTIVE);

        assertTrue(ModelValidator.isValidUser(user));
    }

    @Test
    public void invalidUserRoleIsRejected() {

        UserModel user = new UserModel();

        user.setUid("customer_001");
        user.setFullName("Example Customer");
        user.setEmail("customer@example.com");
        user.setRole("UNKNOWN");
        user.setAccountStatus(
                OperationalConstants.AccountStatus.ACTIVE);

        assertFalse(ModelValidator.isValidUser(user));
    }

    @Test
    public void validVehicleIsAccepted() {

        assertTrue(ModelValidator.isValidVehicle(
                createValidVehicle()));
    }

    @Test
    public void vehicleWithoutOwnerIsRejected() {

        VehicleModel vehicle = createValidVehicle();
        vehicle.setUserId(null);

        assertFalse(ModelValidator.isValidVehicle(vehicle));
    }

    @Test
    public void invalidVehicleTypeIsRejected() {

        VehicleModel vehicle = createValidVehicle();
        vehicle.setVehicleType("UNKNOWN");

        assertFalse(ModelValidator.isValidVehicle(vehicle));
    }

    @Test
    public void invalidVehicleYearIsRejected() {

        VehicleModel vehicle = createValidVehicle();
        vehicle.setManufacturingYear(3000L);

        assertFalse(ModelValidator.isValidVehicle(vehicle));
    }

    @Test
    public void validServiceIsAccepted() {

        assertTrue(ModelValidator.isValidService(
                createValidService()));
    }

    @Test
    public void negativeServicePriceIsRejected() {

        ServiceModel service = createValidService();
        service.setPriceMinorUnits(-100L);

        assertFalse(ModelValidator.isValidService(service));
    }

    @Test
    public void invalidServiceDurationIsRejected() {

        ServiceModel service = createValidService();
        service.setEstimatedDurationMinutes(0L);

        assertFalse(ModelValidator.isValidService(service));
    }

    @Test
    public void invalidSupportedVehicleIsRejected() {

        ServiceModel service = createValidService();

        service.setSupportedVehicleTypes(
                Arrays.asList("UNKNOWN"));

        assertFalse(ModelValidator.isValidService(service));
    }

    @Test
    public void invalidFeedbackRatingIsRejected() {

        FeedbackModel feedback = new FeedbackModel();

        feedback.setFeedbackId("feedback_001");
        feedback.setUserId("customer_001");
        feedback.setOrganizationId("organization_001");
        feedback.setServiceId("service_001");
        feedback.setReferenceId("token_001");
        feedback.setRating(6L);

        assertFalse(ModelValidator.isValidFeedback(feedback));

        feedback.setRating(5L);

        assertTrue(ModelValidator.isValidFeedback(feedback));
    }

    @Test
    public void validActiveTokenLockIsAccepted() {

        ActiveTokenLockModel lock =
                new ActiveTokenLockModel();

        lock.setUserId("customer_001");
        lock.setTokenId("token_001");
        lock.setVehicleId("vehicle_001");

        assertTrue(
                ModelValidator.isValidActiveTokenLock(lock));
    }

    @Test
    public void emptyModelsAreRejected() {

        assertFalse(ModelValidator.isValidUser(
                new UserModel()));

        assertFalse(ModelValidator.isValidVehicle(
                new VehicleModel()));

        assertFalse(ModelValidator.isValidService(
                new ServiceModel()));

        assertFalse(ModelValidator.isValidAppointment(
                new AppointmentModel()));

        assertFalse(ModelValidator.isValidAppointmentSlot(
                new AppointmentSlotModel()));
    }

    @Test
    public void allModelsHavePublicEmptyConstructors()
            throws Exception {

        Class<?>[] modelClasses = {
                UserModel.class,
                MembershipModel.class,
                OrganizationModel.class,
                ServiceModel.class,
                VehicleModel.class,
                QueueModel.class,
                TokenModel.class,
                AppointmentModel.class,
                AppointmentSlotModel.class,
                CounterModel.class,
                ServiceRecordModel.class,
                NotificationModel.class,
                FeedbackModel.class,
                AuditLogModel.class,
                ActiveTokenLockModel.class
        };

        for (Class<?> modelClass : modelClasses) {

            assertNotNull(
                    modelClass.getConstructor()
                            .newInstance());
        }
    }
}
