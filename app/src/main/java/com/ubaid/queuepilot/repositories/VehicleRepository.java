package com.ubaid.queuepilot.repositories;

import com.google.android.gms.tasks.Task;
import com.google.firebase.Timestamp;
import com.google.firebase.firestore.DocumentSnapshot;
import com.ubaid.queuepilot.utils.GaragePolicy;
import java.util.Calendar;
import java.util.Objects;
import com.ubaid.queuepilot.constants.FirestoreCollections;
import com.ubaid.queuepilot.models.*;
import java.util.List;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestoreException;
import com.ubaid.queuepilot.utils.ModelValidator;
import java.util.HashMap;
import java.util.Map;

public final class VehicleRepository extends BaseRepository {
    public Task<RepositoryResult<List<VehicleModel>>> listMyVehicles() {
        String user = uid();
        if (user == null) return signedOut();
        return list(collection(FirestoreCollections.VEHICLES).whereEqualTo("userId", user), VehicleModel.class, user);
    }
    public Task<RepositoryResult<VehicleModel>> getVehicle(String vehicleId) {
        String user = uid();
        if (user == null) return signedOut();
        if (!validIds(vehicleId)) return invalid();
        return read(collection(FirestoreCollections.VEHICLES).document(vehicleId), VehicleModel.class, user);
    }
    // Allocate once before submitting; keep this ID when retrying a failed request.
    public String newVehicleId() { return collection(FirestoreCollections.VEHICLES).document().getId(); }

    public Task<RepositoryResult<Void>> createVehicle(VehicleModel vehicle) {
        String user = uid();
        if (user == null) return signedOut();
        if (!validVehicle(vehicle) || !validIds(vehicle.getVehicleId())
                || !user.equals(vehicle.getUserId()) || !Boolean.TRUE.equals(vehicle.getIsActive())) return invalid();
        DocumentReference ref = collection(FirestoreCollections.VEHICLES).document(vehicle.getVehicleId());
        Map<String, Object> data = editableFields(vehicle);
        data.put("vehicleId", vehicle.getVehicleId());
        data.put("userId", user);
        data.put("isActive", true);
        data.put("createdAt", FieldValue.serverTimestamp());
        return write(db.<Void>runTransaction(tx -> {
            if (!Objects.equals(user, uid())) throw new FirebaseFirestoreException("Session changed", FirebaseFirestoreException.Code.UNAUTHENTICATED);
            if (tx.get(ref).exists()) throw new FirebaseFirestoreException("Vehicle exists", FirebaseFirestoreException.Code.ALREADY_EXISTS);
            tx.set(ref, data);
            return null;
        }), user);
    }
    public Task<RepositoryResult<Void>> updateVehicle(VehicleModel vehicle) {
        String user = uid();
        if (user == null) return signedOut();
        if (!validVehicle(vehicle) || !validIds(vehicle.getVehicleId()) || !user.equals(vehicle.getUserId())) return invalid();
        DocumentReference ref = collection(FirestoreCollections.VEHICLES).document(vehicle.getVehicleId());
        Map<String, Object> data = editableFields(vehicle);
        return write(db.<Void>runTransaction(tx -> {
            if (!Objects.equals(user, uid())) throw new FirebaseFirestoreException("Session changed", FirebaseFirestoreException.Code.UNAUTHENTICATED);
            DocumentSnapshot old = tx.get(ref);
            if (!old.exists()) throw new FirebaseFirestoreException("Vehicle not found", FirebaseFirestoreException.Code.NOT_FOUND);
            if (!user.equals(old.getString("userId"))) throw new FirebaseFirestoreException("Owner mismatch", FirebaseFirestoreException.Code.PERMISSION_DENIED);
            if (!Boolean.TRUE.equals(old.getBoolean("isActive")) || !Objects.equals(vehicle.getUpdatedAt(), old.getTimestamp("updatedAt"))) throw new FirebaseFirestoreException("Vehicle changed", FirebaseFirestoreException.Code.ABORTED);
            tx.update(ref, data);
            return null;
        }), user);
    }
    private Map<String, Object> editableFields(VehicleModel v) {
        Map<String, Object> map = new HashMap<>();
        map.put("manufacturer", v.getManufacturer().trim());
        map.put("model", v.getModel().trim());
        map.put("manufacturingYear", v.getManufacturingYear());
        map.put("registrationNumber", GaragePolicy.registration(v.getRegistrationNumber()));
        map.put("vehicleType", v.getVehicleType());
        map.put("fuelType", v.getFuelType());
        map.put("color", v.getColor() == null ? "" : v.getColor().trim());
        map.put("updatedAt", FieldValue.serverTimestamp());
        return map;
    }
    private boolean validVehicle(VehicleModel v) {
        return v != null && ModelValidator.isValidVehicle(v) && GaragePolicy.valid(v.getManufacturer(),v.getModel(),v.getManufacturingYear(),v.getRegistrationNumber(),v.getVehicleType(),v.getFuelType(),v.getColor(),Calendar.getInstance().get(Calendar.YEAR));
    }
    /** Archive excludes new bookings; it never cancels or deletes existing records. */
    public Task<RepositoryResult<Void>> setActive(String id, Timestamp expectedUpdate, boolean active) {
        String user=uid(); if(user==null)return signedOut();
        if(!validIds(id)||expectedUpdate==null)return invalid();
        DocumentReference ref=collection(FirestoreCollections.VEHICLES).document(id);
        return write(db.<Void>runTransaction(tx->{
            if(!Objects.equals(user,uid()))throw new FirebaseFirestoreException("Session changed",FirebaseFirestoreException.Code.UNAUTHENTICATED);
            DocumentSnapshot old=tx.get(ref);
            if(!old.exists())throw new FirebaseFirestoreException("Vehicle missing",FirebaseFirestoreException.Code.NOT_FOUND);
            if(!user.equals(old.getString("userId")))throw new FirebaseFirestoreException("Owner mismatch",FirebaseFirestoreException.Code.PERMISSION_DENIED);
            if(!Objects.equals(expectedUpdate,old.getTimestamp("updatedAt")))throw new FirebaseFirestoreException("Vehicle changed",FirebaseFirestoreException.Code.ABORTED);
            if(!Objects.equals(active,old.getBoolean("isActive"))) {
                Map<String,Object> fields=new HashMap<>(); fields.put("isActive",active); fields.put("updatedAt",FieldValue.serverTimestamp()); tx.update(ref,fields);
            }
            return null;
        }),user);
    }
    public Task<RepositoryResult<List<VehicleModel>>> listMyActiveVehicles() {
        String user=uid(); if(user==null)return signedOut();
        return list(collection(FirestoreCollections.VEHICLES).whereEqualTo("userId",user).whereEqualTo("isActive",true),VehicleModel.class,user);
    }

}
