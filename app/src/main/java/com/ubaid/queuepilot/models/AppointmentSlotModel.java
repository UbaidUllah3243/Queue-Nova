
package com.ubaid.queuepilot.models;

import com.google.firebase.Timestamp;

@com.google.firebase.firestore.IgnoreExtraProperties
public class AppointmentSlotModel {

    private String slotId;
    private String organizationId;
    private String serviceId;
    private String counterId;
    private Timestamp startTime;
    private Timestamp endTime;
    private String status;
    private String appointmentId;
    private Timestamp createdAt;

    // Required by Firestore
    public AppointmentSlotModel() {
    }

    public AppointmentSlotModel(
            String slotId,
            String organizationId,
            String serviceId,
            String counterId,
            Timestamp startTime,
            Timestamp endTime,
            String status,
            String appointmentId,
            Timestamp createdAt) {

        this.slotId = slotId;
        this.organizationId = organizationId;
        this.serviceId = serviceId;
        this.counterId = counterId;
        this.startTime = startTime;
        this.endTime = endTime;
        this.status = status;
        this.appointmentId = appointmentId;
        this.createdAt = createdAt;
    }

    public String getSlotId() {
        return slotId;
    }

    public void setSlotId(String slotId) {
        this.slotId = slotId;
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

    public String getAppointmentId() {
        return appointmentId;
    }

    public void setAppointmentId(String appointmentId) {
        this.appointmentId = appointmentId;
    }

    public Timestamp getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Timestamp createdAt) {
        this.createdAt = createdAt;
    }

    private Long revision;
    public Long getRevision() { return revision; }
    public void setRevision(Long value) { revision = value; }

    private Long schemaVersion;
    public Long getSchemaVersion() { return schemaVersion; }
    public void setSchemaVersion(Long value) { schemaVersion = value; }

    private com.google.firebase.Timestamp updatedAt;
    public com.google.firebase.Timestamp getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(com.google.firebase.Timestamp value) { updatedAt = value; }

    private Long offerRevision;
    public Long getOfferRevision() { return offerRevision; }
    public void setOfferRevision(Long value) { offerRevision = value; }
}
