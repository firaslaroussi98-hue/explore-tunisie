import { useQuery } from '@tanstack/react-query';
import { useRef } from 'react';
import { api, ApiError } from '@shared/api/client';
import type { MyBooking, Payment } from '@shared/api/types';
import { isUnresolved, paymentStep } from './payment';

/** The payment of a booking. It exists a moment after the booking, so a missing one is asked for again. */
export function usePayment(booking: string, status: MyBooking['status'] | undefined, returned: boolean) {
  // Coming back from the payment page, or after the time limit, is a good moment to ask the company once. Later answers come by themselves.
  const asked = useRef(false);
  return useQuery({
    queryKey: ['payment', booking],
    enabled: status !== undefined,
    retry: false,
    queryFn: async () => {
      const payment = await api<Payment>(`/payments/by-booking/${encodeURIComponent(booking)}`);
      const worthAsking = isUnresolved(payment) ? returned || status !== 'PENDING_PAYMENT' : returned && payment.lastAttempt === 'EXPIRED';
      if (asked.current || !worthAsking) return payment;
      asked.current = true;
      return api<Payment>(`/payments/${payment.id}/check`, { method: 'POST' }).catch(() => payment);
    },
    refetchInterval: ({ state: { data, error } }) => {
      const step = paymentStep(status, data, returned);
      if (step === 'preparing') return !error || error instanceof ApiError && error.status === 404 ? 1_500 : 10_000;
      // Finance may need days to clear an old one.
      if (step === 'unclear' && (status !== 'PENDING_PAYMENT' || data?.lastAttempt === 'UNKNOWN')) return 30_000;
      if (step === 'unclear' || step === 'confirming' || step === 'late') return 3_000;
      return step !== 'done' || data?.refunds.some((refund) => !refund.completedAt) ? 30_000 : false;
    },
  });
}
