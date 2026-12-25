import { apiClient } from './client';
import type {
  Provider,
  Activity,
  CreateActivityDTO,
  Schedule,
  CreateScheduleDTO,
  Booking,
  Review,
  DashboardStats,
  Analytics,
} from '@/types';

// Provider API
export const providerApi = {
  getProfile: () => apiClient.get<Provider>('/provider/profile'),
  updateProfile: (data: Partial<Provider>) =>
    apiClient.put<Provider>('/provider/profile', data),
  uploadDocument: (file: File) =>
    apiClient.uploadFile('/provider/documents', file),
};

// Activities API
export const activitiesApi = {
  list: () => apiClient.get<Activity[]>('/provider/activities'),
  get: (id: string) => apiClient.get<Activity>(`/provider/activities/${id}`),
  create: (data: CreateActivityDTO) =>
    apiClient.post<Activity>('/provider/activities', data),
  update: (id: string, data: Partial<CreateActivityDTO>) =>
    apiClient.put<Activity>(`/provider/activities/${id}`, data),
  delete: (id: string) => apiClient.delete(`/provider/activities/${id}`),
  submitForReview: (id: string) =>
    apiClient.post<Activity>(`/provider/activities/${id}/submit`),
  publish: (id: string) =>
    apiClient.post<Activity>(`/provider/activities/${id}/publish`),
  uploadImage: (activityId: string, file: File) =>
    apiClient.uploadFile(`/provider/activities/${activityId}/images`, file),
  deleteImage: (activityId: string, imageId: string) =>
    apiClient.delete(`/provider/activities/${activityId}/images/${imageId}`),
  reorderImages: (activityId: string, imageIds: string[]) =>
    apiClient.put(`/provider/activities/${activityId}/images/order`, {
      imageIds,
    }),
};

// Schedules API
export const schedulesApi = {
  list: (activityId: string) =>
    apiClient.get<Schedule[]>(`/provider/activities/${activityId}/schedules`),
  create: (data: CreateScheduleDTO) =>
    apiClient.post<Schedule>('/provider/schedules', data),
  update: (id: string, data: Partial<CreateScheduleDTO>) =>
    apiClient.put<Schedule>(`/provider/schedules/${id}`, data),
  cancel: (id: string) =>
    apiClient.post<Schedule>(`/provider/schedules/${id}/cancel`),
  bulkCreate: (schedules: CreateScheduleDTO[]) =>
    apiClient.post<Schedule[]>('/provider/schedules/bulk', { schedules }),
};

// Bookings API
export const bookingsApi = {
  list: (params?: { status?: string; from?: string; to?: string }) => {
    const query = new URLSearchParams(params).toString();
    return apiClient.get<Booking[]>(`/provider/bookings?${query}`);
  },
  get: (id: string) => apiClient.get<Booking>(`/provider/bookings/${id}`),
  markCompleted: (id: string) =>
    apiClient.post<Booking>(`/provider/bookings/${id}/complete`),
  export: (params?: { from?: string; to?: string }) => {
    const query = new URLSearchParams(params).toString();
    return apiClient.get<Blob>(`/provider/bookings/export?${query}`);
  },
};

// Reviews API
export const reviewsApi = {
  list: (activityId?: string) => {
    const query = activityId ? `?activityId=${activityId}` : '';
    return apiClient.get<Review[]>(`/provider/reviews${query}`);
  },
  respond: (id: string, response: string) =>
    apiClient.post<Review>(`/provider/reviews/${id}/respond`, { response }),
};

// Dashboard API
export const dashboardApi = {
  getStats: () => apiClient.get<DashboardStats>('/provider/dashboard/stats'),
};

// Analytics API
export const analyticsApi = {
  get: (params?: { from?: string; to?: string }) => {
    const query = new URLSearchParams(params).toString();
    return apiClient.get<Analytics>(`/provider/analytics?${query}`);
  },
};

// Media API
export const mediaApi = {
  getPresignedUrl: (filename: string, contentType: string) =>
    apiClient.post<{ uploadUrl: string; fileUrl: string }>(
      '/provider/media/presigned-url',
      { filename, contentType }
    ),
  uploadToPresignedUrl: async (url: string, file: File) => {
    const response = await fetch(url, {
      method: 'PUT',
      headers: {
        'Content-Type': file.type,
      },
      body: file,
    });
    if (!response.ok) {
      throw new Error('Upload failed');
    }
  },
};
