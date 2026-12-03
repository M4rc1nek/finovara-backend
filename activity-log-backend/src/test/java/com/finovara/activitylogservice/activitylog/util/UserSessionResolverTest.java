package com.finovara.activitylogservice.activitylog.util;

import com.finovara.activitylogservice.feignclient.AuthBackendClient;
import com.finovara.contracts.exception.serviceunavailable.UserDataUnavailableException;
import com.finovara.contracts.user.authorization.dto.UserDataDto;
import feign.FeignException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class UserSessionResolverTest {

    @Mock
    private AuthBackendClient authBackendClient;
    @Mock
    private CacheManager cacheManager;
    @Mock
    private Cache cache;

    @InjectMocks
    private UserSessionResolver resolver;

    @Test
    void shouldReturnNullWhenSingleUserIsNotFound() {
        FeignException.NotFound notFound = mock(FeignException.NotFound.class);
        when(notFound.status()).thenReturn(404);
        when(authBackendClient.getUserSession(7L)).thenThrow(notFound);

        assertNull(resolver.getUserInfo(7L));
    }

    @Test
    void shouldThrowUnavailableWhenSingleUserLookupFails() {
        FeignException failure = feignFailure(503);
        when(authBackendClient.getUserSession(7L)).thenThrow(failure);

        assertThrows(UserDataUnavailableException.class, () -> resolver.getUserInfo(7L));
    }

    @Test
    void shouldKeepGoingWithCachedDataWhenBatchLookupReturnsNotFound() {
        when(cacheManager.getCache("shared-account:user-info")).thenReturn(cache);
        when(cache.get(7L, UserDataDto.class)).thenReturn(null);
        FeignException.NotFound notFound = mock(FeignException.NotFound.class);
        when(notFound.status()).thenReturn(404);
        when(authBackendClient.getUserSessions(List.of(7L))).thenThrow(notFound);

        assertTrue(resolver.getUserInfoByIds(List.of(7L)).isEmpty());
    }

    @Test
    void shouldThrowUnavailableWhenBatchLookupFails() {
        when(cacheManager.getCache("shared-account:user-info")).thenReturn(cache);
        when(cache.get(7L, UserDataDto.class)).thenReturn(null);
        FeignException failure = feignFailure(503);
        when(authBackendClient.getUserSessions(List.of(7L))).thenThrow(failure);

        assertThrows(UserDataUnavailableException.class, () -> resolver.getUserInfoByIds(List.of(7L)));
    }

    private FeignException feignFailure(int status) {
        FeignException exception = mock(FeignException.class);
        when(exception.status()).thenReturn(status);
        return exception;
    }
}
