import { notBuilt } from '@shared/Portal';
import type { Report, ReportFilters, PaginatedResponse } from '@/types';

export const reportsApi = {
  getReports: (_filters: ReportFilters): Promise<PaginatedResponse<Report>> => notBuilt(),

  getReport: (_id: string): Promise<Report> => notBuilt(),

  assignReport: (_reportId: string, _userId: string): Promise<void> => notBuilt(),

  updateReportStatus: (_reportId: string, _status: string): Promise<void> => notBuilt(),

  resolveReport: (_reportId: string, _resolution: string): Promise<void> => notBuilt(),
};
