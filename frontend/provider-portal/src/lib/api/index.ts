import { api } from '@shared/api/client';
import type { BookingSummary, Page, ProviderActivity } from '@shared/api/types';
import { notBuilt } from '@shared/Portal';
import type { Activity, Analytics, CreateActivityDTO, DashboardStats, Provider, Review } from '@/types';

export const activitiesApi = {
  list: (page: number) => api<Page<ProviderActivity>>(`/provider/activities?page=${page}`),
  create: (_data: CreateActivityDTO): Promise<Activity> => notBuilt(),
};

export const bookingsApi = {
  list: (page: number) => api<Page<BookingSummary>>(`/provider/bookings?page=${page}`),
};

/* The screens below were drawn before their services. Each call fails clearly until it is connected. */
export const providerApi = {
  getProfile: (): Promise<Provider> => notBuilt(),
  updateProfile: (_data: Partial<Provider>): Promise<Provider> => notBuilt(),
  uploadDocument: (_file: File): Promise<{ url: string }> => notBuilt(),
};

export const reviewsApi = {
  list: (): Promise<Review[]> => notBuilt(),
};

export const dashboardApi = {
  getStats: (): Promise<DashboardStats> => notBuilt(),
};

export const analyticsApi = {
  get: (_period: { from?: string; to?: string }): Promise<Analytics> => notBuilt(),
};
