import type { MyBooking, Payment } from '@shared/api/types';

/** Only these fields of a booking say something about its payment. */
export type Paying = Pick<MyBooking, 'status' | 'refundAmount'>;

/**
 * What the page says about the payment:
 * preparing: the payment service has not heard of the booking yet; unavailable: nothing can be paid on this site;
 * open: can be paid; failed: the last try did not work; unclear: the payment company has not answered yet;
 * confirming: paid, the booking follows in a moment; late: paid after the places were given back;
 * returning: cancelled, the refund follows in a moment; done: nothing to say.
 */
export type Step = 'preparing' | 'unavailable' | 'open' | 'failed' | 'unclear' | 'confirming' | 'late' | 'returning' | 'done';

export function isUnresolved(payment: Payment): boolean {
  return payment.lastAttempt === 'CREATED' || payment.lastAttempt === 'REDIRECTED' || payment.lastAttempt === 'UNKNOWN';
}

export function paymentStep(booking: Paying | undefined, payment: Payment | undefined, returned: boolean): Step {
  if (!booking) return 'done';
  const waiting = booking.status === 'PENDING_PAYMENT';
  if (!payment) return waiting ? 'preparing' : 'done';
  if (payment.status === 'SUCCEEDED') {
    if (waiting) return 'confirming';
    // Cancelled after it was paid: the booking says what comes back.
    if (booking.refundAmount !== undefined) {
      return booking.refundAmount > 0 && !payment.refunds.some((refund) => refund.reason === 'BOOKING_CANCELLED') ? 'returning' : 'done';
    }
    return (booking.status === 'EXPIRED' || booking.status === 'CANCELLED') && payment.refunds.length === 0 ? 'late' : 'done';
  }
  // After the time limit an open attempt may still bring money, wherever the traveler comes from.
  if (isUnresolved(payment) && (returned || !waiting || payment.lastAttempt === 'UNKNOWN')) return 'unclear';
  if (!waiting) return 'done';
  if (!payment.available) return 'unavailable';
  return payment.lastAttempt === 'FAILED' ? 'failed' : 'open';
}
