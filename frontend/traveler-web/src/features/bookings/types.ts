export type BookingStatus =
  | 'PENDING_PAYMENT'
  | 'CONFIRMED'
  | 'COMPLETED'
  | 'CANCELLED'
  | 'EXPIRED';

export type AgeGroup = 'ADULT' | 'CHILD' | 'INFANT';

export type CancellationRequestStatus = 'REQUESTED' | 'APPROVED' | 'REJECTED';

export interface Participant {
  fullName: string;
  ageGroup: AgeGroup;
}

export interface Schedule {
  id: string;
  activityId: string;
  startTime: string;
  endTime: string;
  totalCapacity: number;
  remainingCapacity: number;
  priceAmount: number;
  priceCurrency: string;
  status: 'OPEN' | 'FULL' | 'CANCELLED';
}

export interface BookingSummary {
  id: string;
  scheduleId: string;
  userId: string;
  status: BookingStatus;
  participantsCount: number;
  totalAmount: number;
  currency: string;
  activityTitle: string;
  activitySlug: string;
  startTime: string;
  createdAt: string;
  holdExpiresAt?: string;
}

export interface BookingDetail extends BookingSummary {
  participants: Participant[];
  unitPrice: number;
  activitySummary?: string;
  activityDuration?: number;
  meetingPoint?: string;
  providerName?: string;
  cancellationRequest?: {
    id: string;
    status: CancellationRequestStatus;
    reason?: string;
    requestedAt: string;
  };
}

export interface CreateBookingRequest {
  scheduleId: string;
  participantsCount: number;
  participants: Participant[];
}

export interface CancellationRequest {
  reason?: string;
}
