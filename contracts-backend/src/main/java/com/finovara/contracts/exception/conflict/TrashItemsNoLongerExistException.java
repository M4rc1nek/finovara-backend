package com.finovara.contracts.exception.conflict;

import java.util.Collection;

public class TrashItemsNoLongerExistException extends RuntimeException {
    public TrashItemsNoLongerExistException(String entityType, Collection<Long> missingIds) {
        super("Trash items no longer exist: type=%s, ids=%s".formatted(entityType, missingIds));
    }
}
