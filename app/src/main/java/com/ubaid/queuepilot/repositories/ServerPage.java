package com.ubaid.queuepilot.repositories;

import com.google.android.gms.tasks.Task;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/** A single bounded server result with an optional continuation, never a UI or Activity. */
public final class ServerPage<T> extends ArrayList<T> {
    private final transient Supplier<Task<RepositoryResult<List<T>>>> continuation;

    ServerPage(List<T> rows, Supplier<Task<RepositoryResult<List<T>>>> continuation) {
        super(rows);
        this.continuation = continuation;
    }

    public static boolean canContinue(List<?> rows) {
        return rows instanceof ServerPage && ((ServerPage<?>) rows).continuation != null;
    }

    public static <T> Task<RepositoryResult<List<T>>> next(List<T> rows) {
        if (!canContinue(rows)) throw new IllegalStateException("No next page");
        return ((ServerPage<T>) rows).continuation.get();
    }
}
