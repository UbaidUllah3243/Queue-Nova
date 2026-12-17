package com.ubaid.queuepilot.repositories;

import com.google.firebase.FirebaseNetworkException;
import com.google.firebase.FirebaseTooManyRequestsException;
import com.google.firebase.auth.FirebaseAuthException;
import com.google.firebase.firestore.FirebaseFirestoreException;

public final class RepositoryErrorMapper {
    private RepositoryErrorMapper() {}

    public static <T> RepositoryResult<T> from(Exception error) {
        // Auth can wrap connection refusal in a generic FirebaseException.
        for (Throwable cause = error; cause != null; cause = cause.getCause()) {
            String message = cause.getMessage();
            if (cause instanceof java.net.ConnectException || cause instanceof java.net.SocketTimeoutException
                    || cause instanceof java.net.UnknownHostException
                    || (cause instanceof com.google.firebase.FirebaseException && message != null
                        && (message.contains("Failed to connect to") || message.contains("Connection refused"))))
                return fail(RepositoryError.NETWORK, "Unable to reach Firebase. Check your connection.");
        }
        if (error instanceof FirebaseNetworkException)
            return fail(RepositoryError.NETWORK, "Unable to reach Firebase. Check your connection.");
        if (error instanceof FirebaseTooManyRequestsException)
            return fail(RepositoryError.RATE_LIMITED, "Too many requests. Try again later.");
        if (error instanceof FirebaseAuthException) {
            String code = ((FirebaseAuthException) error).getErrorCode();
            switch (code) {
                case "ERROR_INVALID_EMAIL":
                case "ERROR_WRONG_PASSWORD":
                case "ERROR_USER_NOT_FOUND":
                case "ERROR_INVALID_CREDENTIAL":
                case "ERROR_INVALID_LOGIN_CREDENTIALS":
                    return fail(RepositoryError.INVALID_CREDENTIALS, "Check your email and password.");
                case "ERROR_USER_DISABLED":
                    return fail(RepositoryError.ACCOUNT_UNAVAILABLE, "Unable to access this account.");
                case "ERROR_WEAK_PASSWORD":
                case "ERROR_PASSWORD_DOES_NOT_MEET_REQUIREMENTS":
                    return fail(RepositoryError.PASSWORD_REJECTED, "Password does not meet the requirements.");
                case "ERROR_EMAIL_ALREADY_IN_USE":
                    return fail(RepositoryError.EMAIL_IN_USE, "Unable to register with this email. Try signing in or resetting your password.");
                case "ERROR_REQUIRES_RECENT_LOGIN":
                case "ERROR_USER_TOKEN_EXPIRED":
                    return fail(RepositoryError.NOT_AUTHENTICATED, "Please sign in again.");
                default: break;
            }
        }
        if (error instanceof FirebaseFirestoreException) {
            switch (((FirebaseFirestoreException) error).getCode()) {
                case PERMISSION_DENIED: return fail(RepositoryError.PERMISSION_DENIED, "You are not authorized for this operation.");
                case UNAUTHENTICATED: return fail(RepositoryError.NOT_AUTHENTICATED, "Please sign in again.");
                case NOT_FOUND: return fail(RepositoryError.NOT_FOUND, "Record not found.");
                case ALREADY_EXISTS:
                case ABORTED: return fail(RepositoryError.CONFLICT, "The record changed or already exists. Refresh and try again.");
                case UNAVAILABLE:
                case DEADLINE_EXCEEDED: return fail(RepositoryError.NETWORK, "Unable to confirm the operation. Check your connection and refresh before retrying.");
                case RESOURCE_EXHAUSTED: return fail(RepositoryError.RATE_LIMITED, "Service limit reached. Try again later.");
                case FAILED_PRECONDITION: return fail(RepositoryError.PRECONDITION_FAILED, "The operation requires a valid database state or index.");
                case INVALID_ARGUMENT: return fail(RepositoryError.INVALID_INPUT, "Invalid request.");
                case CANCELLED: return fail(RepositoryError.CANCELLED, "Operation cancelled.");
                case DATA_LOSS: return fail(RepositoryError.INVALID_DATA, "Unable to read the stored data.");
                default: break;
            }
        }
        return fail(RepositoryError.UNKNOWN, "Unable to complete the request. Please try again.");
    }
    private static <T> RepositoryResult<T> fail(RepositoryError code, String message) {
        return RepositoryResult.failure(code, message);
    }
}
