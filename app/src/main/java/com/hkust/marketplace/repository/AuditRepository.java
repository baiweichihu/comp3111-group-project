package com.hkust.marketplace.repository;

import com.hkust.marketplace.models.AuditEntry;

import java.util.List;

/**
 * Access to the audit trail (9.4.1).
 *
 * <p>Write once, read many. There is no update and no delete, and that is the point of the table: a
 * trail that can be rewritten is not a trail. The entry that matters today is the one written just
 * before an account is deleted, because the account row is what would otherwise have recorded who
 * removed it (3.3.8 / BR-27).
 */
public interface AuditRepository {

    /** Every entry, oldest first. */
    List<AuditEntry> getAllEntries();

    /** Stores one entry, assigning its identifier when absent. */
    void insert(AuditEntry entry);
}
