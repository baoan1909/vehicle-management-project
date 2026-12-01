package com.ban.vehicle_management.application.billing.wallet.usecase;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.never;

import com.ban.vehicle_management.application.accesscontrol.subscription.port.in.SubscriptionPortIn;
import com.ban.vehicle_management.application.billing.invoice.port.out.InvoicePortOut;
import com.ban.vehicle_management.application.billing.payment.port.in.PaymentCompletionPortIn;
import com.ban.vehicle_management.application.billing.payment.port.out.PaymentPortOut;
import com.ban.vehicle_management.application.billing.wallet.authorization.WalletAccessGuard;
import com.ban.vehicle_management.application.billing.wallet.port.in.SettlementPortIn;
import com.ban.vehicle_management.application.billing.wallet.port.out.LedgerPortOut;
import com.ban.vehicle_management.application.billing.wallet.port.out.WalletPortOut;
import com.ban.vehicle_management.application.iam.account.port.in.CurrentAccountPortIn;
import com.ban.vehicle_management.application.parking.parkingsession.port.in.ParkingCheckoutCompletionPortIn;
import com.ban.vehicle_management.domain.billing.invoice.model.Invoice;
import com.ban.vehicle_management.domain.billing.payment.model.Payment;
import com.ban.vehicle_management.domain.billing.wallet.model.LedgerAccount;
import com.ban.vehicle_management.domain.billing.wallet.model.Wallet;
import com.ban.vehicle_management.shared.enumeration.billing.InvoiceStatus;
import com.ban.vehicle_management.shared.enumeration.billing.PaymentMethod;
import com.ban.vehicle_management.shared.enumeration.billing.PaymentStatus;
import com.ban.vehicle_management.shared.enumeration.billing.WalletOwnerType;
import com.ban.vehicle_management.shared.enumeration.billing.WalletPurpose;
import com.ban.vehicle_management.shared.enumeration.billing.WalletStatus;
import com.ban.vehicle_management.shared.exception.ConflictException;
import org.springframework.security.access.AccessDeniedException;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class WalletInvoicePaymentUseCaseImplTest {

    @Mock
    private WalletPortOut walletPortOut;
    @Mock
    private InvoicePortOut invoicePortOut;
    @Mock
    private PaymentPortOut paymentPortOut;
    @Mock
    private LedgerPortOut ledgerPortOut;
    @Mock
    private WalletAccessGuard walletAccessGuard;
    @Mock
    private CurrentAccountPortIn currentAccountPortIn;
    @Mock
    private SubscriptionPortIn subscriptionPortIn;
    @Mock
    private ParkingCheckoutCompletionPortIn parkingCheckoutCompletionPortIn;
    @Mock
    private PaymentCompletionPortIn paymentCompletionPortIn;
    @Mock
    private SettlementPortIn settlementPortIn;

    private WalletInvoicePaymentUseCaseImpl useCase;

    @BeforeEach
    void setUp() {
        useCase = new WalletInvoicePaymentUseCaseImpl(
                walletPortOut, invoicePortOut, paymentPortOut, ledgerPortOut, walletAccessGuard,
                currentAccountPortIn, subscriptionPortIn, parkingCheckoutCompletionPortIn,
                paymentCompletionPortIn, settlementPortIn);
    }

    @Test
    void successfulSubscriptionPaymentAllocatesRevenueBeforeCompletingCheckout() {
        UUID customerId = UUID.randomUUID();
        UUID accountId = UUID.randomUUID();
        UUID invoiceId = UUID.randomUUID();
        UUID subscriptionId = UUID.randomUUID();

        Wallet wallet = new Wallet();
        wallet.setWalletId(UUID.randomUUID());
        wallet.setOwnerType(WalletOwnerType.CUSTOMER);
        wallet.setCustomerId(customerId);
        wallet.setWalletPurpose(WalletPurpose.PERSONAL);
        wallet.setCurrency("VND");
        wallet.setAvailableBalance(new BigDecimal("500000.00"));
        wallet.setPendingBalance(BigDecimal.ZERO);
        wallet.setHeldBalance(BigDecimal.ZERO);
        wallet.setStatus(WalletStatus.ACTIVE);

        Invoice invoice = new Invoice();
        invoice.setInvoiceId(invoiceId);
        invoice.setInvoiceNo("INV-TEST-001");
        invoice.setCustomerId(customerId);
        invoice.setSubscriptionId(subscriptionId);
        invoice.setAmount(new BigDecimal("200000.00"));
        invoice.setDiscountAmount(new BigDecimal("20000.00"));
        invoice.setFinalAmount(new BigDecimal("180000.00"));
        invoice.setStatus(InvoiceStatus.UNPAID);
        invoice.setIssuedAt(Instant.parse("2026-10-15T07:00:00Z"));

        LedgerAccount ledgerAccount = new LedgerAccount();
        ledgerAccount.setLedgerAccountId(UUID.randomUUID());
        when(paymentPortOut.findByIdempotencyKey("wallet-payment-001")).thenReturn(Optional.empty());
        when(walletAccessGuard.resolveCurrentApprovedCustomerId()).thenReturn(customerId);
        when(walletPortOut.findCustomerWalletForUpdate(customerId, "VND", WalletPurpose.PERSONAL))
                .thenReturn(Optional.of(wallet));
        when(invoicePortOut.findByIdForUpdate(invoiceId)).thenReturn(Optional.of(invoice));
        when(paymentPortOut.existsByInvoiceIdAndStatus(any(), any())).thenReturn(false);
        when(currentAccountPortIn.getCurrentAccountIdOrThrow()).thenReturn(accountId);
        when(ledgerPortOut.findAccountByCode(anyString())).thenReturn(Optional.of(ledgerAccount));
        when(paymentPortOut.save(any(Payment.class))).thenAnswer(invocation -> invocation.getArgument(0));

        Payment payment = useCase.payInvoice(invoiceId, "wallet-payment-001");

        assertEquals(new BigDecimal("320000.00"), wallet.getAvailableBalance());
        verify(paymentCompletionPortIn).completePaymentTruth(payment.getPaymentId());
        InOrder order = inOrder(subscriptionPortIn, paymentCompletionPortIn, parkingCheckoutCompletionPortIn);
        order.verify(subscriptionPortIn).markSubscriptionInvoicePaymentCompleted(subscriptionId, invoiceId);
        order.verify(paymentCompletionPortIn).completePaymentTruth(payment.getPaymentId());
        order.verify(parkingCheckoutCompletionPortIn).completePaidCheckout(invoiceId);
    }

    @Test
    void ownPaymentReplayReturnsExistingPaymentWithoutDebitingAgain() {
        UUID customerId = UUID.randomUUID(), invoiceId = UUID.randomUUID();
        Payment existing = replayPayment(invoiceId); Invoice invoice = new Invoice(); invoice.setCustomerId(customerId);
        when(walletAccessGuard.resolveCurrentApprovedCustomerId()).thenReturn(customerId);
        when(paymentPortOut.findByIdempotencyKey("payment-replay")).thenReturn(Optional.of(existing));
        when(invoicePortOut.findById(invoiceId)).thenReturn(Optional.of(invoice));
        assertSame(existing, useCase.payInvoice(invoiceId, "payment-replay"));
        verifyNoInteractions(walletPortOut, ledgerPortOut, paymentCompletionPortIn, settlementPortIn);
        verify(paymentPortOut, never()).save(any());
    }

    @Test
    void paymentReplayCannotReturnAnotherCustomersPayment() {
        UUID invoiceId = UUID.randomUUID(); Payment existing = replayPayment(invoiceId);
        Invoice invoice = new Invoice(); invoice.setCustomerId(UUID.randomUUID());
        when(walletAccessGuard.resolveCurrentApprovedCustomerId()).thenReturn(UUID.randomUUID());
        when(paymentPortOut.findByIdempotencyKey("foreign-key")).thenReturn(Optional.of(existing));
        when(invoicePortOut.findById(invoiceId)).thenReturn(Optional.of(invoice));
        assertThrows(AccessDeniedException.class, () -> useCase.payInvoice(invoiceId, "foreign-key"));
        verifyNoInteractions(walletPortOut, ledgerPortOut, paymentCompletionPortIn, settlementPortIn);
    }

    @Test
    void samePaymentKeyCannotBeReusedForAnotherInvoice() {
        UUID customerId = UUID.randomUUID(), existingInvoiceId = UUID.randomUUID();
        Payment existing = replayPayment(existingInvoiceId); Invoice invoice = new Invoice(); invoice.setCustomerId(customerId);
        when(walletAccessGuard.resolveCurrentApprovedCustomerId()).thenReturn(customerId);
        when(paymentPortOut.findByIdempotencyKey("same-key")).thenReturn(Optional.of(existing));
        when(invoicePortOut.findById(existingInvoiceId)).thenReturn(Optional.of(invoice));
        assertThrows(ConflictException.class, () -> useCase.payInvoice(UUID.randomUUID(), "same-key"));
        verifyNoInteractions(walletPortOut, ledgerPortOut, paymentCompletionPortIn, settlementPortIn);
    }

    private Payment replayPayment(UUID invoiceId) {
        Payment payment = new Payment(); payment.setInvoiceId(invoiceId);
        payment.setPaymentMethod(PaymentMethod.WALLET); payment.setAmount(new BigDecimal("10000"));
        return payment;
    }

    @Test
    void refundReplayCannotReadOrReverseAnotherCustomersRefund() {
        UUID originalPaymentId = UUID.randomUUID(), invoiceId = UUID.randomUUID();
        Payment refund = new Payment(); refund.setInvoiceId(invoiceId);
        refund.setReversedPaymentId(originalPaymentId); refund.setPaymentMethod(PaymentMethod.WALLET);
        refund.setAmount(new BigDecimal("-10000"));
        Invoice invoice = new Invoice(); invoice.setCustomerId(UUID.randomUUID());
        when(walletAccessGuard.resolveCurrentApprovedCustomerId()).thenReturn(UUID.randomUUID());
        when(paymentPortOut.findByIdempotencyKey("foreign-refund")).thenReturn(Optional.of(refund));
        when(invoicePortOut.findById(invoiceId)).thenReturn(Optional.of(invoice));
        assertThrows(AccessDeniedException.class,
                () -> useCase.refundPayment(originalPaymentId, new BigDecimal("10000"), "foreign-refund", null));
        verifyNoInteractions(walletPortOut, ledgerPortOut, settlementPortIn);
        verify(paymentPortOut, never()).save(any());
    }

    @Test
    void refundReplayWithDifferentAmountConflictsBeforeAllocationReversal() {
        UUID originalPaymentId = UUID.randomUUID(); Payment refund = new Payment();
        refund.setReversedPaymentId(originalPaymentId); refund.setPaymentMethod(PaymentMethod.WALLET);
        refund.setAmount(new BigDecimal("-10000"));
        when(currentAccountPortIn.hasPermission("WALLET_REFUND_ALL")).thenReturn(true);
        when(paymentPortOut.findByIdempotencyKey("different-refund")).thenReturn(Optional.of(refund));
        assertThrows(ConflictException.class,
                () -> useCase.refundPayment(originalPaymentId, new BigDecimal("20000"), "different-refund", null));
        verifyNoInteractions(walletPortOut, ledgerPortOut, settlementPortIn);
    }

    @Test
    void replayedRefundRepairsMissingAllocationReversalIdempotently() {
        UUID originalPaymentId = UUID.randomUUID();
        UUID refundPaymentId = UUID.randomUUID();
        Payment existingRefund = new Payment();
        existingRefund.setPaymentId(refundPaymentId);
        existingRefund.setReversedPaymentId(originalPaymentId);
        existingRefund.setPaymentMethod(PaymentMethod.WALLET);
        existingRefund.setStatus(PaymentStatus.REFUNDED);
        existingRefund.setAmount(new BigDecimal("-25000.00"));
        when(currentAccountPortIn.hasPermission("WALLET_REFUND_ALL")).thenReturn(true);
        when(paymentPortOut.findByIdempotencyKey("refund-replay-001"))
                .thenReturn(Optional.of(existingRefund));

        Payment result = useCase.refundPayment(
                originalPaymentId, new BigDecimal("25000"), "refund-replay-001", null);

        assertEquals(existingRefund, result);
        verify(settlementPortIn).reverseForRefund(
                originalPaymentId, refundPaymentId, new BigDecimal("25000.00"));
    }
}
