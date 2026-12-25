import { apiClient } from '../client';
import type { Report, ReportFilters, PaginatedResponse } from '@/types';

export const reportsApi = {
  getReports: (filters: ReportFilters) =>
    apiClient.get<PaginatedResponse<Report>>('/admin/reports', filters),

  getReport: (id: string) => apiClient.get<Report>(`/admin/reports/${id}`),

  assignReport: (reportId: string, userId: string) =>
    apiClient.patch<void>(`/admin/reports/${reportId}/assign`, { userId }),

  updateReportStatus: (reportId: string, status: string) =>
    apiClient.patch<void>(`/admin/reports/${reportId}/status`, { status }),

  resolveReport: (reportId: string, resolution: string) =>
    apiClient.post<void>(`/admin/reports/${reportId}/resolve`, { resolution }),
};
