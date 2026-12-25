import { notBuilt } from '@shared/Portal';
import type { Category, Destination } from '@/types';

export const referenceDataApi = {
  // Categories
  getCategories: (): Promise<Category[]> => notBuilt(),

  getCategory: (_id: string): Promise<Category> => notBuilt(),

  createCategory: (_data: Omit<Category, 'id' | 'createdAt' | 'updatedAt'>): Promise<Category> => notBuilt(),

  updateCategory: (_id: string, _data: Partial<Category>): Promise<Category> => notBuilt(),

  deleteCategory: (_id: string): Promise<void> => notBuilt(),

  // Destinations
  getDestinations: (): Promise<Destination[]> => notBuilt(),

  getDestination: (_id: string): Promise<Destination> => notBuilt(),

  createDestination: (_data: Omit<Destination, 'id' | 'createdAt' | 'updatedAt'>): Promise<Destination> => notBuilt(),

  updateDestination: (_id: string, _data: Partial<Destination>): Promise<Destination> => notBuilt(),

  deleteDestination: (_id: string): Promise<void> => notBuilt(),
};
