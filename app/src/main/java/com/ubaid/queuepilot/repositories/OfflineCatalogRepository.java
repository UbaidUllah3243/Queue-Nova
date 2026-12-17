package com.ubaid.queuepilot.repositories;

import android.content.Context;
import com.google.android.gms.tasks.Task;
import com.google.android.gms.tasks.TaskCompletionSource;
import com.google.android.gms.tasks.Tasks;
import com.ubaid.queuepilot.models.OrganizationModel;
import com.ubaid.queuepilot.models.ServiceModel;
import com.ubaid.queuepilot.offline.CatalogCache;
import com.ubaid.queuepilot.offline.CatalogEntry;
import com.ubaid.queuepilot.offline.CatalogSnapshot;
import com.ubaid.queuepilot.offline.ConnectivityMonitor;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Function;

/** Explicit saved-catalog reads only. Never use saved data for access control or booking. */
public final class OfflineCatalogRepository extends BaseRepository {
    private static final ExecutorService IO = Executors.newSingleThreadExecutor();
    private final Context context = manager.getFirebaseApp().getApplicationContext();
    private final CatalogCache cache = new CatalogCache(context);
    private final OrganizationRepository organizations = new OrganizationRepository();
    private final ServiceRepository services = new ServiceRepository();

    public Task<RepositoryResult<List<OrganizationModel>>> centers() {
        String user = uid();
        if (user == null) return signedOut();
        Task<RepositoryResult<List<OrganizationModel>>> request = organizations.listActiveAutomotiveOrganizations();
        refresh(request, user, null, OfflineCatalogRepository::entry);
        return request;
    }
    public Task<RepositoryResult<List<ServiceModel>>> services(String id) {
        String user = uid();
        if (user == null) return signedOut();
        if (!validIds(id)) return invalid();
        Task<RepositoryResult<List<ServiceModel>>> request = services.listActiveServices(id);
        refresh(request, user, id, OfflineCatalogRepository::entry);
        return request;
    }
    private static CatalogEntry entry(OrganizationModel o) {
        return new CatalogEntry(o.getOrganizationId(), o.getName(), null, null, null);
    }
    private static CatalogEntry entry(ServiceModel s) {
        return new CatalogEntry(s.getServiceId(), s.getName(), s.getPriceMinorUnits(),
                s.getCurrencyCode(), s.getEstimatedDurationMinutes());
    }

    public Task<RepositoryResult<CatalogSnapshot>> refreshOrganizations() {
        String user = uid();
        if (user == null) return signedOut();
        return refresh(organizations.listActiveAutomotiveOrganizations(), user, null,
                OfflineCatalogRepository::entry);
    }
    public Task<RepositoryResult<CatalogSnapshot>> refreshServices(String organizationId) {
        String user = uid();
        if (user == null) return signedOut();
        if (!validIds(organizationId)) return invalid();
        return refresh(services.listActiveServices(organizationId), user, organizationId,
                OfflineCatalogRepository::entry);
    }
    private <T> Task<RepositoryResult<CatalogSnapshot>> refresh(Task<RepositoryResult<List<T>>> request,
            String user, String organizationId, Function<T, CatalogEntry> convert) {
        TaskCompletionSource<RepositoryResult<CatalogSnapshot>> output = new TaskCompletionSource<>();
        request.addOnCompleteListener(IO, done -> {
            if (!Objects.equals(user, uid())) {
                output.setResult(sessionResult(user, null)); return;
            }
            if (!done.isSuccessful()) {
                output.setResult(RepositoryErrorMapper.from(done.getException())); return;
            }
            RepositoryResult<List<T>> result = done.getResult();
            if (!result.isSuccess()) {
                // Do not hide authorization errors behind a cached success.
                if (result.getError() == RepositoryError.PERMISSION_DENIED
                        || result.getError() == RepositoryError.NOT_AUTHENTICATED
                        || result.getError() == RepositoryError.ACCOUNT_UNAVAILABLE) cache.clear();
                output.setResult(RepositoryResult.failure(result.getError(), result.getMessage())); return;
            }
            try {
                List<CatalogEntry> entries = new ArrayList<>();
                for (T item : result.getData()) entries.add(convert.apply(item));
                CatalogSnapshot snapshot = new CatalogSnapshot(entries, CatalogSnapshot.Origin.SERVER, System.currentTimeMillis());
                if (!Objects.equals(user, uid())) { output.setResult(sessionResult(user, null)); return; }
                cache.save(user, organizationId, snapshot);
                if (!Objects.equals(user, uid())) cache.clear();
                output.setResult(sessionResult(user, snapshot));
            } catch (RuntimeException e) {
                output.setResult(RepositoryResult.failure(RepositoryError.INVALID_DATA, "Unable to prepare catalog."));
            }
        });
        return output.getTask();
    }

    public Task<RepositoryResult<CatalogSnapshot>> readSavedOrganizations() { return readSaved(null); }
    public Task<RepositoryResult<CatalogSnapshot>> readSavedServices(String organizationId) {
        if (!validIds(organizationId)) return invalid();
        return readSaved(organizationId);
    }
    private Task<RepositoryResult<CatalogSnapshot>> readSaved(String organizationId) {
        String user = uid();
        if (user == null) return signedOut();
        return Tasks.call(IO, () -> {
            if (!Objects.equals(user, uid())) return sessionResult(user, null);
            ConnectivityMonitor.State state = ConnectivityMonitor.current(context);
            if (state != ConnectivityMonitor.State.OFFLINE && state != ConnectivityMonitor.State.UNVALIDATED)
                return RepositoryResult.failure(RepositoryError.PRECONDITION_FAILED, "Refresh the live catalog instead.");
            CatalogSnapshot snapshot = cache.load(user, organizationId, System.currentTimeMillis());
            if (snapshot == null) return RepositoryResult.failure(RepositoryError.NOT_FOUND, "No recent saved catalog. Connect to refresh.");
            return sessionResult(user, snapshot);
        });
    }
}
