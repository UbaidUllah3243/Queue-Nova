
package com.ubaid.queuepilot.models;

import com.google.firebase.Timestamp;

import java.util.List;

@com.google.firebase.firestore.IgnoreExtraProperties
public class ServiceModel {

    private String serviceId;
    private String organizationId;
    private String name;
    private String description;
    private String category;
    private Long estimatedDurationMinutes;
    private Long priceMinorUnits;
    private String currencyCode;
    private List<String> supportedVehicleTypes;
    private Long maximumDailyTokens;
    private Boolean supportsAppointments;
    private Boolean supportsWalkIns;
    private Boolean isActive;
    private Timestamp createdAt;
    private Timestamp updatedAt;

    // Required by Firestore
    public ServiceModel() {
    }

    public ServiceModel(
            String serviceId,
            String organizationId,
            String name,
            String description,
            String category,
            Long estimatedDurationMinutes,
            Long priceMinorUnits,
            String currencyCode,
            List<String> supportedVehicleTypes,
            Long maximumDailyTokens,
            Boolean supportsAppointments,
            Boolean supportsWalkIns,
            Boolean isActive,
            Timestamp createdAt,
            Timestamp updatedAt) {

        this.serviceId = serviceId;
        this.organizationId = organizationId;
        this.name = name;
        this.description = description;
        this.category = category;
        this.estimatedDurationMinutes = estimatedDurationMinutes;
        this.priceMinorUnits = priceMinorUnits;
        this.currencyCode = currencyCode;
        this.supportedVehicleTypes = supportedVehicleTypes;
        this.maximumDailyTokens = maximumDailyTokens;
        this.supportsAppointments = supportsAppointments;
        this.supportsWalkIns = supportsWalkIns;
        this.isActive = isActive;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
    }

    public String getServiceId() {
        return serviceId;
    }

    public void setServiceId(String serviceId) {
        this.serviceId = serviceId;
    }

    public String getOrganizationId() {
        return organizationId;
    }

    public void setOrganizationId(String organizationId) {
        this.organizationId = organizationId;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public String getCategory() {
        return category;
    }

    public void setCategory(String category) {
        this.category = category;
    }

    public Long getEstimatedDurationMinutes() {
        return estimatedDurationMinutes;
    }

    public void setEstimatedDurationMinutes(
            Long estimatedDurationMinutes) {

        this.estimatedDurationMinutes =
                estimatedDurationMinutes;
    }

    public Long getPriceMinorUnits() {
        return priceMinorUnits;
    }

    public void setPriceMinorUnits(Long priceMinorUnits) {
        this.priceMinorUnits = priceMinorUnits;
    }

    public String getCurrencyCode() {
        return currencyCode;
    }

    public void setCurrencyCode(String currencyCode) {
        this.currencyCode = currencyCode;
    }

    public List<String> getSupportedVehicleTypes() {
        return supportedVehicleTypes;
    }

    public void setSupportedVehicleTypes(
            List<String> supportedVehicleTypes) {

        this.supportedVehicleTypes =
                supportedVehicleTypes;
    }

    public Long getMaximumDailyTokens() {
        return maximumDailyTokens;
    }

    public void setMaximumDailyTokens(
            Long maximumDailyTokens) {

        this.maximumDailyTokens = maximumDailyTokens;
    }

    public Boolean getSupportsAppointments() {
        return supportsAppointments;
    }

    public void setSupportsAppointments(
            Boolean supportsAppointments) {

        this.supportsAppointments =
                supportsAppointments;
    }

    public Boolean getSupportsWalkIns() {
        return supportsWalkIns;
    }

    public void setSupportsWalkIns(
            Boolean supportsWalkIns) {

        this.supportsWalkIns = supportsWalkIns;
    }

    public Boolean getIsActive() {
        return isActive;
    }

    public void setIsActive(Boolean isActive) {
        this.isActive = isActive;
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
}
