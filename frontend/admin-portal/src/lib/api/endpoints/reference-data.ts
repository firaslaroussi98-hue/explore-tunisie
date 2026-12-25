import { apiClient } from '../client';
import type { Category, Destination } from '@/types';

export const referenceDataApi = {
  // Categories
  getCategories: () => apiClient.get<Category[]>('/admin/categories'),

  getCategory: (id: string) =>
    apiClient.get<Category>(`/admin/categories/${id}`),

  createCategory: (data: Omit<Category, 'id' | 'createdAt' | 'updatedAt'>) =>
    apiClient.post<Category>('/admin/categories', data),

  updateCategory: (id: string, data: Partial<Category>) =>
    apiClient.put<Category>(`/admin/categories/${id}`, data),

  deleteCategory: (id: string) =>
    apiClient.delete<void>(`/admin/categories/${id}`),

  // Destinations
  getDestinations: () => apiClient.get<Destination[]>('/admin/destinations'),

  getDestination: (id: string) =>
    apiClient.get<Destination>(`/admin/destinations/${id}`),

  createDestination: (data: Omit<Destination, 'id' | 'createdAt' | 'updatedAt'>) =>
    apiClient.post<Destination>('/admin/destinations', data),

  updateDestination: (id: string, data: Partial<Destination>) =>
    apiClient.put<Destination>(`/admin/destinations/${id}`, data),

  deleteDestination: (id: string) =>
    apiClient.delete<void>(`/admin/destinations/${id}`),
};
