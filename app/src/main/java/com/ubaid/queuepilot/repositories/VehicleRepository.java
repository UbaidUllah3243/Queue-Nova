package com.ubaid.queuepilot.repositories;

import com.google.android.gms.tasks.Task;
import com.google.firebase.firestore.Query;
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
        if (!ModelValidator.isValidVehicle(vehicle) || !validIds(vehicle.getVehicleId())
                || !user.equals(vehicle.getUserId()) || !Boolean.TRUE.equals(vehicle.getIsActive())) return invalid();
        DocumentReference ref = collection(FirestoreCollections.VEHICLES).document(vehicle.getVehicleId());
        Map<String, Object> data = editableFields(vehicle);
        data.put("vehicleId", vehicle.getVehicleId());
        data.put("userId", user);
        data.put("isActive", true);
        data.put("createdAt", FieldValue.serverTimestamp());
        return write(db.<Void>runTransaction(tx -> {
            if (tx.get(ref).exists()) throw new FirebaseFirestoreException("Vehicle exists", FirebaseFirestoreException.Code.ALREADY_EXISTS);
            tx.set(ref, data);
            return null;
        }), user);
    }
    public Task<RepositoryResult<Void>> updateVehicle(VehicleModel vehicle) {
        String user = uid();
        if (user == null) return signedOut();
        if (!ModelValidator.isValidVehicle(vehicle) || !validIds(vehicle.getVehicleId()) || !user.equals(vehicle.getUserId())) return invalid();
        DocumentReference ref = collection(FirestoreCollections.VEHICLES).document(vehicle.getVehicleId());
        Map<String, Object> data = editableFields(vehicle);
        return write(db.<Void>runTransaction(tx -> {
            com.google.firebase.firestore.DocumentSnapshot old = tx.get(ref);
            if (!old.exists()) throw new FirebaseFirestoreException("Vehicle not found", FirebaseFirestoreException.Code.NOT_FOUND);
            if (!user.equals(old.getString("userId"))) throw new FirebaseFirestoreException("Owner mismatch", FirebaseFirestoreException.Code.PERMISSION_DENIED);
            tx.update(ref, data);
            return null;
        }), user);
    }
    private Map<String, Object> editableFields(VehicleModel v) {
        Map<String, Object> map = new HashMap<>();
        map.put("manufacturer", v.getManufacturer().trim());
        map.put("model", v.getModel().trim());
        map.put("manufacturingYear", v.getManufacturingYear());
        map.put("registrationNumber", v.getRegistrationNumber().trim());
        map.put("vehicleType", v.getVehicleType());
        map.put("fuelType", v.getFuelType());
        map.put("color", v.getColor() == null ? "" : v.getColor().trim());
        map.put("updatedAt", FieldValue.serverTimestamp());
        return map;
    }
    // Deactivation requires active-booking checks; implement with vehicle UI later.

}
