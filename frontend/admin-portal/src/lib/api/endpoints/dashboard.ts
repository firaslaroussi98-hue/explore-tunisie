import { notBuilt } from '@shared/Portal';
import type { DashboardMetrics, AnalyticsData } from '@/types';

export const dashboardApi = {
  getMetrics: (): Promise<DashboardMetrics> => notBuilt(),

  getAnalytics: (_params: { from?: string; to?: string }): Promise<AnalyticsData> => notBuilt(),

  getRecentActivities: (_limit: number = 10): Promise<{ description: string; timestamp: string }[]> => notBuilt(),

  getAlerts: (): Promise<{ severity: string; title: string; message: string; timestamp: string }[]> => notBuilt(),
};
