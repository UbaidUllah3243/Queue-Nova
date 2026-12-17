
package com.ubaid.queuepilot.models;

import com.google.firebase.Timestamp;

@com.google.firebase.firestore.IgnoreExtraProperties
public class OrganizationModel {

    private String organizationId;
    private String name;
    private String industry;
    private String category;
    private String description;
    private String address;
    private String contactNumber;
    private String logoUrl;
    private String timeZone;
    private Boolean isActive;
    private Timestamp createdAt;

    // Required by Firestore
    public OrganizationModel() {
    }

    public OrganizationModel(
            String organizationId,
            String name,
            String industry,
            String category,
            String description,
            String address,
            String contactNumber,
            String logoUrl,
            String timeZone,
            Boolean isActive,
            Timestamp createdAt) {

        this.organizationId = organizationId;
        this.name = name;
        this.industry = industry;
        this.category = category;
        this.description = description;
        this.address = address;
        this.contactNumber = contactNumber;
        this.logoUrl = logoUrl;
        this.timeZone = timeZone;
        this.isActive = isActive;
        this.createdAt = createdAt;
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

    public String getIndustry() {
        return industry;
    }

    public void setIndustry(String industry) {
        this.industry = industry;
    }

    public String getCategory() {
        return category;
    }

    public void setCategory(String category) {
        this.category = category;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public String getAddress() {
        return address;
    }

    public void setAddress(String address) {
        this.address = address;
    }

    public String getContactNumber() {
        return contactNumber;
    }

    public void setContactNumber(String contactNumber) {
        this.contactNumber = contactNumber;
    }

    public String getLogoUrl() {
        return logoUrl;
    }

    public void setLogoUrl(String logoUrl) {
        this.logoUrl = logoUrl;
    }

    public String getTimeZone() {
        return timeZone;
    }

    public void setTimeZone(String timeZone) {
        this.timeZone = timeZone;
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

    private Long revision;
    public Long getRevision() { return revision; }
    public void setRevision(Long value) { revision = value; }

    private Long schemaVersion;
    public Long getSchemaVersion() { return schemaVersion; }
    public void setSchemaVersion(Long value) { schemaVersion = value; }

    private com.google.firebase.Timestamp updatedAt;
    public com.google.firebase.Timestamp getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(com.google.firebase.Timestamp value) { updatedAt = value; }
}
