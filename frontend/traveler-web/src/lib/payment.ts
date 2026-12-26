import type { MyBooking, Payment } from '@shared/api/types';

/**
 * What the page says about the payment:
 * preparing: the payment service has not heard of the booking yet; unavailable: nothing can be paid on this site;
 * open: can be paid; failed: the last try did not work; unclear: the payment company has not answered yet;
 * confirming: paid, the booking follows in a moment; late: paid after the places were given back; done: nothing to say.
 */
export type Step = 'preparing' | 'unavailable' | 'open' | 'failed' | 'unclear' | 'confirming' | 'late' | 'done';

export function isUnresolved(payment: Payment): boolean {
  return payment.lastAttempt === 'CREATED' || payment.lastAttempt === 'REDIRECTED' || payment.lastAttempt === 'UNKNOWN';
}

export function paymentStep(booking: MyBooking['status'] | undefined, payment: Payment | undefined, returned: boolean): Step {
  if (!booking) return 'done';
  const waiting = booking === 'PENDING_PAYMENT';
  if (!payment) return waiting ? 'preparing' : 'done';
  if (payment.status === 'SUCCEEDED') {
    if (waiting) return 'confirming';
    return (booking === 'EXPIRED' || booking === 'CANCELLED') && payment.refunds.length === 0 ? 'late' : 'done';
  }
  // After the time limit an open attempt may still bring money, wherever the traveler comes from.
  if (isUnresolved(payment) && (returned || !waiting || payment.lastAttempt === 'UNKNOWN')) return 'unclear';
  if (!waiting) return 'done';
  if (!payment.available) return 'unavailable';
  return payment.lastAttempt === 'FAILED' ? 'failed' : 'open';
}
