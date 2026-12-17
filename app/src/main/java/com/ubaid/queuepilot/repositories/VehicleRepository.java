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

public final class VehicleRepository extends CommandRepository {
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

    public Task<RepositoryResult<Void>> createVehicle(VehicleModel v) { return save(v,false); }
    public Task<RepositoryResult<Void>> updateVehicle(VehicleModel v) { return save(v,true); }
    private Task<RepositoryResult<Void>> save(VehicleModel v,boolean update) {
        if(v==null||!validIds(v.getVehicleId())||uid()==null||!uid().equals(v.getUserId())
                ||update!=(v.getUpdatedAt()!=null))return invalid();
        return change("vehicle","record",v.getVehicleId(),"make",v.getManufacturer(),"model",v.getModel(),
                "type",v.getVehicleType(),"plate",v.getRegistrationNumber(),"fuel",v.getFuelType(),
                "color",v.getColor(),"year",v.getManufacturingYear(),"updated",millis(v.getUpdatedAt()));
    }
    public Task<RepositoryResult<Void>> setActive(String id,Timestamp expectedUpdate,boolean active) {
        return change("archive","record",id,"updated",millis(expectedUpdate),"active",active);
    }
    public Task<RepositoryResult<List<VehicleModel>>> listMyActiveVehicles() {
        String user=uid(); if(user==null)return signedOut();
        return list(collection(FirestoreCollections.VEHICLES).whereEqualTo("userId",user).whereEqualTo("isActive",true),VehicleModel.class,user);
    }

}
