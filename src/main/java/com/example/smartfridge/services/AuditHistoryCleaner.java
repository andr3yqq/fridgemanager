package com.example.smartfridge.services;

import com.example.smartfridge.config.FridgeCommitPropertiesProvider;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * Removes the JaVers change history of a household. JaVers has no API for deleting commits, so this works on its
 * tables directly: every commit is tagged with the fridge it belongs to (see {@link FridgeCommitPropertiesProvider}).
 */
@Component
@RequiredArgsConstructor
public class AuditHistoryCleaner {

    private static final String DELETE_FRIDGE_HISTORY = """
            WITH doomed AS (
                SELECT commit_fk FROM jv_commit_property WHERE property_name = ? AND property_value = ?
            ), deleted_snapshots AS (
                DELETE FROM jv_snapshot WHERE commit_fk IN (SELECT commit_fk FROM doomed)
            ), deleted_properties AS (
                DELETE FROM jv_commit_property WHERE commit_fk IN (SELECT commit_fk FROM doomed)
            )
            DELETE FROM jv_commit WHERE commit_pk IN (SELECT commit_fk FROM doomed)
            """;

    private final JdbcTemplate jdbcTemplate;

    /**
     * Deletes all snapshots (item names, quantities, who changed what) recorded for the fridge.
     * Runs inside the caller's transaction, so it is undone if deleting the fridge fails.
     *
     * @return the number of deleted commits
     */
    public int deleteHistoryOfFridge(Long fridgeId) {
        return jdbcTemplate.update(
                DELETE_FRIDGE_HISTORY, FridgeCommitPropertiesProvider.FRIDGE_ID, fridgeId.toString());
    }
}
