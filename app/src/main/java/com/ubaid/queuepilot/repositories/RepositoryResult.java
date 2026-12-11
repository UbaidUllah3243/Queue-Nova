package com.ubaid.queuepilot.repositories;

public final class RepositoryResult<T> {
    private final T data;
    private final RepositoryError error;
    private final String message;

    private RepositoryResult(T data, RepositoryError error, String message) {
        this.data = data;
        this.error = error;
        this.message = message;
    }
    public static <T> RepositoryResult<T> success(T data) {
        return new RepositoryResult<>(data, null, null);
    }
    public static <T> RepositoryResult<T> failure(RepositoryError error, String message) {
        if (error == null || message == null) throw new IllegalArgumentException("Error and message required");
        return new RepositoryResult<>(null, error, message);
    }
    public boolean isSuccess() { return error == null; }
    public T getData() { return data; }
    public RepositoryError getError() { return error; }
    public String getMessage() { return message; }
}
