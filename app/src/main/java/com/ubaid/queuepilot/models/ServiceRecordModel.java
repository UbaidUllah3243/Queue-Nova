
package com.ubaid.queuepilot.models;

import com.google.firebase.Timestamp;

@com.google.firebase.firestore.IgnoreExtraProperties
public class ServiceRecordModel {

    private String recordId;
    private String userId;
    private String vehicleId;
    private String organizationId;
    private String serviceId;
    private String tokenId;
    private String appointmentId;
    private String staffId;
    private String counterId;
    private String serviceName;
    private String serviceNotes;
    private Long odometerKm;
    private Timestamp startedAt;
    private Timestamp completedAt;
    private Timestamp createdAt;

    // Required by Firestore
    public ServiceRecordModel() {
    }

    public ServiceRecordModel(
            String recordId,
            String userId,
            String vehicleId,
            String organizationId,
            String serviceId,
            String tokenId,
            String appointmentId,
            String staffId,
            String counterId,
            String serviceName,
            String serviceNotes,
            Long odometerKm,
            Timestamp startedAt,
            Timestamp completedAt,
            Timestamp createdAt) {

        this.recordId = recordId;
        this.userId = userId;
        this.vehicleId = vehicleId;
        this.organizationId = organizationId;
        this.serviceId = serviceId;
        this.tokenId = tokenId;
        this.appointmentId = appointmentId;
        this.staffId = staffId;
        this.counterId = counterId;
        this.serviceName = serviceName;
        this.serviceNotes = serviceNotes;
        this.odometerKm = odometerKm;
        this.startedAt = startedAt;
        this.completedAt = completedAt;
        this.createdAt = createdAt;
    }

    public String getRecordId() {
        return recordId;
    }

    public void setRecordId(String recordId) {
        this.recordId = recordId;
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

    public String getTokenId() {
        return tokenId;
    }

    public void setTokenId(String tokenId) {
        this.tokenId = tokenId;
    }

    public String getAppointmentId() {
        return appointmentId;
    }

    public void setAppointmentId(String appointmentId) {
        this.appointmentId = appointmentId;
    }

    public String getStaffId() {
        return staffId;
    }

    public void setStaffId(String staffId) {
        this.staffId = staffId;
    }

    public String getCounterId() {
        return counterId;
    }

    public void setCounterId(String counterId) {
        this.counterId = counterId;
    }

    public String getServiceName() {
        return serviceName;
    }

    public void setServiceName(String serviceName) {
        this.serviceName = serviceName;
    }

    public String getServiceNotes() {
        return serviceNotes;
    }

    public void setServiceNotes(String serviceNotes) {
        this.serviceNotes = serviceNotes;
    }

    public Long getOdometerKm() {
        return odometerKm;
    }

    public void setOdometerKm(Long odometerKm) {
        this.odometerKm = odometerKm;
    }

    public Timestamp getStartedAt() {
        return startedAt;
    }

    public void setStartedAt(Timestamp startedAt) {
        this.startedAt = startedAt;
    }

    public Timestamp getCompletedAt() {
        return completedAt;
    }

    public void setCompletedAt(Timestamp completedAt) {
        this.completedAt = completedAt;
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

    private Timestamp checkedInAt;
    public Timestamp getCheckedInAt() { return checkedInAt; }
    public void setCheckedInAt(Timestamp value) { checkedInAt = value; }

    private java.util.Map<String,Object> snapshot;
    public java.util.Map<String,Object> getSnapshot() { return snapshot; }
    public void setSnapshot(java.util.Map<String,Object> value) { snapshot = value; }
}
