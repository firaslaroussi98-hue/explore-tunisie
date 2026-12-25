import { apiClient } from '../client';
import type { AuditLog, PaginatedResponse } from '@/types';

export interface AuditFilters {
  userId?: string;
  action?: string;
  resourceType?: string;
  resourceId?: string;
  dateFrom?: string;
  dateTo?: string;
  page?: number;
  pageSize?: number;
}

export const auditApi = {
  getLogs: (filters: AuditFilters) =>
    apiClient.get<PaginatedResponse<AuditLog>>('/admin/audit', filters),

  exportLogs: (filters: AuditFilters) =>
    apiClient.get<Blob>('/admin/audit/export', filters),
};
