
package com.ubaid.queuepilot.models;

import com.google.firebase.Timestamp;

@com.google.firebase.firestore.IgnoreExtraProperties
public class NotificationModel {

    private String notificationId;
    private String userId;
    private String title;
    private String message;
    private String type;
    private String referenceId;
    private Boolean isRead;
    private Timestamp createdAt;

    // Required by Firestore
    public NotificationModel() {
    }

    public NotificationModel(
            String notificationId,
            String userId,
            String title,
            String message,
            String type,
            String referenceId,
            Boolean isRead,
            Timestamp createdAt) {

        this.notificationId = notificationId;
        this.userId = userId;
        this.title = title;
        this.message = message;
        this.type = type;
        this.referenceId = referenceId;
        this.isRead = isRead;
        this.createdAt = createdAt;
    }

    public String getNotificationId() {
        return notificationId;
    }

    public void setNotificationId(String notificationId) {
        this.notificationId = notificationId;
    }

    public String getUserId() {
        return userId;
    }

    public void setUserId(String userId) {
        this.userId = userId;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getMessage() {
        return message;
    }

    public void setMessage(String message) {
        this.message = message;
    }

    public String getType() {
        return type;
    }

    public void setType(String type) {
        this.type = type;
    }

    public String getReferenceId() {
        return referenceId;
    }

    public void setReferenceId(String referenceId) {
        this.referenceId = referenceId;
    }

    public Boolean getIsRead() {
        return isRead;
    }

    public void setIsRead(Boolean isRead) {
        this.isRead = isRead;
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

    private String recordType;
    public String getRecordType() { return recordType; }
    public void setRecordType(String value) { recordType = value; }

    private String recordId;
    public String getRecordId() { return recordId; }
    public void setRecordId(String value) { recordId = value; }

    private String organizationId;
    public String getOrganizationId() { return organizationId; }
    public void setOrganizationId(String value) { organizationId = value; }

    private String eventId;
    public String getEventId() { return eventId; }
    public void setEventId(String value) { eventId = value; }
}
