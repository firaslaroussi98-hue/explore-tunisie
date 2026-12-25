import { notBuilt } from '@shared/Portal';
import type {
  User,
  UserFilters,
  PaginatedResponse,
  SuspensionAction,
} from '@/types';

export const usersApi = {
  getUsers: (_filters: UserFilters): Promise<PaginatedResponse<User>> => notBuilt(),

  getUser: (_id: string): Promise<User> => notBuilt(),

  suspendUser: (_action: SuspensionAction): Promise<void> => notBuilt(),

  updateUserRole: (_userId: string, _role: string): Promise<void> => notBuilt(),

  getUserActivity: (_userId: string): Promise<unknown[]> => notBuilt(),
};
