
package com.ubaid.queuepilot.models;

import com.google.firebase.Timestamp;

public class FeedbackModel {

    private String feedbackId;
    private String userId;
    private String organizationId;
    private String serviceId;
    private String referenceId;
    private Long rating;
    private String comment;
    private Timestamp createdAt;

    // Required by Firestore
    public FeedbackModel() {
    }

    public FeedbackModel(
            String feedbackId,
            String userId,
            String organizationId,
            String serviceId,
            String referenceId,
            Long rating,
            String comment,
            Timestamp createdAt) {

        this.feedbackId = feedbackId;
        this.userId = userId;
        this.organizationId = organizationId;
        this.serviceId = serviceId;
        this.referenceId = referenceId;
        this.rating = rating;
        this.comment = comment;
        this.createdAt = createdAt;
    }

    public String getFeedbackId() {
        return feedbackId;
    }

    public void setFeedbackId(String feedbackId) {
        this.feedbackId = feedbackId;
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

    public String getServiceId() {
        return serviceId;
    }

    public void setServiceId(String serviceId) {
        this.serviceId = serviceId;
    }

    public String getReferenceId() {
        return referenceId;
    }

    public void setReferenceId(String referenceId) {
        this.referenceId = referenceId;
    }

    public Long getRating() {
        return rating;
    }

    public void setRating(Long rating) {
        this.rating = rating;
    }

    public String getComment() {
        return comment;
    }

    public void setComment(String comment) {
        this.comment = comment;
    }

    public Timestamp getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Timestamp createdAt) {
        this.createdAt = createdAt;
    }
}
