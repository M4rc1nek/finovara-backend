package com.finovara.activitylogservice.activitylog.consumer;

import com.finovara.activitylogservice.activitylog.mainaccount.expense.service.ExpenseActivityService;
import com.finovara.activitylogservice.activitylog.mainaccount.limit.service.LimitActivityService;
import com.finovara.activitylogservice.activitylog.mainaccount.piggybank.service.PiggyBankActivityService;
import com.finovara.activitylogservice.activitylog.mainaccount.revenue.service.RevenueActivityService;
import com.finovara.activitylogservice.activitylog.mainaccount.secure.accountchange.activity.service.AccountChangeActivityService;
import com.finovara.activitylogservice.activitylog.mainaccount.secure.login.activity.service.LoginActivityService;
import com.finovara.activitylogservice.activitylog.mainaccount.settings.service.SettingsActivityService;
import com.finovara.activitylogservice.activitylog.mainaccount.sharedaccount.service.SharedAccountChangeHistoryActivityService;
import com.finovara.activitylogservice.activitylog.mainaccount.wallet.service.WalletStatusActivityService;
import com.finovara.activitylogservice.activitylog.util.UserSessionResolver;
import com.finovara.activitylogservice.cache.evict.ActivityCache;
import com.finovara.activitylogservice.cache.evict.EvictActivityCacheService;
import com.finovara.contracts.mainaccount.activity.event.expense.ExpenseActivityEvent;
import com.finovara.contracts.mainaccount.activity.event.limit.LimitActivityEvent;
import com.finovara.contracts.mainaccount.activity.event.piggybank.PiggyBankActivityEvent;
import com.finovara.contracts.mainaccount.activity.event.piggybank.PiggyBankEditActivityEvent;
import com.finovara.contracts.mainaccount.activity.event.revenue.RevenueActivityEvent;
import com.finovara.contracts.mainaccount.activity.event.secure.accountchange.activity.AccountChangeActivityEvent;
import com.finovara.contracts.mainaccount.activity.event.secure.login.activity.LoginActivityEvent;
import com.finovara.contracts.mainaccount.activity.event.settings.SettingsActivityEvent;
import com.finovara.contracts.mainaccount.activity.event.sharedaccount.SharedAccountChangeHistoryActivityEvent;
import com.finovara.contracts.mainaccount.activity.event.wallet.WalletStatusActivityEvent;
import com.finovara.contracts.mainaccount.activity.model.AccountChangeActivityType;
import com.finovara.contracts.mainaccount.activity.model.ExpenseActivityType;
import com.finovara.contracts.mainaccount.activity.model.LimitActivityType;
import com.finovara.contracts.mainaccount.activity.model.LoginActivityStatus;
import com.finovara.contracts.mainaccount.activity.model.PiggyBankActivityType;
import com.finovara.contracts.mainaccount.activity.model.RevenueActivityType;
import com.finovara.contracts.mainaccount.activity.model.SettingActivityStatus;
import com.finovara.contracts.mainaccount.activity.model.SettingType;
import com.finovara.contracts.mainaccount.activity.model.SharedAccountChangeHistoryActivityType;
import com.finovara.contracts.mainaccount.activity.model.TransactionType;
import com.finovara.contracts.mainaccount.activity.model.WalletTransactionReason;
import com.finovara.contracts.user.datadeletable.UserDataDeletable;
import com.finovara.contracts.user.event.account.UserAccountDeletedEvent;
import com.finovara.contracts.util.PeriodType;
import com.finovara.contracts.util.model.ExpenseCategory;
import com.finovara.contracts.util.model.PiggyBankGoalType;
import com.finovara.contracts.util.model.RevenueCategory;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

@ExtendWith(MockitoExtension.class)
class ActivityConsumersTest {

    private static final Long USER_ID = 1L;
    private static final BigDecimal AMOUNT = new BigDecimal("10.00");
    private static final LocalDateTime OCCURRED_AT = LocalDateTime.of(2026, 5, 25, 17, 0);

    @Mock
    private SettingsActivityService settingsActivityService;

    @Mock
    private RevenueActivityService revenueActivityService;

    @Mock
    private PiggyBankActivityService piggyBankActivityService;

    @Mock
    private LoginActivityService loginActivityService;

    @Mock
    private LimitActivityService limitActivityService;

    @Mock
    private ExpenseActivityService expenseActivityService;

    @Mock
    private AccountChangeActivityService accountChangeActivityService;

    @Mock
    private SharedAccountChangeHistoryActivityService sharedAccountChangeHistoryActivityService;

    @Mock
    private WalletStatusActivityService walletStatusActivityService;

    @Mock
    private EvictActivityCacheService evictActivityCacheService;

    @Mock
    private UserSessionResolver userSessionResolver;

    @Mock
    private UserDataDeletable userDataDeletable;

    @InjectMocks
    private ActivityConsumers activityConsumers;

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(activityConsumers, "deletableServices", List.of(userDataDeletable));
    }

    @Nested
    class HandleSettings {

        @Test
        void shouldDelegateSettingsEventToService() {
            SettingsActivityEvent event = new SettingsActivityEvent(USER_ID, SettingType.PIGGY_BANK_ROUND_UP, SettingActivityStatus.ENABLED, OCCURRED_AT);

            activityConsumers.handleSettings(event);

            verify(settingsActivityService).handleEvent(event);
            verifyNoInteractions(evictActivityCacheService, userSessionResolver);
        }
    }

    @Nested
    class HandleRevenue {

        @Test
        void shouldDelegateRevenueEventAndEvictItsCache() {
            RevenueActivityEvent event = new RevenueActivityEvent(USER_ID, RevenueActivityType.ADDED_REVENUE, AMOUNT, RevenueCategory.SALARY, null, null, OCCURRED_AT);

            activityConsumers.handleRevenue(event);

            verify(revenueActivityService).handleEvent(event);
            verify(evictActivityCacheService).evict(ActivityCache.REVENUE, USER_ID);
        }
    }

    @Nested
    class HandlePiggyBank {

        @Test
        void shouldDelegatePiggyBankEventAndEvictItsCache() {
            PiggyBankActivityEvent event = new PiggyBankActivityEvent(USER_ID, PiggyBankActivityType.ADDED_PIGGY_BANK, "Gift fund", PiggyBankGoalType.GIFTS, new BigDecimal("100.00"), null, null, OCCURRED_AT);

            activityConsumers.handlePiggyBank(event);

            verify(piggyBankActivityService).handleEvent(event);
            verify(evictActivityCacheService).evict(ActivityCache.PIGGY_BANK, USER_ID);
        }
    }

    @Nested
    class HandleEditPiggyBank {

        @Test
        void shouldDelegatePiggyBankEditEventAndEvictItsCache() {
            PiggyBankEditActivityEvent event = new PiggyBankEditActivityEvent(USER_ID, PiggyBankActivityType.EDITED_PIGGY_BANK,
                    "Gift fund", "Health", PiggyBankGoalType.HEALTH, PiggyBankGoalType.GIFTS, new BigDecimal("100.00"),
                    new BigDecimal("300.00"), OCCURRED_AT);

            activityConsumers.handleEditPiggyBank(event);

            verify(piggyBankActivityService).handleEditEvent(event);
            verify(evictActivityCacheService).evict(ActivityCache.PIGGY_BANK, USER_ID);
        }
    }

    @Nested
    class HandlePiggyBankTransaction {

        @Test
        void shouldDelegatePiggyBankTransactionAndEvictItsCache() {
            PiggyBankActivityEvent event = new PiggyBankActivityEvent(USER_ID, PiggyBankActivityType.AMOUNT_ADDED_TO_PIGGY_BANK_DIRECTLY, "Gift fund", PiggyBankGoalType.GIFTS, new BigDecimal("100.00"), new BigDecimal("50.00"), null, OCCURRED_AT);

            activityConsumers.handlePiggyBankTransaction(event);

            verify(piggyBankActivityService).handleEvent(event);
            verify(evictActivityCacheService).evict(ActivityCache.PIGGY_BANK, USER_ID);
        }
    }

    @Nested
    class HandleLogin {

        @Test
        void shouldDelegateLoginEventToService() {
            LoginActivityEvent event = new LoginActivityEvent(USER_ID, LoginActivityStatus.SUCCESSFUL, "Firefox", "127.0.0.1", "Localhost", OCCURRED_AT);

            activityConsumers.handleLogin(event);

            verify(loginActivityService).handleEvent(event);
            verifyNoInteractions(evictActivityCacheService, userSessionResolver);
        }
    }

    @Nested
    class HandleLimit {

        @Test
        void shouldDelegateLimitEventAndEvictItsCache() {
            LimitActivityEvent event = new LimitActivityEvent(USER_ID, LimitActivityType.ADDED_LIMIT, PeriodType.DAILY.name(), AMOUNT, null, OCCURRED_AT);

            activityConsumers.handleLimit(event);

            verify(limitActivityService).handleEvent(event);
            verify(evictActivityCacheService).evict(ActivityCache.LIMIT, USER_ID);
        }
    }

    @Nested
    class HandleExpense {

        @Test
        void shouldDelegateExpenseEventAndEvictItsCache() {
            ExpenseActivityEvent event = new ExpenseActivityEvent(USER_ID, ExpenseActivityType.ADDED_EXPENSE, AMOUNT, ExpenseCategory.FOOD, null, null, OCCURRED_AT);

            activityConsumers.handleExpense(event);

            verify(expenseActivityService).handleEvent(event);
            verify(evictActivityCacheService).evict(ActivityCache.EXPENSE, USER_ID);
        }
    }

    @Nested
    class HandleWalletStatus {

        @Test
        void shouldDelegateWalletStatusEventAndEvictItsCache() {
            WalletStatusActivityEvent event = new WalletStatusActivityEvent(USER_ID, TransactionType.WITHDRAWAL,
                    WalletTransactionReason.EXPENSE, AMOUNT, OCCURRED_AT);

            activityConsumers.handleWalletStatus(event);

            verify(walletStatusActivityService).handleEvent(event);
            verify(evictActivityCacheService).evict(ActivityCache.WALLET_STATUS, USER_ID);
        }
    }

    @Nested
    class HandleAccountChanges {

        @Test
        void shouldDelegateAccountChangeAndEvictSharedAccountCaches() {
            AccountChangeActivityEvent event = new AccountChangeActivityEvent(USER_ID, AccountChangeActivityType.PASSWORD_CHANGED,
                    "Firefox", "127.0.0.1", "Localhost", OCCURRED_AT);

            activityConsumers.handleAccountChanges(event);

            verify(accountChangeActivityService).handleEvent(event);
            verify(evictActivityCacheService).evict(ActivityCache.SHARED_ACCOUNT_ACTIVITY_LOG, USER_ID);
            verify(userSessionResolver).evictUserInfo(USER_ID);
        }
    }

    @Nested
    class HandleSharedAccount {

        @Test
        void shouldDelegateSharedAccountEventToService() {
            SharedAccountChangeHistoryActivityEvent event = new SharedAccountChangeHistoryActivityEvent(USER_ID,
                    SharedAccountChangeHistoryActivityType.ACCEPTED_INVITATION, null, "John", "example@gmail.com", OCCURRED_AT);

            activityConsumers.handleSharedAccount(event);

            verify(sharedAccountChangeHistoryActivityService).handleEvent(event);
            verifyNoInteractions(evictActivityCacheService, userSessionResolver);
        }
    }

    @Nested
    class HandleAccountDeleted {

        @Test
        void shouldDeleteUserDataAndEvictAllUserCaches() {
            UserAccountDeletedEvent event = new UserAccountDeletedEvent(USER_ID);

            activityConsumers.handleAccountDeleted(event);

            verify(userDataDeletable).deleteByUserId(USER_ID);
            verify(evictActivityCacheService).evictAllForUser(USER_ID);
        }
    }
}
