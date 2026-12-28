package com.student.management.students.storage;

public interface FileStorage {
    /** Create a private object, never overwrite an existing key. */
    void put(String key, byte[] content);
    byte[] read(String key);
    void discard(String key);
    /** Idempotent removal. Unlike rollback cleanup, failure must be reported for retry. */
    void purge(String key);
}
