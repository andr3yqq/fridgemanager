package com.example.smartfridge.services;

import com.example.smartfridge.exceptions.InvalidRequestException;
import org.springframework.orm.ObjectOptimisticLockingFailureException;

final class VersionCheck {

    private VersionCheck() {
    }

    /**
     * Rejects an update that was prepared from an older copy of the entity than the one now stored.
     * Truly simultaneous writes that both pass this check are still caught by the database version column.
     */
    static void requireCurrentVersion(Class<?> type, Long id, Long requestVersion, Long storedVersion) {
        if (requestVersion == null) {
            throw new InvalidRequestException("version is required: send the version you last read");
        }
        if (!requestVersion.equals(storedVersion)) {
            throw new ObjectOptimisticLockingFailureException(type, id);
        }
    }
}
