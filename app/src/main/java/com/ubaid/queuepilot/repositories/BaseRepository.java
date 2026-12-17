package com.ubaid.queuepilot.repositories;

import com.google.android.gms.tasks.Task;
import com.google.android.gms.tasks.TaskCompletionSource;
import com.google.android.gms.tasks.Tasks;
import com.google.firebase.firestore.CollectionReference;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.Query;
import com.google.firebase.firestore.Source;
import com.ubaid.queuepilot.firebase.FirebaseManager;
import com.ubaid.queuepilot.utils.InputValidator;

import java.util.List;
import java.util.Objects;
import java.util.function.Function;

public abstract class BaseRepository {
    protected final FirebaseManager manager = FirebaseManager.getInstance();
    protected final FirebaseFirestore db = manager.getFirestore();
    protected static final long PAGE_LIMIT = 50;

    protected String uid() { return manager.getCurrentUserId(); }
    protected boolean validIds(String... ids) {
        for (String id : ids) {
            if (!InputValidator.isValidDocumentId(id) || id.matches("__.*__")
                    || id.getBytes(java.nio.charset.StandardCharsets.UTF_8).length > 1500) return false;
        }
        return true;
    }
    protected CollectionReference collection(String path) { return db.collection(path); }
    protected <T> Task<RepositoryResult<T>> invalid() {
        return failure(RepositoryError.INVALID_INPUT, "Check the supplied information.");
    }
    protected <T> Task<RepositoryResult<T>> signedOut() {
        return failure(RepositoryError.NOT_AUTHENTICATED, "Please sign in first.");
    }
    protected <T> Task<RepositoryResult<T>> failure(RepositoryError code, String message) {
        return Tasks.forResult(RepositoryResult.failure(code, message));
    }
    // Use a completion listener so cancellation is represented as a result too.
    protected <A, T> Task<RepositoryResult<T>> adapt(Task<A> task,
            Function<A, RepositoryResult<T>> convert) {
        TaskCompletionSource<RepositoryResult<T>> output = new TaskCompletionSource<>();
        task.addOnCompleteListener(done -> {
            if (done.isCanceled()) {
                output.setResult(RepositoryResult.failure(RepositoryError.CANCELLED, "Operation cancelled."));
            } else if (!done.isSuccessful()) {
                output.setResult(RepositoryErrorMapper.from(done.getException()));
            } else {
                try { output.setResult(convert.apply(done.getResult())); }
                catch (RuntimeException e) {
                    output.setResult(RepositoryResult.failure(RepositoryError.INVALID_DATA, "Unable to process the stored data."));
                }
            }
        });
        return output.getTask();
    }
    protected <T> RepositoryResult<T> sessionResult(String expectedUid, T data) {
        if (!Objects.equals(expectedUid, uid()))
            return RepositoryResult.failure(RepositoryError.SESSION_CHANGED, "Account changed. Refresh after signing in.");
        return RepositoryResult.success(data);
    }
    protected <T> Task<RepositoryResult<T>> read(DocumentReference ref, Class<T> type, String expectedUid) {
        if (expectedUid == null) return signedOut();
        return adapt(ref.get(Source.SERVER), snapshot -> {
            if (!Objects.equals(expectedUid, uid())) return sessionResult(expectedUid, null);
            if (!snapshot.exists()) return RepositoryResult.failure(RepositoryError.NOT_FOUND, "Record not found.");
            T model = snapshot.toObject(type);
            if (model == null) return RepositoryResult.failure(RepositoryError.INVALID_DATA, "Invalid stored record.");
            return RepositoryResult.success(model);
        });
    }
    protected <T> Task<RepositoryResult<List<T>>> list(Query query, Class<T> type, String expectedUid) {
        if (expectedUid == null) return signedOut();
        return page(query, type, expectedUid, PAGE_LIMIT);
    }
    protected <T> Task<RepositoryResult<List<T>>> page(Query query, Class<T> type,
                                                        String expectedUid, long limit) {
        if (limit < 1 || limit > PAGE_LIMIT) return invalid();
        if (expectedUid == null || !Objects.equals(expectedUid, uid())) return signedOut();
        return adapt(query.limit(limit).get(Source.SERVER), snapshot -> {
            List<T> rows = snapshot.toObjects(type);
            if (snapshot.size() == limit) {
                Query next = query.startAfter(snapshot.getDocuments().get(snapshot.size() - 1));
                rows = new ServerPage<>(rows, () -> page(next, type, expectedUid, limit));
            }
            return sessionResult(expectedUid, rows);
        });
    }
    protected <T> Task<RepositoryResult<List<T>>> operatorList(Query query,Class<T> type,String user,String assignment) {
        if(user==null)return signedOut();
        return new UserRepository().getMyProfile().onSuccessTask(profile->{
            if(!profile.isSuccess())return failure(profile.getError(),profile.getMessage());
            if(!Objects.equals(user,uid()))return signedOut();
            Query scoped="ADMIN".equals(profile.getData().getRole())?query:query.whereEqualTo(assignment,user);
            return list(scoped,type,user);
        });
    }

    protected Task<RepositoryResult<Void>> write(Task<Void> operation, String expectedUid) {
        return adapt(operation, ignored -> sessionResult(expectedUid, null));
    }
}
