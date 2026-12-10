package com.finovara.financeservice.wallet.service;

import com.finovara.contracts.exception.notfound.RequestedEntityNotFoundException;
import com.finovara.contracts.mainaccount.activity.event.wallet.WalletStatusActivityEvent;
import com.finovara.contracts.mainaccount.activity.model.TransactionType;
import com.finovara.contracts.mainaccount.activity.model.WalletTransactionReason;
import com.finovara.contracts.mainaccount.transaction.event.wallet.WalletBalanceChangedEvent;
import com.finovara.contracts.outbox.OutboxService;
import com.finovara.contracts.user.datadeletable.UserDataDeletable;
import com.finovara.financeservice.util.wallet.WalletManagerService;
import com.finovara.financeservice.wallet.dto.WalletDto;
import com.finovara.financeservice.wallet.dto.WalletResponse;
import com.finovara.financeservice.wallet.model.Wallet;
import com.finovara.financeservice.wallet.repository.WalletRepository;
import com.finovara.financeservice.wallet.reservation.dto.FundReservationDto;
import com.finovara.financeservice.wallet.reservation.repository.FundReservationRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class WalletService implements UserDataDeletable {

    private final WalletRepository walletRepository;
    private final WalletCreationWriter walletCreationWriter;
    private final WalletManagerService walletManagerService;
    private final FundReservationRepository fundReservationRepository;
    private final OutboxService outboxService;

    @Transactional
    @CacheEvict(value = "wallet:user", key = "#userId")
    public WalletDto addBalanceToWallet(Long userId, BigDecimal amount, TransactionType type, WalletTransactionReason reason) {
        Wallet wallet = walletManagerService.getWalletForUpdateOrThrow(userId);

        wallet.deposit(amount);
        publishStatusChange(userId, wallet, type, reason, amount);
        log.info("Adding balance to wallet for userId: {}", userId);

        return returnNewWalletDto(userId, wallet);
    }

    @Transactional
    @CacheEvict(value = "wallet:user", key = "#userId")
    public WalletDto removeBalanceFromWallet(Long userId, BigDecimal amount, TransactionType type, WalletTransactionReason reason) {
        Wallet wallet = walletManagerService.getWalletForUpdateOrThrow(userId);

        BigDecimal previousBalance = wallet.getBalance();
        wallet.withdraw(amount);
        publishStatusChange(userId, wallet, type, reason, amount);
        log.info("Withdrawing balance from wallet for userId: {}", userId);

        outboxService.save("Wallet", wallet.getId().toString(), "wallet.balance-changed",
                new WalletBalanceChangedEvent(userId, previousBalance, wallet.getBalance(), LocalDateTime.now()));

        return returnNewWalletDto(userId, wallet);
    }

    public void publishStatusChange(Long userId, Wallet wallet, TransactionType type, WalletTransactionReason reason, BigDecimal amount) {
        outboxService.save("Wallet", wallet.getId().toString(), "wallet-status.changed",
                new WalletStatusActivityEvent(userId, type, reason, amount, LocalDateTime.now()));
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void lockWalletForUpdate(Long userId) {
        walletManagerService.getWalletForUpdateOrThrow(userId);
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void lockWalletsForUpdate(List<Long> userIds) {
        if (userIds.isEmpty()) {
            return;
        }
        List<Wallet> wallets = walletRepository.findAllByUserIdInForUpdate(userIds);
        if (wallets.size() != userIds.size()) {
            throw new RequestedEntityNotFoundException("Wallet not found for one or more users");
        }
    }

    @Cacheable(value = "wallet:user", key = "#userId")
    public WalletResponse getWalletWithReservations(Long userId) {
        Wallet wallet = walletManagerService.findWalletByUserId(userId).orElseGet(() -> createWalletOrLoadConcurrent(userId));

        BigDecimal available = wallet.getBalance().subtract(wallet.getReservedAmount());

        List<FundReservationDto> reservations = fundReservationRepository.findAllByWalletId(wallet.getId())
                .stream()
                .map(fundReservation -> new FundReservationDto(fundReservation.getId(), fundReservation.getCategory(), fundReservation.getAmount(), null)).toList();

        return new WalletResponse(wallet.getId(), userId, wallet.getBalance(), wallet.getReservedAmount(), available, reservations);
    }

    private Wallet createWalletOrLoadConcurrent(Long userId) {
        try {
            return walletCreationWriter.create(userId);
        } catch (DataIntegrityViolationException exception) {
            return walletManagerService.findWalletByUserId(userId).orElseThrow(() -> exception);
        }
    }

    @Override
    @Transactional
    @CacheEvict(value = "wallet:user", key = "#userId")
    public void deleteByUserId(Long userId) {
        Wallet wallet = walletManagerService.getWalletForUpdateOrThrow(userId);
        walletRepository.delete(wallet);
        log.info("Deleted wallet for userId={}", userId);
    }

    private WalletDto returnNewWalletDto(Long userId, Wallet wallet) {
        BigDecimal available = wallet.getBalance().subtract(wallet.getReservedAmount());
        return new WalletDto(wallet.getId(), userId, wallet.getBalance(), wallet.getReservedAmount(), available);
    }
}
