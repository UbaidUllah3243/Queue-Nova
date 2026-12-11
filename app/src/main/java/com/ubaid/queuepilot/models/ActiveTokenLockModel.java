
package com.ubaid.queuepilot.models;

import com.google.firebase.Timestamp;

public class ActiveTokenLockModel {

    private String userId;
    private String tokenId;
    private String vehicleId;
    private Timestamp createdAt;

    // Required by Firestore
    public ActiveTokenLockModel() {
    }

    public ActiveTokenLockModel(
            String userId,
            String tokenId,
            String vehicleId,
            Timestamp createdAt) {

        this.userId = userId;
        this.tokenId = tokenId;
        this.vehicleId = vehicleId;
        this.createdAt = createdAt;
    }

    public String getUserId() {
        return userId;
    }

    public void setUserId(String userId) {
        this.userId = userId;
    }

    public String getTokenId() {
        return tokenId;
    }

    public void setTokenId(String tokenId) {
        this.tokenId = tokenId;
    }

    public String getVehicleId() {
        return vehicleId;
    }

    public void setVehicleId(String vehicleId) {
        this.vehicleId = vehicleId;
    }

    public Timestamp getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Timestamp createdAt) {
        this.createdAt = createdAt;
    }
}
