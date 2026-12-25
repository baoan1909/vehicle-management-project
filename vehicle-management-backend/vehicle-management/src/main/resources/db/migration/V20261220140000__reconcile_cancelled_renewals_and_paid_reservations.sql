-- Reconcile renewals left pending after their unpaid invoices were cancelled.
WITH cancelled_renewals AS (
    UPDATE access_control.subscription_renewals AS renewal
    SET status = 'CANCELLED', updated_at = CURRENT_TIMESTAMP
    FROM billing.invoices AS invoice
    WHERE invoice.invoice_id = renewal.invoice_id
      AND invoice.purpose = 'SUBSCRIPTION_RENEWAL'
      AND invoice.status = 'CANCELLED'
      AND renewal.status = 'PENDING_PAYMENT'
    RETURNING renewal.invoice_id
)
UPDATE billing.voucher_redemptions AS voucher
SET status = 'RELEASED',
    released_at = CURRENT_TIMESTAMP,
    updated_at = CURRENT_TIMESTAMP,
    release_reason = 'Renewal invoice was cancelled'
FROM cancelled_renewals
WHERE voucher.invoice_id = cancelled_renewals.invoice_id
  AND voucher.status = 'RESERVED';

-- A recorded cash payment for an expired reservation needs review.
-- The original hold has already expired and must stay released.
UPDATE parking.customer_reservations AS reservation
SET status = 'PAYMENT_REVIEW',
    paid_at = invoice.paid_at,
    updated_at = CURRENT_TIMESTAMP
FROM billing.invoices AS invoice
WHERE reservation.invoice_id = invoice.invoice_id
  AND reservation.status = 'EXPIRED'
  AND reservation.paid_at IS NULL
  AND invoice.purpose = 'RESERVATION_PREPAYMENT'
  AND invoice.status = 'PAID'
  AND invoice.paid_at IS NOT NULL
  AND EXISTS (
      SELECT 1
      FROM billing.payments AS payment
      WHERE payment.invoice_id = invoice.invoice_id
        AND payment.payment_method = 'CASH'
        AND payment.status = 'SUCCESS'
  );
