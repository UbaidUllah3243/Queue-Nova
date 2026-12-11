
package com.ubaid.queuepilot.models;

import com.google.firebase.Timestamp;

public class AuditLogModel {

    private String logId;
    private String organizationId;
    private String performedBy;
    private String action;
    private String entityType;
    private String entityId;
    private Timestamp createdAt;

    // Required by Firestore
    public AuditLogModel() {
    }

    public AuditLogModel(
            String logId,
            String organizationId,
            String performedBy,
            String action,
            String entityType,
            String entityId,
            Timestamp createdAt) {

        this.logId = logId;
        this.organizationId = organizationId;
        this.performedBy = performedBy;
        this.action = action;
        this.entityType = entityType;
        this.entityId = entityId;
        this.createdAt = createdAt;
    }

    public String getLogId() {
        return logId;
    }

    public void setLogId(String logId) {
        this.logId = logId;
    }

    public String getOrganizationId() {
        return organizationId;
    }

    public void setOrganizationId(String organizationId) {
        this.organizationId = organizationId;
    }

    public String getPerformedBy() {
        return performedBy;
    }

    public void setPerformedBy(String performedBy) {
        this.performedBy = performedBy;
    }

    public String getAction() {
        return action;
    }

    public void setAction(String action) {
        this.action = action;
    }

    public String getEntityType() {
        return entityType;
    }

    public void setEntityType(String entityType) {
        this.entityType = entityType;
    }

    public String getEntityId() {
        return entityId;
    }

    public void setEntityId(String entityId) {
        this.entityId = entityId;
    }

    public Timestamp getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Timestamp createdAt) {
        this.createdAt = createdAt;
    }
}
