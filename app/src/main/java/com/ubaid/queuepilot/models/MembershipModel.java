
package com.ubaid.queuepilot.models;

import com.google.firebase.Timestamp;

import java.util.List;

@com.google.firebase.firestore.IgnoreExtraProperties
public class MembershipModel {

    private String userId;
    private String organizationId;
    private String role;
    private Boolean isActive;
    private List<String> assignedServiceIds;
    private Timestamp createdAt;

    // Required by Firestore
    public MembershipModel() {
    }

    public MembershipModel(
            String userId,
            String organizationId,
            String role,
            Boolean isActive,
            List<String> assignedServiceIds,
            Timestamp createdAt) {

        this.userId = userId;
        this.organizationId = organizationId;
        this.role = role;
        this.isActive = isActive;
        this.assignedServiceIds = assignedServiceIds;
        this.createdAt = createdAt;
    }

    public String getUserId() {
        return userId;
    }

    public void setUserId(String userId) {
        this.userId = userId;
    }

    public String getOrganizationId() {
        return organizationId;
    }

    public void setOrganizationId(String organizationId) {
        this.organizationId = organizationId;
    }

    public String getRole() {
        return role;
    }

    public void setRole(String role) {
        this.role = role;
    }

    public Boolean getIsActive() {
        return isActive;
    }

    public void setIsActive(Boolean isActive) {
        this.isActive = isActive;
    }

    public List<String> getAssignedServiceIds() {
        return assignedServiceIds;
    }

    public void setAssignedServiceIds(
            List<String> assignedServiceIds) {

        this.assignedServiceIds = assignedServiceIds;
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
