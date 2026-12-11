package com.ubaid.queuepilot;

import com.ubaid.queuepilot.repositories.RepositoryError;
import com.ubaid.queuepilot.repositories.RepositoryResult;
import org.junit.Test;
import static org.junit.Assert.*;

public class RepositoryResultTest {
    @Test public void successContainsData() {
        RepositoryResult<String> result = RepositoryResult.success("vehicle_001");
        assertTrue(result.isSuccess());
        assertEquals("vehicle_001", result.getData());
        assertNull(result.getError());
    }
    @Test public void voidSuccessIsValid() {
        assertTrue(RepositoryResult.<Void>success(null).isSuccess());
    }
    @Test public void failureContainsError() {
        RepositoryResult<String> result = RepositoryResult.failure(RepositoryError.PERMISSION_DENIED, "Access denied");
        assertFalse(result.isSuccess());
        assertEquals(RepositoryError.PERMISSION_DENIED, result.getError());
        assertEquals("Access denied", result.getMessage());
        assertNull(result.getData());
    }
    @Test(expected = IllegalArgumentException.class)
    public void failureRequiresError() {
        RepositoryResult.failure(null, "Error");
    }
    @Test(expected = IllegalArgumentException.class)
    public void failureRequiresMessage() {
        RepositoryResult.failure(RepositoryError.UNKNOWN, null);
    }
}
