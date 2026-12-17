
package com.ubaid.queuepilot.models;

import com.google.firebase.Timestamp;
import com.ubaid.queuepilot.domain.BusinessClock;
import com.ubaid.queuepilot.domain.Decisions;

@com.google.firebase.firestore.IgnoreExtraProperties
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

    @com.google.firebase.firestore.Exclude
    public String getStoredStatus() { return status; }

    public String getStatus() { return effectiveAt(BusinessClock.PILOT.now()); }

    public String effectiveAt(long now) {
        return Decisions.visit(status, startTime == null ? 0 : startTime.toDate().getTime(), now);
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

    private Long revision;
    public Long getRevision() { return revision; }
    public void setRevision(Long value) { revision = value; }

    private Long schemaVersion;
    public Long getSchemaVersion() { return schemaVersion; }
    public void setSchemaVersion(Long value) { schemaVersion = value; }

    private Timestamp checkedInAt;
    public Timestamp getCheckedInAt() { return checkedInAt; }
    public void setCheckedInAt(Timestamp value) { checkedInAt = value; }

    private Timestamp cancelledAt;
    public Timestamp getCancelledAt() { return cancelledAt; }
    public void setCancelledAt(Timestamp value) { cancelledAt = value; }

    private Timestamp completedAt;
    public Timestamp getCompletedAt() { return completedAt; }
    public void setCompletedAt(Timestamp value) { completedAt = value; }

    private Timestamp confirmedAt;
    public Timestamp getConfirmedAt() { return confirmedAt; }
    public void setConfirmedAt(Timestamp value) { confirmedAt = value; }

    private Timestamp missedAt;
    public Timestamp getMissedAt() { return missedAt; }
    public void setMissedAt(Timestamp value) { missedAt = value; }

    private String assignedStaffId;
    public String getAssignedStaffId() { return assignedStaffId; }
    public void setAssignedStaffId(String value) { assignedStaffId = value; }

    private String vehicleType;
    public String getVehicleType() { return vehicleType; }
    public void setVehicleType(String value) { vehicleType = value; }

    private Long credentialVersion;
    public Long getCredentialVersion() { return credentialVersion; }
    public void setCredentialVersion(Long value) { credentialVersion = value; }

    private Long policyVersion;
    public Long getPolicyVersion() { return policyVersion; }
    public void setPolicyVersion(Long value) { policyVersion = value; }

    private java.util.Map<String,Object> snapshot;
    public java.util.Map<String,Object> getSnapshot() { return snapshot; }
    public void setSnapshot(java.util.Map<String,Object> value) { snapshot = value; }
}
