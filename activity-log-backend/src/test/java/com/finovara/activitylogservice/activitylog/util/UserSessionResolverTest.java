package com.finovara.activitylogservice.activitylog.util;

import com.finovara.activitylogservice.feignclient.AuthBackendClient;
import com.finovara.contracts.exception.serviceunavailable.UserDataUnavailableException;
import com.finovara.contracts.user.authorization.dto.UserDataDto;
import feign.FeignException;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UserSessionResolverTest {

    private static final String CACHE_NAME = "shared-account:user-info";
    private static final Long FIRST_USER_ID = 7L;
    private static final Long SECOND_USER_ID = 8L;

    @Mock
    private AuthBackendClient authBackendClient;

    @Mock
    private CacheManager cacheManager;

    @Mock
    private Cache cache;

    @InjectMocks
    private UserSessionResolver resolver;

    @Nested
    class GetUserInfo {

        @Test
        void shouldReturnUserWhenBackendReturnsUser() {
            UserDataDto user = new UserDataDto(FIRST_USER_ID, "alex", "alex@example.com", null);
            when(authBackendClient.getUserSession(FIRST_USER_ID)).thenReturn(user);

            UserDataDto result = resolver.getUserInfo(FIRST_USER_ID);

            assertEquals(user, result);
            verify(authBackendClient).getUserSession(FIRST_USER_ID);
        }

        @Test
        void shouldReturnNullWhenSingleUserIsNotFound() {
            FeignException.NotFound notFound = mock(FeignException.NotFound.class);
            when(notFound.status()).thenReturn(404);
            when(authBackendClient.getUserSession(FIRST_USER_ID)).thenThrow(notFound);

            UserDataDto result = resolver.getUserInfo(FIRST_USER_ID);

            assertNull(result);
        }

        @Test
        void shouldThrowUnavailableWhenSingleUserLookupFails() {
            FeignException failure = feignFailure(503);
            when(authBackendClient.getUserSession(FIRST_USER_ID)).thenThrow(failure);

            assertThrows(UserDataUnavailableException.class, () -> resolver.getUserInfo(FIRST_USER_ID));
        }
    }

    @Nested
    class GetUserInfoByIds {

        @Test
        void shouldReturnCachedUsersWithoutCallingBackendWhenAllUsersAreCached() {
            UserDataDto firstUser = new UserDataDto(FIRST_USER_ID, "alex", "alex@example.com", null);
            UserDataDto secondUser = new UserDataDto(SECOND_USER_ID, "sam", "sam@example.com", null);
            when(cacheManager.getCache(CACHE_NAME)).thenReturn(cache);
            when(cache.get(FIRST_USER_ID, UserDataDto.class)).thenReturn(firstUser);
            when(cache.get(SECOND_USER_ID, UserDataDto.class)).thenReturn(secondUser);

            Map<Long, UserDataDto> result = resolver.getUserInfoByIds(List.of(FIRST_USER_ID, SECOND_USER_ID, FIRST_USER_ID));

            assertEquals(Map.of(FIRST_USER_ID, firstUser, SECOND_USER_ID, secondUser), result);
            verifyNoInteractions(authBackendClient);
        }

        @Test
        void shouldFetchOnlyMissingUniqueUsersAndCacheBackendResults() {
            UserDataDto cachedUser = new UserDataDto(FIRST_USER_ID, "alex", "alex@example.com", null);
            UserDataDto secondUser = new UserDataDto(SECOND_USER_ID, "sam", "sam@example.com", null);
            UserDataDto thirdUser = new UserDataDto(9L, "lee", "lee@example.com", null);
            when(cacheManager.getCache(CACHE_NAME)).thenReturn(cache);
            when(cache.get(FIRST_USER_ID, UserDataDto.class)).thenReturn(cachedUser);
            when(cache.get(SECOND_USER_ID, UserDataDto.class)).thenReturn(null);
            when(cache.get(9L, UserDataDto.class)).thenReturn(null);
            when(authBackendClient.getUserSessions(List.of(SECOND_USER_ID, 9L))).thenReturn(List.of(secondUser, thirdUser));

            Map<Long, UserDataDto> result = resolver.getUserInfoByIds(List.of(FIRST_USER_ID, SECOND_USER_ID, FIRST_USER_ID, 9L));

            assertEquals(List.of(FIRST_USER_ID, SECOND_USER_ID, 9L), List.copyOf(result.keySet()));
            assertEquals(List.of(cachedUser, secondUser, thirdUser), List.copyOf(result.values()));
            verify(cache).put(SECOND_USER_ID, secondUser);
            verify(cache).put(9L, thirdUser);
        }

        @Test
        void shouldReturnEmptyMapWithoutCallingBackendWhenNoIdsAreProvided() {
            when(cacheManager.getCache(CACHE_NAME)).thenReturn(cache);

            Map<Long, UserDataDto> result = resolver.getUserInfoByIds(List.of());

            assertEquals(Map.of(), result);
            verifyNoInteractions(authBackendClient);
        }

        @Test
        void shouldThrowExceptionWhenCacheIsNotConfigured() {
            when(cacheManager.getCache(CACHE_NAME)).thenReturn(null);

            assertThrows(IllegalStateException.class, () -> resolver.getUserInfoByIds(List.of(FIRST_USER_ID)));

            verifyNoInteractions(cache, authBackendClient);
        }

        @Test
        void shouldReturnCachedUsersWhenBatchLookupReturnsNotFound() {
            UserDataDto cachedUser = new UserDataDto(FIRST_USER_ID, "alex", "alex@example.com", null);
            FeignException.NotFound notFound = mock(FeignException.NotFound.class);
            when(notFound.status()).thenReturn(404);
            when(cacheManager.getCache(CACHE_NAME)).thenReturn(cache);
            when(cache.get(FIRST_USER_ID, UserDataDto.class)).thenReturn(cachedUser);
            when(cache.get(SECOND_USER_ID, UserDataDto.class)).thenReturn(null);
            when(authBackendClient.getUserSessions(List.of(SECOND_USER_ID))).thenThrow(notFound);

            Map<Long, UserDataDto> result = resolver.getUserInfoByIds(List.of(FIRST_USER_ID, SECOND_USER_ID));

            assertEquals(Map.of(FIRST_USER_ID, cachedUser), result);
        }

        @Test
        void shouldThrowUnavailableWhenBatchLookupFails() {
            FeignException failure = feignFailure(503);
            when(cacheManager.getCache(CACHE_NAME)).thenReturn(cache);
            when(cache.get(FIRST_USER_ID, UserDataDto.class)).thenReturn(null);
            when(authBackendClient.getUserSessions(List.of(FIRST_USER_ID))).thenThrow(failure);

            assertThrows(UserDataUnavailableException.class, () -> resolver.getUserInfoByIds(List.of(FIRST_USER_ID)));
        }
    }

    @Nested
    class EvictUserInfo {

        @Test
        void shouldCompleteWithoutBackendCallsWhenUserInfoIsEvicted() {
            resolver.evictUserInfo(FIRST_USER_ID);

            verifyNoInteractions(authBackendClient, cacheManager, cache);
        }
    }

    private FeignException feignFailure(int status) {
        FeignException exception = mock(FeignException.class);
        when(exception.status()).thenReturn(status);
        return exception;
    }
}
