
package com.ubaid.queuepilot.models;

import com.google.firebase.Timestamp;

@com.google.firebase.firestore.IgnoreExtraProperties
public class QueueModel {

    private String queueId;
    private String organizationId;
    private String serviceId;
    private String serviceDate;
    private String status;
    private Long lastIssuedNumber;
    private Long currentServingNumber;
    private Long waitingCount;
    private Long completedCount;
    private Double averageWaitMinutes;
    private Timestamp openedAt;
    private Timestamp closedAt;
    private Timestamp updatedAt;

    // Required by Firestore
    public QueueModel() {
    }

    public QueueModel(
            String queueId,
            String organizationId,
            String serviceId,
            String serviceDate,
            String status,
            Long lastIssuedNumber,
            Long currentServingNumber,
            Long waitingCount,
            Long completedCount,
            Double averageWaitMinutes,
            Timestamp openedAt,
            Timestamp closedAt,
            Timestamp updatedAt) {

        this.queueId = queueId;
        this.organizationId = organizationId;
        this.serviceId = serviceId;
        this.serviceDate = serviceDate;
        this.status = status;
        this.lastIssuedNumber = lastIssuedNumber;
        this.currentServingNumber = currentServingNumber;
        this.waitingCount = waitingCount;
        this.completedCount = completedCount;
        this.averageWaitMinutes = averageWaitMinutes;
        this.openedAt = openedAt;
        this.closedAt = closedAt;
        this.updatedAt = updatedAt;
    }

    public String getQueueId() {
        return queueId;
    }

    public void setQueueId(String queueId) {
        this.queueId = queueId;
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

    public String getServiceDate() {
        return serviceDate;
    }

    public void setServiceDate(String serviceDate) {
        this.serviceDate = serviceDate;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public Long getLastIssuedNumber() {
        return lastIssuedNumber;
    }

    public void setLastIssuedNumber(Long lastIssuedNumber) {
        this.lastIssuedNumber = lastIssuedNumber;
    }

    public Long getCurrentServingNumber() {
        return currentServingNumber;
    }

    public void setCurrentServingNumber(
            Long currentServingNumber) {

        this.currentServingNumber = currentServingNumber;
    }

    public Long getWaitingCount() {
        return waitingCount;
    }

    public void setWaitingCount(Long waitingCount) {
        this.waitingCount = waitingCount;
    }

    public Long getCompletedCount() {
        return completedCount;
    }

    public void setCompletedCount(Long completedCount) {
        this.completedCount = completedCount;
    }

    public Double getAverageWaitMinutes() {
        return averageWaitMinutes;
    }

    public void setAverageWaitMinutes(
            Double averageWaitMinutes) {

        this.averageWaitMinutes = averageWaitMinutes;
    }

    public Timestamp getOpenedAt() {
        return openedAt;
    }

    public void setOpenedAt(Timestamp openedAt) {
        this.openedAt = openedAt;
    }

    public Timestamp getClosedAt() {
        return closedAt;
    }

    public void setClosedAt(Timestamp closedAt) {
        this.closedAt = closedAt;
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

    private Long activeBayCount;
    public Long getActiveBayCount() { return activeBayCount; }
    public void setActiveBayCount(Long value) { activeBayCount = value; }

    private Timestamp expiryBoundary;
    public Timestamp getExpiryBoundary() { return expiryBoundary; }
    public void setExpiryBoundary(Timestamp value) { expiryBoundary = value; }
}
