import { useState } from 'react';
import { useQuery } from '@tanstack/react-query';
import { useTranslation } from 'react-i18next';
import { Card } from '@/components/ui/Card';
import { Input } from '@/components/ui/Input';
import { Select } from '@/components/ui/Select';
import { Button } from '@/components/ui/Button';
import { auditApi } from '@/lib/api';
import { AuditLog } from '@/types';
import { Search, Download } from 'lucide-react';
import { format } from 'date-fns';
import { Table } from '@/components/ui/Table';

export function AuditLogPage() {
  const { t } = useTranslation();
  const [page, setPage] = useState(1);
  const [search, setSearch] = useState('');
  const [actionFilter, setActionFilter] = useState('');
  const [resourceTypeFilter, setResourceTypeFilter] = useState('');

  const { data, isLoading } = useQuery({
    queryKey: ['audit-logs', page, search, actionFilter, resourceTypeFilter],
    queryFn: () =>
      auditApi.getLogs({
        page,
        pageSize: 50,
        action: actionFilter || undefined,
        resourceType: resourceTypeFilter || undefined,
      }),
  });

  const columns = [
    {
      key: 'timestamp',
      header: 'Timestamp',
      render: (log: AuditLog) => format(new Date(log.timestamp), 'PPp'),
    },
    {
      key: 'userEmail',
      header: 'User',
      render: (log: AuditLog) => (
        <div>
          <div style={{ fontSize: '14px' }}>{log.userEmail}</div>
          <div
            style={{
              fontSize: '12px',
              color: 'var(--color-text-secondary)',
              fontFamily: 'monospace',
            }}
          >
            {log.userId.substring(0, 8)}
          </div>
        </div>
      ),
    },
    {
      key: 'action',
      header: 'Action',
      render: (log: AuditLog) => (
        <span
          style={{
            fontFamily: 'monospace',
            fontSize: '13px',
            padding: '4px 8px',
            backgroundColor: 'var(--color-bg-tertiary)',
            borderRadius: '4px',
          }}
        >
          {log.action}
        </span>
      ),
    },
    {
      key: 'resourceType',
      header: 'Resource Type',
    },
    {
      key: 'resourceId',
      header: 'Resource ID',
      render: (log: AuditLog) => (
        <span style={{ fontFamily: 'monospace', fontSize: '13px' }}>
          {log.resourceId.substring(0, 8)}
        </span>
      ),
    },
    {
      key: 'ipAddress',
      header: 'IP Address',
      render: (log: AuditLog) => (
        <span style={{ fontFamily: 'monospace', fontSize: '13px' }}>
          {log.ipAddress}
        </span>
      ),
    },
  ];

  return (
    <div>
      <h1 style={{ fontSize: '28px', fontWeight: '600', marginBottom: '24px' }}>
        {t('nav.audit')}
      </h1>

      <Card>
        <div style={{ padding: '20px', borderBottom: '1px solid var(--color-border)' }}>
          <div style={{ display: 'flex', gap: '12px', flexWrap: 'wrap' }}>
            <div style={{ flex: 1, minWidth: '200px', position: 'relative' }}>
              <Search
                size={20}
                style={{
                  position: 'absolute',
                  left: '12px',
                  top: '50%',
                  transform: 'translateY(-50%)',
                  color: 'var(--color-text-secondary)',
                }}
              />
              <Input
                type="search"
                value={search}
                onChange={(e) => setSearch(e.target.value)}
                placeholder={t('common.search')}
                style={{ paddingLeft: '40px' }}
              />
            </div>
            <Select
              value={actionFilter}
              onChange={(e) => setActionFilter(e.target.value)}
              options={[
                { value: '', label: 'All Actions' },
                { value: 'CREATE', label: 'Create' },
                { value: 'UPDATE', label: 'Update' },
                { value: 'DELETE', label: 'Delete' },
                { value: 'APPROVE', label: 'Approve' },
                { value: 'REJECT', label: 'Reject' },
                { value: 'SUSPEND', label: 'Suspend' },
              ]}
              style={{ minWidth: '150px' }}
            />
            <Select
              value={resourceTypeFilter}
              onChange={(e) => setResourceTypeFilter(e.target.value)}
              options={[
                { value: '', label: 'All Types' },
                { value: 'PROVIDER', label: 'Provider' },
                { value: 'ACTIVITY', label: 'Activity' },
                { value: 'BOOKING', label: 'Booking' },
                { value: 'USER', label: 'User' },
                { value: 'REVIEW', label: 'Review' },
              ]}
              style={{ minWidth: '150px' }}
            />
            <Button variant="secondary">
              <Download size={18} style={{ marginRight: '8px' }} />
              {t('common.export')}
            </Button>
          </div>
        </div>

        {isLoading ? (
          <div style={{ padding: '40px', textAlign: 'center' }}>
            {t('common.loading')}
          </div>
        ) : data && data.data.length > 0 ? (
          <Table
            columns={columns}
            data={data.data}
            pagination={{
              page,
              pageSize: 50,
              total: data.total,
              onPageChange: setPage,
            }}
          />
        ) : (
          <div style={{ padding: '40px', textAlign: 'center' }}>
            {t('common.noData')}
          </div>
        )}
      </Card>
    </div>
  );
}
