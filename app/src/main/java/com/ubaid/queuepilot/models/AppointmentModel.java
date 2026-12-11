
package com.ubaid.queuepilot.models;

import com.google.firebase.Timestamp;

public class AppointmentModel {

    private String appointmentId;
    private String userId;
    private String vehicleId;
    private String vehicleLabel;
    private String organizationId;
    private String serviceId;
    private String slotId;
    private String counterId;
    private Timestamp startTime;
    private Timestamp endTime;
    private String status;
    private String notes;
    private Timestamp createdAt;
    private Timestamp updatedAt;

    // Required by Firestore
    public AppointmentModel() {
    }

    public AppointmentModel(
            String appointmentId,
            String userId,
            String vehicleId,
            String vehicleLabel,
            String organizationId,
            String serviceId,
            String slotId,
            String counterId,
            Timestamp startTime,
            Timestamp endTime,
            String status,
            String notes,
            Timestamp createdAt,
            Timestamp updatedAt) {

        this.appointmentId = appointmentId;
        this.userId = userId;
        this.vehicleId = vehicleId;
        this.vehicleLabel = vehicleLabel;
        this.organizationId = organizationId;
        this.serviceId = serviceId;
        this.slotId = slotId;
        this.counterId = counterId;
        this.startTime = startTime;
        this.endTime = endTime;
        this.status = status;
        this.notes = notes;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
    }

    public String getAppointmentId() {
        return appointmentId;
    }

    public void setAppointmentId(String appointmentId) {
        this.appointmentId = appointmentId;
    }

    public String getUserId() {
        return userId;
    }

    public void setUserId(String userId) {
        this.userId = userId;
    }

    public String getVehicleId() {
        return vehicleId;
    }

    public void setVehicleId(String vehicleId) {
        this.vehicleId = vehicleId;
    }

    public String getVehicleLabel() {
        return vehicleLabel;
    }

    public void setVehicleLabel(String vehicleLabel) {
        this.vehicleLabel = vehicleLabel;
    }

    public String getOrganizationId() {
        return organizationId;
    }

    public void setOrganizationId(String organizationId) {
        this.organizationId = organizationId;
    }

    public String getServiceId() {
        return serviceId;
    }

    public void setServiceId(String serviceId) {
        this.serviceId = serviceId;
    }

    public String getSlotId() {
        return slotId;
    }

    public void setSlotId(String slotId) {
        this.slotId = slotId;
    }

    public String getCounterId() {
        return counterId;
    }

    public void setCounterId(String counterId) {
        this.counterId = counterId;
    }

    public Timestamp getStartTime() {
        return startTime;
    }

    public void setStartTime(Timestamp startTime) {
        this.startTime = startTime;
    }

    public Timestamp getEndTime() {
        return endTime;
    }

    public void setEndTime(Timestamp endTime) {
        this.endTime = endTime;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public String getNotes() {
        return notes;
    }

    public void setNotes(String notes) {
        this.notes = notes;
    }

    public Timestamp getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Timestamp createdAt) {
        this.createdAt = createdAt;
    }

    public Timestamp getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(Timestamp updatedAt) {
        this.updatedAt = updatedAt;
    }
}
