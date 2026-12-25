import { useQuery, useMutation, useQueryClient } from '@tanstack/react-query';
import { apiClient } from '@/lib/api/client';
import type { PageResponse } from '@/lib/api/types';
import type {
  BookingSummary,
  BookingDetail,
  CreateBookingRequest,
  CancellationRequest,
} from '../types';

export function useBookings(page = 0, size = 20) {
  return useQuery({
    queryKey: ['bookings', 'me', page, size],
    queryFn: async () => {
      const response = await apiClient.get<PageResponse<BookingSummary>>(
        `/me/bookings`,
        { params: { page, size } }
      );
      return response.data;
    },
  });
}

export function useBooking(id: string | undefined) {
  return useQuery({
    queryKey: ['bookings', id],
    queryFn: async () => {
      if (!id) throw new Error('Booking ID is required');
      const response = await apiClient.get<BookingDetail>(`/bookings/${id}`);
      return response.data;
    },
    enabled: !!id,
  });
}

export function useCreateBooking() {
  const queryClient = useQueryClient();

  return useMutation({
    mutationFn: async (data: CreateBookingRequest) => {
      const response = await apiClient.post<BookingDetail>('/bookings', data);
      return response.data;
    },
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ['bookings'] });
    },
  });
}

export function useRequestCancellation() {
  const queryClient = useQueryClient();

  return useMutation({
    mutationFn: async ({
      bookingId,
      reason,
    }: {
      bookingId: string;
      reason?: string;
    }) => {
      const data: CancellationRequest = reason ? { reason } : {};
      const response = await apiClient.post(
        `/bookings/${bookingId}/cancellation-requests`,
        data
      );
      return response.data;
    },
    onSuccess: (_, variables) => {
      queryClient.invalidateQueries({ queryKey: ['bookings', variables.bookingId] });
      queryClient.invalidateQueries({ queryKey: ['bookings', 'me'] });
    },
  });
}
