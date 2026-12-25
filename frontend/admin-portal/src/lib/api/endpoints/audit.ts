import { notBuilt } from '@shared/Portal';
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
  getLogs: (_filters: AuditFilters): Promise<PaginatedResponse<AuditLog>> => notBuilt(),

  exportLogs: (_filters: AuditFilters): Promise<Blob> => notBuilt(),
};
