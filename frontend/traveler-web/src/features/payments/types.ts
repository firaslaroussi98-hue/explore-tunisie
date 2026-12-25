export type PaymentStatus =
  | 'PENDING'
  | 'HOLD'
  | 'SUCCEEDED'
  | 'FAILED'
  | 'REFUNDED'
  | 'PARTIALLY_REFUNDED';

export type RefundStatus = 'REQUESTED' | 'PROCESSING' | 'COMPLETED' | 'FAILED';

export interface Payment {
  id: string;
  bookingId: string;
  amount: number;
  currency: string;
  status: PaymentStatus;
  provider: string;
  providerReference?: string;
  createdAt: string;
  updatedAt: string;
}

export interface Refund {
  id: string;
  paymentId: string;
  bookingId: string;
  amount: number;
  currency: string;
  status: RefundStatus;
  reason?: string;
  createdAt: string;
  processedAt?: string;
}

export interface CheckoutRequest {
  returnUrl?: string;
}

export interface CheckoutResponse {
  checkoutUrl: string;
  expiresAt: string;
}
