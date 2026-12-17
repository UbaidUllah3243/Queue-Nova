
package com.ubaid.queuepilot.models;

import com.google.firebase.Timestamp;
import com.ubaid.queuepilot.domain.BusinessClock;
import com.ubaid.queuepilot.domain.Decisions;

@com.google.firebase.firestore.IgnoreExtraProperties
public class TokenModel {

    private String tokenId;
    private String tokenNumber;
    private Long sequenceNumber;
    private String userId;
    private String vehicleId;
    private String vehicleLabel;
    private String organizationId;
    private String serviceId;
    private String queueId;
    private String counterId;
    private String appointmentId;
    private String source;
    private String status;
    private Timestamp createdAt;
    private Timestamp calledAt;
    private Timestamp serviceStartedAt;
    private Timestamp completedAt;
    private Timestamp cancelledAt;

    // Required by Firestore
    public TokenModel() {
    }

    public TokenModel(
            String tokenId,
            String tokenNumber,
            Long sequenceNumber,
            String userId,
            String vehicleId,
            String vehicleLabel,
            String organizationId,
            String serviceId,
            String queueId,
            String counterId,
            String appointmentId,
            String source,
            String status,
            Timestamp createdAt,
            Timestamp calledAt,
            Timestamp serviceStartedAt,
            Timestamp completedAt,
            Timestamp cancelledAt) {

        this.tokenId = tokenId;
        this.tokenNumber = tokenNumber;
        this.sequenceNumber = sequenceNumber;
        this.userId = userId;
        this.vehicleId = vehicleId;
        this.vehicleLabel = vehicleLabel;
        this.organizationId = organizationId;
        this.serviceId = serviceId;
        this.queueId = queueId;
        this.counterId = counterId;
        this.appointmentId = appointmentId;
        this.source = source;
        this.status = status;
        this.createdAt = createdAt;
        this.calledAt = calledAt;
        this.serviceStartedAt = serviceStartedAt;
        this.completedAt = completedAt;
        this.cancelledAt = cancelledAt;
    }

    public String getTokenId() {
        return tokenId;
    }

    public void setTokenId(String tokenId) {
        this.tokenId = tokenId;
    }

    public String getTokenNumber() {
        return tokenNumber;
    }

    public void setTokenNumber(String tokenNumber) {
        this.tokenNumber = tokenNumber;
    }

    public Long getSequenceNumber() {
        return sequenceNumber;
    }

    public void setSequenceNumber(Long sequenceNumber) {
        this.sequenceNumber = sequenceNumber;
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

    public String getQueueId() {
        return queueId;
    }

    public void setQueueId(String queueId) {
        this.queueId = queueId;
    }

    public String getCounterId() {
        return counterId;
    }

    public void setCounterId(String counterId) {
        this.counterId = counterId;
    }

    public String getAppointmentId() {
        return appointmentId;
    }

    public void setAppointmentId(String appointmentId) {
        this.appointmentId = appointmentId;
    }

    public String getSource() {
        return source;
    }

    public void setSource(String source) {
        this.source = source;
    }

    @com.google.firebase.firestore.Exclude
    public String getStoredStatus() { return status; }

    public String getStatus() { return effectiveAt(BusinessClock.PILOT.now()); }

    public String effectiveAt(long now) {
        long end = expiryBoundary != null ? expiryBoundary.toDate().getTime()
                : createdAt == null ? 0 : BusinessClock.PILOT.midnight(createdAt.toDate().getTime(), 1);
        return Decisions.token(status, arrivedAt != null, end, now);
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public Timestamp getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Timestamp createdAt) {
        this.createdAt = createdAt;
    }

    public Timestamp getCalledAt() {
        return calledAt;
    }

    public void setCalledAt(Timestamp calledAt) {
        this.calledAt = calledAt;
    }

    public Timestamp getServiceStartedAt() {
        return serviceStartedAt;
    }

    public void setServiceStartedAt(
            Timestamp serviceStartedAt) {

        this.serviceStartedAt = serviceStartedAt;
    }

    public Timestamp getCompletedAt() {
        return completedAt;
    }

    public void setCompletedAt(Timestamp completedAt) {
        this.completedAt = completedAt;
    }

    public Timestamp getCancelledAt() {
        return cancelledAt;
    }

    public void setCancelledAt(Timestamp cancelledAt) {
        this.cancelledAt = cancelledAt;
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

    private Timestamp arrivedAt;
    public Timestamp getArrivedAt() { return arrivedAt; }
    public void setArrivedAt(Timestamp value) { arrivedAt = value; }

    private Timestamp expiryBoundary;
    public Timestamp getExpiryBoundary() { return expiryBoundary; }
    public void setExpiryBoundary(Timestamp value) { expiryBoundary = value; }

    private Timestamp noShowAt;
    public Timestamp getNoShowAt() { return noShowAt; }
    public void setNoShowAt(Timestamp value) { noShowAt = value; }

    private String assignedStaffId;
    public String getAssignedStaffId() { return assignedStaffId; }
    public void setAssignedStaffId(String value) { assignedStaffId = value; }

    private String vehicleType;
    public String getVehicleType() { return vehicleType; }
    public void setVehicleType(String value) { vehicleType = value; }

    private String issueDay;
    public String getIssueDay() { return issueDay; }
    public void setIssueDay(String value) { issueDay = value; }

    private String serviceNotes;
    public String getServiceNotes() { return serviceNotes; }
    public void setServiceNotes(String value) { serviceNotes = value; }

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
