
package com.ubaid.queuepilot.models;

import com.google.firebase.Timestamp;

import java.util.List;

@com.google.firebase.firestore.IgnoreExtraProperties
public class CounterModel {

    private String counterId;
    private String organizationId;
    private String serviceId;
    private String counterName;
    private String counterType;
    private List<String> supportedVehicleTypes;
    private String assignedStaffId;
    private String currentTokenId;
    private String status;
    private Boolean isActive;
    private Timestamp updatedAt;

    // Required by Firestore
    public CounterModel() {
    }

    public CounterModel(
            String counterId,
            String organizationId,
            String serviceId,
            String counterName,
            String counterType,
            List<String> supportedVehicleTypes,
            String assignedStaffId,
            String currentTokenId,
            String status,
            Boolean isActive,
            Timestamp updatedAt) {

        this.counterId = counterId;
        this.organizationId = organizationId;
        this.serviceId = serviceId;
        this.counterName = counterName;
        this.counterType = counterType;
        this.supportedVehicleTypes = supportedVehicleTypes;
        this.assignedStaffId = assignedStaffId;
        this.currentTokenId = currentTokenId;
        this.status = status;
        this.isActive = isActive;
        this.updatedAt = updatedAt;
    }

    public String getCounterId() {
        return counterId;
    }

    public void setCounterId(String counterId) {
        this.counterId = counterId;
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

    public String getCounterName() {
        return counterName;
    }

    public void setCounterName(String counterName) {
        this.counterName = counterName;
    }

    public String getCounterType() {
        return counterType;
    }

    public void setCounterType(String counterType) {
        this.counterType = counterType;
    }

    public List<String> getSupportedVehicleTypes() {
        return supportedVehicleTypes;
    }

    public void setSupportedVehicleTypes(
            List<String> supportedVehicleTypes) {

        this.supportedVehicleTypes =
                supportedVehicleTypes;
    }

    public String getAssignedStaffId() {
        return assignedStaffId;
    }

    public void setAssignedStaffId(
            String assignedStaffId) {

        this.assignedStaffId = assignedStaffId;
    }

    public String getCurrentTokenId() {
        return currentTokenId;
    }

    public void setCurrentTokenId(String currentTokenId) {
        this.currentTokenId = currentTokenId;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public Boolean getIsActive() {
        return isActive;
    }

    public void setIsActive(Boolean isActive) {
        this.isActive = isActive;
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

    private java.util.Map<String,Object> occupancy;
    public java.util.Map<String,Object> getOccupancy() { return occupancy; }
    public void setOccupancy(java.util.Map<String,Object> value) { occupancy = value; }
}
