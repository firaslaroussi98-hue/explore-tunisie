import { expect, it } from 'vitest';
import type { MyBooking, Payment } from '@shared/api/types';
import { paymentStep, type Paying } from './payment';

const payment = (more: Partial<Payment> = {}): Payment =>
  ({ id: 'p', bookingId: 'b', amount: 100_000, currency: 'TND', status: 'PENDING', available: true, refunds: [], ...more });
const refund = { amount: 100_000, currency: 'TND', reason: 'LATE_PAYMENT' as const, requestedAt: '2026-12-26T10:00:00Z' };

it.each<[string, MyBooking['status'], Payment | undefined, boolean]>([
  ['preparing', 'PENDING_PAYMENT', undefined, false],
  ['done', 'CANCELLED', undefined, false],
  ['unavailable', 'PENDING_PAYMENT', payment({ available: false }), false],
  ['open', 'PENDING_PAYMENT', payment(), false],
  ['open', 'PENDING_PAYMENT', payment({ lastAttempt: 'REDIRECTED' }), false],
  ['unclear', 'PENDING_PAYMENT', payment({ lastAttempt: 'REDIRECTED' }), true],
  ['unclear', 'PENDING_PAYMENT', payment({ lastAttempt: 'UNKNOWN' }), false],
  ['failed', 'PENDING_PAYMENT', payment({ lastAttempt: 'FAILED' }), true],
  ['confirming', 'PENDING_PAYMENT', payment({ status: 'SUCCEEDED', lastAttempt: 'SUCCEEDED' }), true],
  ['late', 'EXPIRED', payment({ status: 'SUCCEEDED', lastAttempt: 'SUCCEEDED' }), false],
  ['done', 'EXPIRED', payment({ status: 'SUCCEEDED', refunds: [refund] }), false],
  ['unclear', 'EXPIRED', payment({ status: 'EXPIRED', lastAttempt: 'REDIRECTED' }), true],
  ['unclear', 'EXPIRED', payment({ status: 'EXPIRED', lastAttempt: 'REDIRECTED' }), false],
  ['done', 'EXPIRED', payment({ status: 'EXPIRED', lastAttempt: 'EXPIRED' }), false],
  ['done', 'EXPIRED', payment({ status: 'EXPIRED', lastAttempt: 'FAILED' }), true],
  ['done', 'CONFIRMED', payment({ status: 'SUCCEEDED', lastAttempt: 'SUCCEEDED' }), true],
])('says %s for a booking that is %s', (step, booking, one, returned) => {
  expect(paymentStep({ status: booking }, one, returned)).toBe(step);
});

it.each<[string, Paying['refundAmount'], Payment['refunds']]>([
  ['late', undefined, []], // nobody had paid when it was cancelled, and then money came
  ['done', undefined, [refund]],
  ['done', 0, []],
  ['returning', 50_000, []],
  ['returning', 50_000, [{ ...refund, reason: 'PAID_TWICE' }]],
  ['done', 50_000, [{ ...refund, amount: 50_000, reason: 'BOOKING_CANCELLED' }]],
])('says %s for a cancelled booking with %s to give back', (step, refundAmount, refunds) => {
  expect(paymentStep({ status: 'CANCELLED', refundAmount }, payment({ status: 'SUCCEEDED', refunds }), false)).toBe(step);
});
