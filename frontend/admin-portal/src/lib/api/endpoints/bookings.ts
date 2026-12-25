import { notBuilt } from '@shared/Portal';
import type {
  Booking,
  BookingFilters,
  PaginatedResponse,
  RefundDecision,
} from '@/types';

export const bookingsApi = {
  getBookings: (_filters: BookingFilters): Promise<PaginatedResponse<Booking>> => notBuilt(),

  getBooking: (_id: string): Promise<Booking> => notBuilt(),

  cancelBooking: (_id: string, _reason: string): Promise<void> => notBuilt(),

  processRefund: (_decision: RefundDecision): Promise<void> => notBuilt(),

  getBookingTimeline: (_id: string): Promise<unknown[]> => notBuilt(),
};
