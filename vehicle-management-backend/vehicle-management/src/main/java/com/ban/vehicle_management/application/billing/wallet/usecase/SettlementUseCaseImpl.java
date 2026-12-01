package com.ban.vehicle_management.application.billing.wallet.usecase;

import com.ban.vehicle_management.application.billing.invoice.port.out.InvoicePortOut;
import com.ban.vehicle_management.application.billing.payment.port.out.PaymentPortOut;
import com.ban.vehicle_management.application.billing.platformfee.port.in.PlatformFeeResolverPortIn;
import com.ban.vehicle_management.application.billing.platformfee.port.out.PlatformFeeAssessmentPortOut;
import com.ban.vehicle_management.application.billing.wallet.authorization.WalletAccessGuard;
import com.ban.vehicle_management.application.billing.wallet.port.in.SettlementPortIn;
import com.ban.vehicle_management.application.billing.wallet.port.out.LedgerPortOut;
import com.ban.vehicle_management.application.billing.wallet.port.out.SettlementPortOut;
import com.ban.vehicle_management.application.billing.wallet.port.out.WalletPortOut;
import com.ban.vehicle_management.application.catalog.voucher.port.out.VoucherPortOut;
import com.ban.vehicle_management.application.iam.account.port.in.CurrentAccountPortIn;
import com.ban.vehicle_management.application.iam.organization.port.out.OrganizationPortOut;
import com.ban.vehicle_management.domain.billing.invoice.model.Invoice;
import com.ban.vehicle_management.domain.billing.payment.model.Payment;
import com.ban.vehicle_management.domain.billing.platformfee.model.PlatformFeeResolution;
import com.ban.vehicle_management.domain.billing.platformfee.model.PlatformFeeAssessment;
import com.ban.vehicle_management.domain.billing.platformfee.policy.InvoicePurposePlatformFeePolicy;
import com.ban.vehicle_management.domain.billing.platformfee.policy.PlatformFeeAssessmentPolicy;
import com.ban.vehicle_management.domain.billing.wallet.model.FinancialTransaction;
import com.ban.vehicle_management.domain.billing.wallet.model.LedgerAccount;
import com.ban.vehicle_management.domain.billing.wallet.model.LedgerEntry;
import com.ban.vehicle_management.domain.billing.wallet.model.PayoutRequest;
import com.ban.vehicle_management.domain.billing.wallet.model.RevenueAllocation;
import com.ban.vehicle_management.domain.billing.wallet.model.RevenueAllocationReversal;
import com.ban.vehicle_management.domain.billing.wallet.model.RevenueAllocationReversalTotals;
import com.ban.vehicle_management.domain.billing.wallet.model.VoucherFinancialTerm;
import com.ban.vehicle_management.domain.billing.wallet.model.Wallet;
import com.ban.vehicle_management.domain.billing.wallet.policy.LedgerPostingPolicy;
import com.ban.vehicle_management.domain.billing.wallet.policy.RevenueAllocationPolicy;
import com.ban.vehicle_management.domain.billing.wallet.policy.RevenueAllocationReversalPolicy;
import com.ban.vehicle_management.domain.billing.wallet.policy.FundCustodyPolicy;
import com.ban.vehicle_management.domain.billing.wallet.policy.WalletPolicy;
import com.ban.vehicle_management.shared.enumeration.billing.FinancialTransactionStatus;
import com.ban.vehicle_management.shared.enumeration.billing.FundCustody;
import com.ban.vehicle_management.shared.enumeration.billing.FinancialTransactionType;
import com.ban.vehicle_management.shared.enumeration.billing.LedgerAccountType;
import com.ban.vehicle_management.shared.enumeration.billing.LedgerEntrySide;
import com.ban.vehicle_management.shared.enumeration.billing.PayoutStatus;
import com.ban.vehicle_management.shared.enumeration.billing.PlatformFeeChargedTo;
import com.ban.vehicle_management.shared.enumeration.billing.PlatformFeeTransactionType;
import com.ban.vehicle_management.shared.enumeration.billing.RevenueAllocationStatus;
import com.ban.vehicle_management.shared.enumeration.billing.WalletPurpose;
import com.ban.vehicle_management.shared.exception.BadRequestException;
import com.ban.vehicle_management.shared.exception.ConflictException;
import com.ban.vehicle_management.shared.exception.NotFoundException;
import com.ban.vehicle_management.shared.utils.TextValidationUtils;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Phase 4: revenue allocation snapshot, 7-day settlement, payout with hold.
 */
@Service
public class SettlementUseCaseImpl implements SettlementPortIn {

    private final WalletPortOut walletPortOut;
    private final InvoicePortOut invoicePortOut;
    private final PaymentPortOut paymentPortOut;
    private final LedgerPortOut ledgerPortOut;
    private final SettlementPortOut settlementPortOut;
    private final OrganizationPortOut organizationPortOut;
    private final WalletAccessGuard walletAccessGuard;
    private final CurrentAccountPortIn currentAccountPortIn;
    private final PlatformFeeResolverPortIn platformFeeResolverPortIn;
    private final PlatformFeeAssessmentPortOut platformFeeAssessmentPortOut;
    private final VoucherPortOut voucherPortOut;
    private final int settlementDelayDays;
    private final RevenueAllocationPolicy allocationPolicy = new RevenueAllocationPolicy();
    private final RevenueAllocationReversalPolicy reversalPolicy = new RevenueAllocationReversalPolicy();
    private final LedgerPostingPolicy postingPolicy = new LedgerPostingPolicy();
    private final WalletPolicy walletPolicy = new WalletPolicy();
    private final InvoicePurposePlatformFeePolicy invoicePurposePlatformFeePolicy =
            new InvoicePurposePlatformFeePolicy();
    private final PlatformFeeAssessmentPolicy assessmentPolicy = new PlatformFeeAssessmentPolicy();
    private final FundCustodyPolicy fundCustodyPolicy = new FundCustodyPolicy();

    public SettlementUseCaseImpl(
            WalletPortOut walletPortOut,
            InvoicePortOut invoicePortOut,
            PaymentPortOut paymentPortOut,
            LedgerPortOut ledgerPortOut,
            SettlementPortOut settlementPortOut,
            OrganizationPortOut organizationPortOut,
            WalletAccessGuard walletAccessGuard,
            CurrentAccountPortIn currentAccountPortIn,
            PlatformFeeResolverPortIn platformFeeResolverPortIn,
            PlatformFeeAssessmentPortOut platformFeeAssessmentPortOut,
            VoucherPortOut voucherPortOut,
            @Value("${app.wallet.settlement-delay-days:7}") int settlementDelayDays) {
        this.walletPortOut = walletPortOut;
        this.invoicePortOut = invoicePortOut;
        this.paymentPortOut = paymentPortOut;
        this.ledgerPortOut = ledgerPortOut;
        this.settlementPortOut = settlementPortOut;
        this.organizationPortOut = organizationPortOut;
        this.walletAccessGuard = walletAccessGuard;
        this.currentAccountPortIn = currentAccountPortIn;
        this.platformFeeResolverPortIn = platformFeeResolverPortIn;
        this.platformFeeAssessmentPortOut = platformFeeAssessmentPortOut;
        this.voucherPortOut = voucherPortOut;
        this.settlementDelayDays = settlementDelayDays;
    }

    @Override
    @Transactional
    public RevenueAllocation allocateForWalletPayment(UUID paymentId, UUID voucherId) {
        currentAccountPortIn.requirePermission("WALLET_SETTLEMENT_PROCESS_ALL");
        return allocatePayment(paymentId, voucherId);
    }

    @Override
    @Transactional
    public RevenueAllocation allocateForCompletedPayment(UUID paymentId) {
        return allocatePayment(paymentId, null);
    }

    @Override
    @Transactional
    public PlatformFeeAssessment prepareAssessmentForCompletedPayment(UUID paymentId) {
        Payment payment = paymentPortOut.findByIdForUpdate(paymentId)
                .orElseThrow(() -> new NotFoundException("Payment not found"));
        Invoice invoice = invoicePortOut.findById(payment.getInvoiceId())
                .orElseThrow(() -> new NotFoundException("Invoice not found"));
        Instant appliedAt = payment.getPaidAt() == null ? Instant.now() : payment.getPaidAt();
        return resolveOrCreateAssessment(
                payment, invoice, resolveOrganizationId(invoice), appliedAt);
    }

    @Override
    @Transactional
    public RevenueAllocationReversal reverseForRefund(
            UUID originalPaymentId, UUID refundPaymentId, BigDecimal refundAmount) {
        var existing = settlementPortOut.findReversalByRefundPayment(refundPaymentId);
        if (existing.isPresent()) {
            return existing.get();
        }
        RevenueAllocation current = settlementPortOut.findAllocationByPayment(originalPaymentId)
                .orElseGet(() -> allocatePayment(originalPaymentId, null));
        RevenueAllocation allocation = settlementPortOut.findAllocationByIdForUpdate(
                        current.getRevenueAllocationId())
                .orElseThrow(() -> new NotFoundException("Revenue allocation not found"));
        existing = settlementPortOut.findReversalByRefundPayment(refundPaymentId);
        if (existing.isPresent()) {
            return existing.get();
        }
        RevenueAllocationReversalTotals prior = settlementPortOut.sumReversals(
                allocation.getRevenueAllocationId());
        RevenueAllocationReversal reversal = reversalPolicy.create(
                allocation, refundPaymentId, refundAmount, prior);
        BigDecimal receivableShortfall = reversePartnerWalletBalance(allocation, reversal);
        FinancialTransaction transaction = postReversalLedger(
                allocation, reversal, receivableShortfall);
        reversal.setFinancialTransactionId(transaction.getFinancialTransactionId());
        RevenueAllocationReversal saved = settlementPortOut.saveReversal(reversal);
        updateAssessmentReversalStatus(
                originalPaymentId,
                prior.refundAmount().add(reversal.getRefundAmount()),
                allocation.getCustomerPaidAmount());
        return saved;
    }

    private RevenueAllocation allocatePayment(UUID paymentId, UUID voucherId) {
        Payment payment = paymentPortOut.findByIdForUpdate(paymentId)
                .orElseThrow(() -> new NotFoundException("Payment not found"));
        var existing = settlementPortOut.findAllocationByPayment(paymentId);
        if (existing.isPresent()) {
            return existing.get();
        }
        Invoice invoice = invoicePortOut.findById(payment.getInvoiceId())
                .orElseThrow(() -> new NotFoundException("Invoice not found"));
        UUID organizationId = resolveOrganizationId(invoice);
        UUID resolvedVoucherId = resolveVoucherId(invoice, voucherId);
        Instant allocationTime = payment.getPaidAt() == null ? Instant.now() : payment.getPaidAt();
        VoucherFinancialTerm term = resolvedVoucherId == null ? null
                : settlementPortOut.findActiveTerm(resolvedVoucherId, allocationTime).orElse(null);
        PlatformFeeAssessment assessment = resolveOrCreateAssessment(
                payment, invoice, organizationId, allocationTime);
        RevenueAllocation allocation = allocationPolicy.allocateWithPlatformFeeAmount(
                paymentId, invoice.getInvoiceId(), invoice.getParkingLotId(), organizationId, resolvedVoucherId,
                invoice.getAmount(), invoice.getDiscountAmount(), invoice.getFinalAmount(),
                assessment.getTotalFeeAmount(), BigDecimal.ZERO, term, settlementDelayDays,
                payment.getPaidAt(), assessment.getFundCustody());

        // Partner wallet pending increases; ledger mirrors revenue split.
        if (organizationId != null && allocation.getPartnerPayableAmount().compareTo(BigDecimal.ZERO) > 0) {
            Wallet partnerWallet = walletPortOut.findOrganizationWalletForUpdate(
                    organizationId, "VND", WalletPurpose.ORGANIZATION_SETTLEMENT)
                    .orElseThrow(() -> new NotFoundException("Partner wallet not found"));
            partnerWallet.setPendingBalance(
                    partnerWallet.getPendingBalance().add(allocation.getPartnerPayableAmount()));
            partnerWallet.setUpdatedAt(Instant.now());
            walletPortOut.save(partnerWallet);
        }
        postAllocationLedger(allocation, paymentId);
        try {
            return settlementPortOut.saveAllocation(allocation);
        } catch (DataIntegrityViolationException exception) {
            return settlementPortOut.findAllocationByPayment(paymentId)
                    .orElseThrow(() -> new ConflictException("Allocation already exists"));
        }
    }

    @Override
    @Transactional
    public int releaseDueSettlements(int batchSize) {
        List<UUID> claimed = settlementPortOut.claimDueAllocations(
                Math.max(1, Math.min(batchSize, 500)), Instant.now());
        int released = 0;
        for (UUID allocationId : claimed) {
            releaseOne(allocationId);
            released++;
        }
        return released;
    }

    private void releaseOne(UUID allocationId) {
        RevenueAllocation allocation = settlementPortOut.findAllocationByIdForUpdate(allocationId)
                .orElseThrow(() -> new NotFoundException("Allocation not found"));
        if (!RevenueAllocationStatus.POSTED.equals(allocation.getStatus())
                || allocation.getSettledAt() != null) {
            return;
        }
        if (allocation.getOrganizationId() == null) {
            allocation.setSettledAt(Instant.now());
            settlementPortOut.saveAllocation(allocation);
            return;
        }
        Wallet partnerWallet = walletPortOut.findOrganizationWalletForUpdate(
                allocation.getOrganizationId(), "VND", WalletPurpose.ORGANIZATION_SETTLEMENT)
                .orElseThrow(() -> new NotFoundException("Partner wallet not found"));
        if (partnerWallet.getPendingBalance().compareTo(allocation.getPartnerPayableAmount()) < 0) {
            throw new BadRequestException("Insufficient partner pending balance");
        }
        partnerWallet.setPendingBalance(
                partnerWallet.getPendingBalance().subtract(allocation.getPartnerPayableAmount()));
        partnerWallet.setAvailableBalance(
                partnerWallet.getAvailableBalance().add(allocation.getPartnerPayableAmount()));
        partnerWallet.setUpdatedAt(Instant.now());
        walletPortOut.save(partnerWallet);

        FinancialTransaction tx = settlementTransaction(allocationId, FinancialTransactionType.SETTLEMENT_RELEASE);
        postingPolicy.requireBalanced(List.of(
                newEntry(tx, LedgerAccountType.PARTNER_PAYABLE.name(), LedgerEntrySide.DEBIT,
                        allocation.getPartnerPayableAmount()),
                newEntry(tx, LedgerAccountType.PARTNER_PAYABLE.name(), LedgerEntrySide.CREDIT,
                        allocation.getPartnerPayableAmount())));
        // Pending->available is a wallet-balance move; ledger records the release event for audit.
        ledgerPortOut.postBalancedTransaction(tx, List.of(
                newEntry(tx, LedgerAccountType.PARTNER_PAYABLE.name(), LedgerEntrySide.DEBIT,
                        allocation.getPartnerPayableAmount()),
                newEntry(tx, LedgerAccountType.PARTNER_PAYABLE.name(), LedgerEntrySide.CREDIT,
                        allocation.getPartnerPayableAmount())));
        allocation.setSettledAt(Instant.now());
        settlementPortOut.saveAllocation(allocation);
    }

    @Override
    @Transactional
    public PayoutRequest requestPayout(UUID bankAccountId, BigDecimal amount, String idempotencyKey) {
        currentAccountPortIn.requirePermission("WALLET_PAYOUT_CREATE_PARTNER");
        if (bankAccountId == null || amount == null) {
            throw new BadRequestException("bankAccountId and amount must not be null");
        }
        walletPolicy.requireVndWholeUnit(amount);
        String key = TextValidationUtils.normalizeRequiredText(
                idempotencyKey == null || idempotencyKey.isBlank()
                        ? UUID.randomUUID().toString()
                        : idempotencyKey,
                "idempotencyKey",
                100);
        UUID organizationId = walletAccessGuard.resolveCurrentPartnerOrganizationId();
        var existing = settlementPortOut.findPayoutByIdempotency(key);
        if (existing.isPresent()) {
            return validatePayoutReplay(existing.get(), organizationId, bankAccountId, amount);
        }
        var bankAccount = settlementPortOut.findBankAccount(bankAccountId)
                .orElseThrow(() -> new NotFoundException("Bank account not found"));
        if (!organizationId.equals(bankAccount.getOrganizationId()) || !bankAccount.isVerified()) {
            throw new BadRequestException("Bank account must be verified and belong to current partner");
        }
        Wallet wallet = walletPortOut.findOrganizationWalletForUpdate(
                organizationId, "VND", WalletPurpose.ORGANIZATION_SETTLEMENT)
                .orElseThrow(() -> new NotFoundException("Partner wallet not found"));
        if (wallet.getAvailableBalance().compareTo(amount) < 0) {
            throw new BadRequestException("Insufficient available balance");
        }
        wallet.setAvailableBalance(wallet.getAvailableBalance().subtract(amount));
        wallet.setHeldBalance(wallet.getHeldBalance().add(amount));
        wallet.setUpdatedAt(Instant.now());
        wallet.setUpdatedBy(currentAccountPortIn.getCurrentAccountIdOrThrow());
        walletPortOut.save(wallet);

        PayoutRequest payout = new PayoutRequest();
        payout.setPayoutRequestId(UUID.randomUUID());
        payout.setWalletId(wallet.getWalletId());
        payout.setOrganizationId(organizationId);
        payout.setBankAccountId(bankAccountId);
        payout.setAmount(amount);
        payout.setCurrency("VND");
        payout.setStatus(PayoutStatus.PENDING);
        payout.setIdempotencyKey(key);
        payout.setRequestedBy(currentAccountPortIn.getCurrentAccountIdOrThrow());
        payout.setRequestedAt(Instant.now());
        try {
            return settlementPortOut.savePayout(payout);
        } catch (DataIntegrityViolationException exception) {
            PayoutRequest duplicate = settlementPortOut.findPayoutByIdempotency(key)
                    .orElseThrow(() -> new ConflictException("Payout already exists"));
            return validatePayoutReplay(duplicate, organizationId, bankAccountId, amount);
        }
    }

    private PayoutRequest validatePayoutReplay(PayoutRequest existing, UUID organizationId,
            UUID bankAccountId, BigDecimal amount) {
        if (!organizationId.equals(existing.getOrganizationId())) {
            throw new AccessDeniedException("Access is denied");
        }
        if (!bankAccountId.equals(existing.getBankAccountId()) || existing.getAmount() == null
                || existing.getAmount().compareTo(amount) != 0) {
            throw new ConflictException("Idempotency key is already used for a different payout request");
        }
        return existing;
    }

    @Override
    @Transactional
    public PayoutRequest approvePayout(UUID payoutRequestId) {
        currentAccountPortIn.requirePermission("WALLET_PAYOUT_APPROVE_ALL");
        UUID approver = currentAccountPortIn.getCurrentAccountIdOrThrow();
        PayoutRequest payout = settlementPortOut.findPayoutByIdForUpdate(payoutRequestId)
                .orElseThrow(() -> new NotFoundException("Payout not found"));
        if (!PayoutStatus.PENDING.equals(payout.getStatus())) {
            throw new BadRequestException("Only pending payouts can be approved");
        }
        Wallet wallet = walletPortOut.findByIdForUpdate(payout.getWalletId())
                .orElseThrow(() -> new NotFoundException("Wallet not found"));
        if (wallet.getHeldBalance().compareTo(payout.getAmount()) < 0) {
            throw new BadRequestException("Insufficient held balance");
        }
        wallet.setHeldBalance(wallet.getHeldBalance().subtract(payout.getAmount()));
        wallet.setUpdatedAt(Instant.now());
        wallet.setUpdatedBy(approver);
        walletPortOut.save(wallet);

        FinancialTransaction tx = settlementTransaction(payout.getPayoutRequestId(),
                FinancialTransactionType.PAYOUT_COMPLETED);
        LedgerEntry debit = newEntry(tx, LedgerAccountType.PARTNER_PAYABLE.name(), LedgerEntrySide.DEBIT,
                payout.getAmount());
        LedgerEntry credit = newEntry(tx, LedgerAccountType.PLATFORM_CASH_CLEARING.name(),
                LedgerEntrySide.CREDIT, payout.getAmount());
        postingPolicy.requireBalanced(List.of(debit, credit));
        ledgerPortOut.postBalancedTransaction(tx, List.of(debit, credit));

        payout.setStatus(PayoutStatus.COMPLETED);
        payout.setDecidedBy(approver);
        payout.setDecidedAt(Instant.now());
        payout.setFinancialTransactionId(tx.getFinancialTransactionId());
        return settlementPortOut.savePayout(payout);
    }

    @Override
    @Transactional
    public PayoutRequest rejectPayout(UUID payoutRequestId, String reason) {
        boolean isPlatform = currentAccountPortIn.hasPermission("WALLET_PAYOUT_APPROVE_ALL");
        UUID requesterOrganizationId = null;
        if (!isPlatform) {
            currentAccountPortIn.requirePermission("WALLET_PAYOUT_CREATE_PARTNER");
            requesterOrganizationId = walletAccessGuard.resolveCurrentPartnerOrganizationId();
        }
        UUID actor = currentAccountPortIn.getCurrentAccountIdOrThrow();
        PayoutRequest payout = settlementPortOut.findPayoutByIdForUpdate(payoutRequestId)
                .orElseThrow(() -> new NotFoundException("Payout not found"));
        if (!isPlatform && !payout.getOrganizationId().equals(requesterOrganizationId)) {
            throw new AccessDeniedException("Payout belongs to another organization");
        }
        if (!PayoutStatus.PENDING.equals(payout.getStatus())) {
            throw new BadRequestException("Only pending payouts can be rejected");
        }
        if (actor.equals(payout.getRequestedBy()) && isPlatform) {
            throw new AccessDeniedException("Maker cannot approve own payout");
        }
        Wallet wallet = walletPortOut.findByIdForUpdate(payout.getWalletId())
                .orElseThrow(() -> new NotFoundException("Wallet not found"));
        // Return held -> available.
        wallet.setHeldBalance(wallet.getHeldBalance().subtract(payout.getAmount()));
        wallet.setAvailableBalance(wallet.getAvailableBalance().add(payout.getAmount()));
        wallet.setUpdatedAt(Instant.now());
        walletPortOut.save(wallet);
        payout.setStatus(PayoutStatus.REJECTED);
        payout.setDecidedBy(actor);
        payout.setDecidedAt(Instant.now());
        payout.setFailureReason(reason);
        return settlementPortOut.savePayout(payout);
    }

    @Override
    @Transactional(readOnly = true)
    public List<RevenueAllocation> listMyAllocations(int page, int size) {
        currentAccountPortIn.requirePermission("WALLET_SETTLEMENT_READ_PARTNER");
        UUID organizationId = walletAccessGuard.resolveCurrentPartnerOrganizationId();
        return settlementPortOut.findByOrganization(organizationId, page, size);
    }

    @Override
    @Transactional(readOnly = true)
    public List<PayoutRequest> listMyPayouts(int page, int size) {
        currentAccountPortIn.requirePermission("WALLET_PAYOUT_CREATE_PARTNER");
        UUID organizationId = walletAccessGuard.resolveCurrentPartnerOrganizationId();
        return settlementPortOut.findPayoutsByOrg(organizationId, page, size);
    }

    @Override
    @Transactional(readOnly = true)
    public Map<String, BigDecimal> financialOverview() {
        currentAccountPortIn.requirePermission("WALLET_RECONCILIATION_READ_ALL");
        Map<String, BigDecimal> overview = new HashMap<>(settlementPortOut.sumLedgerByAccount());
        overview.putIfAbsent("LEDGER_IMBALANCE", ledgerImbalance());
        return overview;
    }

    private UUID resolveOrganizationId(Invoice invoice) {
        if (invoice.getParkingLotId() == null) {
            return null;
        }
        return organizationPortOut.findOrganizationIdByParkingLotId(invoice.getParkingLotId())
                .orElseThrow(() -> new NotFoundException("Organization for invoice parking lot not found"));
    }

    private UUID resolveVoucherId(Invoice invoice, UUID requestedVoucherId) {
        if (requestedVoucherId != null) {
            return requestedVoucherId;
        }
        return voucherPortOut.findRedemptionByInvoiceId(invoice.getInvoiceId())
                .or(() -> invoice.getSubscriptionId() == null
                        ? java.util.Optional.empty()
                        : voucherPortOut.findRedemptionBySubscriptionId(invoice.getSubscriptionId()))
                .map(redemption -> redemption.getVoucherId())
                .orElse(null);
    }

    private PlatformFeeAssessment resolveOrCreateAssessment(Payment payment, Invoice invoice,
            UUID organizationId, Instant appliedAt) {
        var existing = platformFeeAssessmentPortOut.findByPaymentId(payment.getPaymentId());
        if (existing.isPresent()) {
            return existing.get();
        }
        PlatformFeeResolution resolution = platformFeeResolverPortIn.resolveFees(
                invoicePurposePlatformFeePolicy.transactionTypeFor(invoice.getPurpose()),
                appliedAt,
                toWholeVnd(invoice.getAmount()),
                toWholeVnd(invoice.getFinalAmount()));
        FundCustody custody = fundCustodyPolicy.resolveSnapshot(
                payment.getFundCustody(), payment.getPaymentMethod());
        PlatformFeeAssessment assessment = assessmentPolicy.createApplied(
                invoice.getInvoiceId(), payment.getPaymentId(), organizationId,
                custody, resolution, appliedAt);
        return platformFeeAssessmentPortOut.save(assessment);
    }

    private long toWholeVnd(BigDecimal amount) {
        if (amount == null) {
            return 0L;
        }
        return amount.setScale(0, RoundingMode.HALF_UP).longValueExact();
    }

    private BigDecimal reversePartnerWalletBalance(
            RevenueAllocation allocation, RevenueAllocationReversal reversal) {
        BigDecimal payable = reversal.getPartnerPayableAmount();
        if (allocation.getOrganizationId() == null || payable.compareTo(BigDecimal.ZERO) == 0) {
            return BigDecimal.ZERO.setScale(2);
        }
        Wallet partnerWallet = walletPortOut.findOrganizationWalletForUpdate(
                        allocation.getOrganizationId(), "VND", WalletPurpose.ORGANIZATION_SETTLEMENT)
                .orElseThrow(() -> new NotFoundException("Partner wallet not found"));
        BigDecimal shortfall = BigDecimal.ZERO.setScale(2);
        if (allocation.getSettledAt() == null) {
            if (partnerWallet.getPendingBalance().compareTo(payable) < 0) {
                throw new ConflictException("Partner pending balance is lower than the reversal amount");
            }
            partnerWallet.setPendingBalance(partnerWallet.getPendingBalance().subtract(payable));
        } else {
            BigDecimal available = partnerWallet.getAvailableBalance();
            BigDecimal collectible = available.min(payable);
            partnerWallet.setAvailableBalance(available.subtract(collectible));
            shortfall = payable.subtract(collectible);
        }
        partnerWallet.setUpdatedAt(Instant.now());
        walletPortOut.save(partnerWallet);
        return shortfall;
    }

    private FinancialTransaction postReversalLedger(
            RevenueAllocation allocation,
            RevenueAllocationReversal reversal,
            BigDecimal receivableShortfall) {
        FinancialTransaction tx = settlementTransaction(
                reversal.getRefundPaymentId(), FinancialTransactionType.REFUND);
        tx.setIdempotencyKey("ALLOC-REV-" + reversal.getRefundPaymentId());
        tx.setReferenceType("REVENUE_ALLOCATION_REVERSAL");
        tx.setReferenceId(reversal.getRevenueAllocationReversalId());

        BigDecimal platformRevenue = reversal.getPlatformFeeAmount()
                .subtract(reversal.getVoucherCommissionAmount()).max(BigDecimal.ZERO);
        BigDecimal platformExpense = reversal.getVoucherCommissionAmount()
                .subtract(reversal.getPlatformFeeAmount()).max(BigDecimal.ZERO);
        if ("PLATFORM".equals(allocation.getFundingSourceSnapshot())) {
            platformExpense = platformExpense.add(reversal.getDiscountAmount());
        }
        BigDecimal payableDebit = reversal.getPartnerPayableAmount().subtract(receivableShortfall);
        List<LedgerEntry> entries = new ArrayList<>();
        addEntry(entries, tx, LedgerAccountType.PARTNER_PAYABLE, LedgerEntrySide.DEBIT, payableDebit);
        addEntry(entries, tx, LedgerAccountType.PARTNER_RECEIVABLE, LedgerEntrySide.DEBIT, receivableShortfall);
        addEntry(entries, tx, LedgerAccountType.PLATFORM_REVENUE, LedgerEntrySide.DEBIT, platformRevenue);
        addEntry(entries, tx, LedgerAccountType.VOUCHER_ISSUER_PAYABLE,
                LedgerEntrySide.DEBIT, reversal.getVoucherCommissionAmount());

        if (FundCustody.PLATFORM.equals(allocation.getFundCustody())) {
            addEntry(entries, tx, LedgerAccountType.PLATFORM_CASH_CLEARING,
                    LedgerEntrySide.CREDIT, reversal.getRefundAmount());
        } else {
            addEntry(entries, tx, LedgerAccountType.PARTNER_RECEIVABLE,
                    LedgerEntrySide.CREDIT, reversal.getPlatformFeeAmount());
        }
        addEntry(entries, tx, LedgerAccountType.PLATFORM_VOUCHER_EXPENSE,
                LedgerEntrySide.CREDIT, platformExpense);
        postingPolicy.requireBalanced(entries);
        ledgerPortOut.postBalancedTransaction(tx, List.copyOf(entries));
        return tx;
    }

    private void addEntry(List<LedgerEntry> entries, FinancialTransaction tx,
            LedgerAccountType accountType, LedgerEntrySide side, BigDecimal amount) {
        if (amount != null && amount.compareTo(BigDecimal.ZERO) > 0) {
            entries.add(newEntry(tx, accountType.name(), side, amount));
        }
    }

    private void updateAssessmentReversalStatus(
            UUID originalPaymentId, BigDecimal totalRefunded, BigDecimal originalPaid) {
        platformFeeAssessmentPortOut.findByPaymentId(originalPaymentId).ifPresent(assessment -> {
            boolean fullyReversed = totalRefunded.compareTo(originalPaid) == 0;
            assessment.setStatus(fullyReversed
                    ? com.ban.vehicle_management.shared.enumeration.billing.PlatformFeeAssessmentStatus.REVERSED
                    : com.ban.vehicle_management.shared.enumeration.billing.PlatformFeeAssessmentStatus.PARTIALLY_REVERSED);
            assessment.setReversedAt(fullyReversed ? Instant.now() : null);
            assessment.setUpdatedAt(Instant.now());
            platformFeeAssessmentPortOut.save(assessment);
        });
    }

    private void postAllocationLedger(RevenueAllocation allocation, UUID paymentId) {
        // Allocate the payment clearing balance to partner payable, platform revenue and voucher issuer payable.
        // Wallet payments already debit customer liability and credit this clearing account in the payment transaction.
        FinancialTransaction tx = settlementTransaction(paymentId, FinancialTransactionType.REVENUE_ALLOCATION);
        tx.setIdempotencyKey("ALLOC-" + paymentId);
        tx.setReferenceType("REVENUE_ALLOCATION");
        tx.setReferenceId(paymentId);
        BigDecimal platformRevenue = allocation.getPlatformFeeAmount()
                .subtract(allocation.getVoucherCommissionAmount());
        if (platformRevenue.compareTo(BigDecimal.ZERO) < 0) {
            platformRevenue = BigDecimal.ZERO;
        }
        BigDecimal platformExpense = allocation.getVoucherCommissionAmount()
                .subtract(allocation.getPlatformFeeAmount());
        if (platformExpense.compareTo(BigDecimal.ZERO) < 0) {
            platformExpense = BigDecimal.ZERO;
        }
        if ("PLATFORM".equals(allocation.getFundingSourceSnapshot())) {
            platformExpense = platformExpense.add(allocation.getDiscountAmount());
        }
        List<LedgerEntry> entries = new ArrayList<>();
        if (FundCustody.PLATFORM.equals(allocation.getFundCustody())) {
            entries.add(newEntry(tx, LedgerAccountType.PLATFORM_CASH_CLEARING.name(),
                    LedgerEntrySide.DEBIT, allocation.getCustomerPaidAmount()));
        } else if (allocation.getPlatformFeeAmount().compareTo(BigDecimal.ZERO) > 0) {
            entries.add(newEntry(tx, LedgerAccountType.PARTNER_RECEIVABLE.name(),
                    LedgerEntrySide.DEBIT, allocation.getPlatformFeeAmount()));
        }
        if (platformExpense.compareTo(BigDecimal.ZERO) > 0) {
            entries.add(newEntry(tx, LedgerAccountType.PLATFORM_VOUCHER_EXPENSE.name(),
                    LedgerEntrySide.DEBIT, platformExpense));
        }
        if (allocation.getPartnerPayableAmount().compareTo(BigDecimal.ZERO) > 0) {
            entries.add(newEntry(tx, LedgerAccountType.PARTNER_PAYABLE.name(),
                    LedgerEntrySide.CREDIT, allocation.getPartnerPayableAmount()));
        }
        if (platformRevenue.compareTo(BigDecimal.ZERO) > 0) {
            entries.add(newEntry(tx, LedgerAccountType.PLATFORM_REVENUE.name(),
                    LedgerEntrySide.CREDIT, platformRevenue));
        }
        if (allocation.getVoucherCommissionAmount().compareTo(BigDecimal.ZERO) > 0) {
            LedgerEntry issuerCredit = newEntry(tx, LedgerAccountType.VOUCHER_ISSUER_PAYABLE.name(),
                    LedgerEntrySide.CREDIT, allocation.getVoucherCommissionAmount());
            entries.add(issuerCredit);
        }
        if (entries.isEmpty()) {
            return;
        }
        postingPolicy.requireBalanced(entries);
        ledgerPortOut.postBalancedTransaction(tx, List.copyOf(entries));
    }

    private FinancialTransaction settlementTransaction(UUID refId, FinancialTransactionType type) {
        FinancialTransaction tx = new FinancialTransaction();
        tx.setFinancialTransactionId(UUID.randomUUID());
        tx.setTransactionCode("STL-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase());
        tx.setTransactionType(type);
        tx.setStatus(FinancialTransactionStatus.POSTED);
        tx.setIdempotencyKey(type.name() + "-" + refId);
        tx.setReferenceType("SETTLEMENT");
        tx.setReferenceId(refId);
        tx.setCurrency("VND");
        tx.setOccurredAt(Instant.now());
        tx.setCreatedAt(Instant.now());
        tx.setCreatedBy(currentAccountPortIn.getCurrentAccountId().orElse(null));
        return tx;
    }

    private LedgerEntry newEntry(FinancialTransaction tx, String accountCode, LedgerEntrySide side, BigDecimal amount) {
        LedgerAccount account = ledgerPortOut.findAccountByCode(accountCode)
                .orElseThrow(() -> new NotFoundException("Ledger account not found: " + accountCode));
        LedgerEntry entry = new LedgerEntry();
        entry.setLedgerEntryId(UUID.randomUUID());
        entry.setFinancialTransactionId(tx.getFinancialTransactionId());
        entry.setLedgerAccountId(account.getLedgerAccountId());
        entry.setEntrySide(side);
        entry.setAmount(amount);
        entry.setDescription("Settlement " + tx.getIdempotencyKey());
        entry.setCreatedAt(Instant.now());
        return entry;
    }

    private BigDecimal ledgerImbalance() {
        try {
            Map<String, BigDecimal> sums = settlementPortOut.sumLedgerByAccount();
            BigDecimal net = BigDecimal.ZERO;
            for (BigDecimal value : sums.values()) {
                if (value != null) {
                    net = net.add(value);
                }
            }
            return net;
        } catch (Exception exception) {
            return BigDecimal.ZERO;
        }
    }
}
