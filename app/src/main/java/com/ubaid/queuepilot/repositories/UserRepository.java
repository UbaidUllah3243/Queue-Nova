package com.ubaid.queuepilot.repositories;

import com.google.android.gms.tasks.Task;
import com.google.firebase.firestore.Query;
import com.ubaid.queuepilot.constants.FirestoreCollections;
import com.ubaid.queuepilot.models.*;
import java.util.List;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FieldValue;
import com.ubaid.queuepilot.constants.UserRoles;
import com.ubaid.queuepilot.constants.OperationalConstants;
import com.ubaid.queuepilot.utils.InputValidator;
import java.util.HashMap;
import java.util.Map;

public final class UserRepository extends BaseRepository {
    public Task<RepositoryResult<UserModel>> getMyProfile() {
        String user = uid();
        if (user == null) return signedOut();
        return read(collection(FirestoreCollections.USERS).document(user), UserModel.class, user);
    }
    // Idempotent initialization: never overwrite an existing role or profile.
    public Task<RepositoryResult<Void>> initializeCustomerProfile(String fullName, String phoneNumber) {
        FirebaseUser account = manager.getCurrentUser();
        if (account == null) return signedOut();
        String user = account.getUid();
        String email = account.getEmail();
        String phone = phoneNumber == null ? "" : phoneNumber.trim();
        if (!InputValidator.isValidFullName(fullName) || !InputValidator.isValidEmail(email)
                || (!phone.isEmpty() && !InputValidator.isValidPhoneNumber(phone))) return invalid();
        Map<String, Object> data = new HashMap<>();
        data.put("uid", user);
        data.put("fullName", fullName.trim());
        data.put("email", email);
        data.put("phoneNumber", phone);
        data.put("role", UserRoles.CUSTOMER);
        data.put("profileImageUrl", "");
        data.put("accountStatus", OperationalConstants.AccountStatus.ACTIVE);
        data.put("createdAt", FieldValue.serverTimestamp());
        data.put("updatedAt", FieldValue.serverTimestamp());
        com.google.firebase.firestore.DocumentReference ref = collection(FirestoreCollections.USERS).document(user);
        return write(db.<Void>runTransaction(tx -> {
            if (!tx.get(ref).exists()) tx.set(ref, data);
            return null;
        }), user);
    }
    public Task<RepositoryResult<Void>> updateMyProfile(String fullName, String phoneNumber) {
        String user = uid();
        if (user == null) return signedOut();
        String phone = phoneNumber == null ? "" : phoneNumber.trim();
        if (!InputValidator.isValidFullName(fullName)
                || (!phone.isEmpty() && !InputValidator.isValidPhoneNumber(phone))) return invalid();
        Map<String, Object> changes = new HashMap<>();
        changes.put("fullName", fullName.trim());
        changes.put("phoneNumber", phone);
        changes.put("updatedAt", FieldValue.serverTimestamp());
        // Transaction fails offline rather than queuing a private profile edit.
        return write(db.<Void>runTransaction(tx -> {
            tx.update(collection(FirestoreCollections.USERS).document(user), changes);
            return null;
        }), user);
    }

}
