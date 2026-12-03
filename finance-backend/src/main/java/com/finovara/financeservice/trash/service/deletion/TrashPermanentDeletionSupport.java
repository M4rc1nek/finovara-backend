package com.finovara.financeservice.trash.service.deletion;

import lombok.experimental.UtilityClass;

import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@UtilityClass
public class TrashPermanentDeletionSupport {

    public List<Long> missingIds(Collection<Long> requestedIds, Collection<Long> foundIds) {
        Set<Long> foundIdSet = new HashSet<>(foundIds);
        return requestedIds.stream()
                .filter(id -> !foundIdSet.contains(id))
                .distinct()
                .toList();
    }
}
