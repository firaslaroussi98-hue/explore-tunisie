import { apiClient } from '../client';
import type {
  Booking,
  BookingFilters,
  PaginatedResponse,
  RefundDecision,
} from '@/types';

export const bookingsApi = {
  getBookings: (filters: BookingFilters) =>
    apiClient.get<PaginatedResponse<Booking>>('/admin/bookings', filters),

  getBooking: (id: string) =>
    apiClient.get<Booking>(`/admin/bookings/${id}`),

  cancelBooking: (id: string, reason: string) =>
    apiClient.post<void>(`/admin/bookings/${id}/cancel`, { reason }),

  processRefund: (decision: RefundDecision) =>
    apiClient.post<void>('/admin/bookings/refund', decision),

  getBookingTimeline: (id: string) =>
    apiClient.get<unknown[]>(`/admin/bookings/${id}/timeline`),
};
