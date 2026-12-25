import { notBuilt } from '@shared/Portal';
import type {
  Activity,
  ActivityFilters,
  PaginatedResponse,
  ModerationDecision,
  SuspensionAction,
} from '@/types';

export const activitiesApi = {
  getActivities: (_filters: ActivityFilters): Promise<PaginatedResponse<Activity>> => notBuilt(),

  getActivity: (_id: string): Promise<Activity> => notBuilt(),

  getPendingModerations: (_page = 1, _pageSize = 20): Promise<PaginatedResponse<Activity>> => notBuilt(),

  moderateActivity: (_decision: ModerationDecision): Promise<void> => notBuilt(),

  suspendActivity: (_action: SuspensionAction): Promise<void> => notBuilt(),

  getActivityHistory: (_activityId: string): Promise<unknown[]> => notBuilt(),
};
