package com.finovara.securitymonitoring.accountchange.service;

import com.finovara.contracts.mainaccount.activity.model.AccountChangeActivityType;
import com.finovara.contracts.securitymonitoring.model.RiskTriggerType;
import com.finovara.securitymonitoring.accountchange.config.AccountChangeRiskProperties;
import com.finovara.securitymonitoring.accountchange.model.AccountChangeProfile;
import com.finovara.securitymonitoring.riskengine.dto.RiskContext;
import com.finovara.contracts.securitymonitoring.model.RiskRule;
import com.finovara.contracts.securitymonitoring.dto.TriggeredRule;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AccountChangeRiskServiceTest {

    @Mock
    private AccountChangeRiskProperties properties;

    @InjectMocks
    private AccountChangeRiskService accountChangeRiskService;

    private RiskContext context;
    private AccountChangeProfile profile;

    @BeforeEach
    void setUp() {
        context = mock(RiskContext.class);
        profile = mock(AccountChangeProfile.class);
    }

    @Nested
    class Evaluate {

        @Test
        void shouldReturnEmptyListWhenProfileIsNull() {
            when(context.accountChangeProfile()).thenReturn(null);

            List<TriggeredRule> result = accountChangeRiskService.evaluate(context);

            assertTrue(result.isEmpty());
        }

        @Test
        void shouldReturnEmptyListWhenNoRulesTriggered() {
            when(context.accountChangeProfile()).thenReturn(profile);
            when(context.triggerType()).thenReturn(RiskTriggerType.PASSWORD_CHANGED);
            when(profile.getLastPasswordChangeAt()).thenReturn(null);
            when(profile.getCreatedAt()).thenReturn(null);

            List<TriggeredRule> result = accountChangeRiskService.evaluate(context);

            assertTrue(result.isEmpty());
        }

        @Test
        void shouldTriggerRepeatChangeRuleWhenLastSameChangeWithinWindow() {
            when(context.accountChangeProfile()).thenReturn(profile);
            when(context.triggerType()).thenReturn(RiskTriggerType.PASSWORD_CHANGED);
            when(profile.getLastPasswordChangeAt()).thenReturn(LocalDateTime.now().minusMinutes(2));
            when(profile.getCreatedAt()).thenReturn(null);
            when(properties.getRepeatChangeMinutes()).thenReturn(10L);
            when(properties.getRepeatChangePoints()).thenReturn(15);

            List<TriggeredRule> result = accountChangeRiskService.evaluate(context);

            assertEquals(1, result.size());
            assertEquals(RiskRule.REPEAT_CHANGE, result.get(0).rule());
            assertEquals(15, result.get(0).points());
        }

        @Test
        void shouldNotTriggerRepeatChangeRuleWhenLastSameChangeOutsideWindow() {
            when(context.accountChangeProfile()).thenReturn(profile);
            when(context.triggerType()).thenReturn(RiskTriggerType.PASSWORD_CHANGED);
            when(profile.getLastPasswordChangeAt()).thenReturn(LocalDateTime.now().minusMinutes(30));
            when(profile.getCreatedAt()).thenReturn(null);
            when(properties.getRepeatChangeMinutes()).thenReturn(10L);

            List<TriggeredRule> result = accountChangeRiskService.evaluate(context);

            assertTrue(result.isEmpty());
        }

        @Test
        void shouldNotTriggerRepeatChangeRuleWhenNoLastChangeOfType() {
            when(context.accountChangeProfile()).thenReturn(profile);
            when(context.triggerType()).thenReturn(RiskTriggerType.EMAIL_CHANGED);
            when(profile.getLastEmailChangeAt()).thenReturn(null);
            when(profile.getCreatedAt()).thenReturn(null);

            List<TriggeredRule> result = accountChangeRiskService.evaluate(context);

            assertTrue(result.isEmpty());
        }

        @Test
        void shouldNotTriggerAccountChangeRulesForLoginEvenWhenNewAccountCriteriaAreMet() {
            AccountChangeProfile qualifyingProfile = AccountChangeProfile.builder()
                    .createdAt(LocalDateTime.now().minusDays(1))
                    .totalChangeCount(10L)
                    .build();
            when(context.accountChangeProfile()).thenReturn(qualifyingProfile);
            when(context.triggerType()).thenReturn(RiskTriggerType.LOGIN);

            List<TriggeredRule> result = accountChangeRiskService.evaluate(context);

            assertTrue(result.isEmpty());
        }

        @Test
        void shouldReadLastEmailChangeAtWhenTriggerTypeIsEmailChanged() {
            when(context.accountChangeProfile()).thenReturn(profile);
            when(context.triggerType()).thenReturn(RiskTriggerType.EMAIL_CHANGED);
            when(profile.getLastEmailChangeAt()).thenReturn(LocalDateTime.now().minusMinutes(1));
            when(profile.getCreatedAt()).thenReturn(null);
            when(properties.getRepeatChangeMinutes()).thenReturn(5L);
            when(properties.getRepeatChangePoints()).thenReturn(20);

            List<TriggeredRule> result = accountChangeRiskService.evaluate(context);

            assertEquals(1, result.size());
            assertEquals(RiskRule.REPEAT_CHANGE, result.get(0).rule());
        }

        @Test
        void shouldReadLastUsernameChangeAtWhenTriggerTypeIsUsernameChanged() {
            when(context.accountChangeProfile()).thenReturn(profile);
            when(context.triggerType()).thenReturn(RiskTriggerType.USERNAME_CHANGED);
            when(profile.getLastUsernameChangeAt()).thenReturn(LocalDateTime.now().minusMinutes(1));
            when(profile.getCreatedAt()).thenReturn(null);
            when(properties.getRepeatChangeMinutes()).thenReturn(5L);
            when(properties.getRepeatChangePoints()).thenReturn(20);

            List<TriggeredRule> result = accountChangeRiskService.evaluate(context);

            assertTrue(result.stream().anyMatch(rule -> rule.rule() == RiskRule.REPEAT_CHANGE));
        }

        @Test
        void shouldReadLastProfileImageChangeAtWhenTriggerTypeIsProfileImageChanged() {
            when(context.accountChangeProfile()).thenReturn(profile);
            when(context.triggerType()).thenReturn(RiskTriggerType.PROFILE_IMAGE_CHANGED);
            when(profile.getLastProfileImageChangeAt()).thenReturn(LocalDateTime.now().minusMinutes(1));
            when(profile.getCreatedAt()).thenReturn(null);
            when(properties.getRepeatChangeMinutes()).thenReturn(5L);
            when(properties.getRepeatChangePoints()).thenReturn(20);

            List<TriggeredRule> result = accountChangeRiskService.evaluate(context);

            assertTrue(result.stream().anyMatch(rule -> rule.rule() == RiskRule.REPEAT_CHANGE));
        }

        @Test
        void shouldTriggerIdentityRepaintRuleWhenConditionsMet() {
            when(context.accountChangeProfile()).thenReturn(profile);
            when(context.triggerType()).thenReturn(RiskTriggerType.USERNAME_CHANGED);
            when(profile.getLastUsernameChangeAt()).thenReturn(null);
            when(profile.getLastChangeType()).thenReturn(AccountChangeActivityType.PASSWORD_CHANGED);
            when(profile.getLastChangeAt()).thenReturn(LocalDateTime.now().minusMinutes(3));
            when(profile.getCreatedAt()).thenReturn(null);
            when(properties.getIdentityChangeMinutes()).thenReturn(15L);
            when(properties.getIdentityChangePoints()).thenReturn(25);

            List<TriggeredRule> result = accountChangeRiskService.evaluate(context);

            assertEquals(1, result.size());
            assertEquals(RiskRule.IDENTITY_REPAINT, result.get(0).rule());
            assertEquals(25, result.get(0).points());
        }

        @Test
        void shouldTriggerIdentityRepaintRuleWhenLastChangeTypeIsEmailChanged() {
            when(context.accountChangeProfile()).thenReturn(profile);
            when(context.triggerType()).thenReturn(RiskTriggerType.PROFILE_IMAGE_CHANGED);
            when(profile.getLastProfileImageChangeAt()).thenReturn(null);
            when(profile.getLastChangeType()).thenReturn(AccountChangeActivityType.EMAIL_CHANGED);
            when(profile.getLastChangeAt()).thenReturn(LocalDateTime.now().minusMinutes(3));
            when(profile.getCreatedAt()).thenReturn(null);
            when(properties.getIdentityChangeMinutes()).thenReturn(15L);
            when(properties.getIdentityChangePoints()).thenReturn(25);

            List<TriggeredRule> result = accountChangeRiskService.evaluate(context);

            assertTrue(result.stream().anyMatch(rule -> rule.rule() == RiskRule.IDENTITY_REPAINT));
        }

        @Test
        void shouldNotTriggerIdentityRepaintWhenTriggerTypeIsNotIdentityChange() {
            when(context.accountChangeProfile()).thenReturn(profile);
            when(context.triggerType()).thenReturn(RiskTriggerType.PASSWORD_CHANGED);
            when(profile.getLastPasswordChangeAt()).thenReturn(null);
            when(profile.getCreatedAt()).thenReturn(null);

            List<TriggeredRule> result = accountChangeRiskService.evaluate(context);

            assertTrue(result.isEmpty());
        }

        @Test
        void shouldNotTriggerIdentityRepaintWhenLastChangeTypeIsNotCredential() {
            when(context.accountChangeProfile()).thenReturn(profile);
            when(context.triggerType()).thenReturn(RiskTriggerType.USERNAME_CHANGED);
            when(profile.getLastUsernameChangeAt()).thenReturn(null);
            when(profile.getLastChangeType()).thenReturn(AccountChangeActivityType.PROFILE_IMG_CHANGED);
            when(profile.getCreatedAt()).thenReturn(null);

            List<TriggeredRule> result = accountChangeRiskService.evaluate(context);

            assertTrue(result.isEmpty());
        }

        @Test
        void shouldNotTriggerIdentityRepaintWhenLastChangeAtIsNull() {
            when(context.accountChangeProfile()).thenReturn(profile);
            when(context.triggerType()).thenReturn(RiskTriggerType.USERNAME_CHANGED);
            when(profile.getLastUsernameChangeAt()).thenReturn(null);
            when(profile.getLastChangeType()).thenReturn(AccountChangeActivityType.PASSWORD_CHANGED);
            when(profile.getLastChangeAt()).thenReturn(null);
            when(profile.getCreatedAt()).thenReturn(null);

            List<TriggeredRule> result = accountChangeRiskService.evaluate(context);

            assertTrue(result.isEmpty());
        }

        @Test
        void shouldNotTriggerIdentityRepaintWhenOutsideWindow() {
            when(context.accountChangeProfile()).thenReturn(profile);
            when(context.triggerType()).thenReturn(RiskTriggerType.USERNAME_CHANGED);
            when(profile.getLastUsernameChangeAt()).thenReturn(null);
            when(profile.getLastChangeType()).thenReturn(AccountChangeActivityType.PASSWORD_CHANGED);
            when(profile.getLastChangeAt()).thenReturn(LocalDateTime.now().minusMinutes(60));
            when(profile.getCreatedAt()).thenReturn(null);
            when(properties.getIdentityChangeMinutes()).thenReturn(15L);

            List<TriggeredRule> result = accountChangeRiskService.evaluate(context);

            assertTrue(result.isEmpty());
        }

        @Test
        void shouldTriggerNewAccountManyChangesRuleWhenConditionsMet() {
            when(context.accountChangeProfile()).thenReturn(profile);
            when(context.triggerType()).thenReturn(RiskTriggerType.PASSWORD_CHANGED);
            when(profile.getLastPasswordChangeAt()).thenReturn(null);
            when(profile.getCreatedAt()).thenReturn(LocalDateTime.now().minusDays(1));
            when(profile.getTotalChangeCount()).thenReturn(10L);
            when(properties.getNewAccountDays()).thenReturn(7L);
            when(properties.getNewAccountChangeCount()).thenReturn(5L);
            when(properties.getNewAccountPoints()).thenReturn(30);

            List<TriggeredRule> result = accountChangeRiskService.evaluate(context);

            assertEquals(1, result.size());
            assertEquals(RiskRule.NEW_ACCOUNT_MANY_CHANGES, result.get(0).rule());
            assertEquals(30, result.get(0).points());
        }

        @Test
        void shouldTriggerNewAccountRuleWhenChangeCountExactlyMeetsThreshold() {
            when(context.accountChangeProfile()).thenReturn(profile);
            when(context.triggerType()).thenReturn(RiskTriggerType.PASSWORD_CHANGED);
            when(profile.getLastPasswordChangeAt()).thenReturn(null);
            when(profile.getCreatedAt()).thenReturn(LocalDateTime.now().minusDays(1));
            when(profile.getTotalChangeCount()).thenReturn(5L);
            when(properties.getNewAccountDays()).thenReturn(7L);
            when(properties.getNewAccountChangeCount()).thenReturn(5L);
            when(properties.getNewAccountPoints()).thenReturn(30);

            List<TriggeredRule> result = accountChangeRiskService.evaluate(context);

            assertTrue(result.stream().anyMatch(rule -> rule.rule() == RiskRule.NEW_ACCOUNT_MANY_CHANGES));
        }

        @Test
        void shouldNotTriggerNewAccountRuleWhenCreatedAtIsNull() {
            when(context.accountChangeProfile()).thenReturn(profile);
            when(context.triggerType()).thenReturn(RiskTriggerType.PASSWORD_CHANGED);
            when(profile.getLastPasswordChangeAt()).thenReturn(null);
            when(profile.getCreatedAt()).thenReturn(null);

            List<TriggeredRule> result = accountChangeRiskService.evaluate(context);

            assertTrue(result.isEmpty());
        }

        @Test
        void shouldNotTriggerNewAccountRuleWhenOutsideWindow() {
            when(context.accountChangeProfile()).thenReturn(profile);
            when(context.triggerType()).thenReturn(RiskTriggerType.PASSWORD_CHANGED);
            when(profile.getLastPasswordChangeAt()).thenReturn(null);
            when(profile.getCreatedAt()).thenReturn(LocalDateTime.now().minusDays(30));
            when(properties.getNewAccountDays()).thenReturn(7L);

            List<TriggeredRule> result = accountChangeRiskService.evaluate(context);

            assertTrue(result.isEmpty());
        }

        @Test
        void shouldNotTriggerNewAccountRuleWhenChangeCountBelowThreshold() {
            when(context.accountChangeProfile()).thenReturn(profile);
            when(context.triggerType()).thenReturn(RiskTriggerType.PASSWORD_CHANGED);
            when(profile.getLastPasswordChangeAt()).thenReturn(null);
            when(profile.getCreatedAt()).thenReturn(LocalDateTime.now().minusDays(1));
            when(profile.getTotalChangeCount()).thenReturn(2L);
            when(properties.getNewAccountDays()).thenReturn(7L);
            when(properties.getNewAccountChangeCount()).thenReturn(5L);

            List<TriggeredRule> result = accountChangeRiskService.evaluate(context);

            assertTrue(result.isEmpty());
        }

        @Test
        void shouldTriggerAllThreeRulesWhenAllConditionsMet() {
            when(context.accountChangeProfile()).thenReturn(profile);
            when(context.triggerType()).thenReturn(RiskTriggerType.USERNAME_CHANGED);
            when(profile.getLastUsernameChangeAt()).thenReturn(LocalDateTime.now().minusMinutes(2));
            when(profile.getLastChangeType()).thenReturn(AccountChangeActivityType.PASSWORD_CHANGED);
            when(profile.getLastChangeAt()).thenReturn(LocalDateTime.now().minusMinutes(3));
            when(profile.getCreatedAt()).thenReturn(LocalDateTime.now().minusDays(1));
            when(profile.getTotalChangeCount()).thenReturn(10L);
            when(properties.getRepeatChangeMinutes()).thenReturn(10L);
            when(properties.getRepeatChangePoints()).thenReturn(15);
            when(properties.getIdentityChangeMinutes()).thenReturn(15L);
            when(properties.getIdentityChangePoints()).thenReturn(25);
            when(properties.getNewAccountDays()).thenReturn(7L);
            when(properties.getNewAccountChangeCount()).thenReturn(5L);
            when(properties.getNewAccountPoints()).thenReturn(30);

            List<TriggeredRule> result = accountChangeRiskService.evaluate(context);

            assertEquals(3, result.size());
            assertEquals(
                    Set.of(RiskRule.REPEAT_CHANGE, RiskRule.IDENTITY_REPAINT, RiskRule.NEW_ACCOUNT_MANY_CHANGES),
                    result.stream().map(TriggeredRule::rule).collect(java.util.stream.Collectors.toSet()));
        }
    }
}