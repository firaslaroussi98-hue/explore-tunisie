import { useState } from 'react';
import { useQuery } from '@tanstack/react-query';
import { useTranslation } from 'react-i18next';
import { useNavigate } from 'react-router-dom';
import { Card } from '@/components/ui/Card';
import { Table } from '@/components/ui/Table';
import { Input } from '@/components/ui/Input';
import { Select } from '@/components/ui/Select';
import { Badge } from '@/components/ui/Badge';
import { Button } from '@/components/ui/Button';
import { activitiesApi } from '@/lib/api';
import { Activity } from '@/types';
import { Search, Download } from 'lucide-react';
import { format } from 'date-fns';

export function ActivitiesPage() {
  const { t } = useTranslation();
  const navigate = useNavigate();
  const [page, setPage] = useState(1);
  const [search, setSearch] = useState('');
  const [statusFilter, setStatusFilter] = useState('');

  const { data, isLoading } = useQuery({
    queryKey: ['activities', page, search, statusFilter],
    queryFn: () =>
      activitiesApi.getActivities({
        page,
        pageSize: 20,
        search: search || undefined,
        status: statusFilter || undefined,
      }),
  });

  const getStatusBadge = (status: string) => {
    const variants: Record<string, 'success' | 'warning' | 'danger' | 'info'> = {
      APPROVED: 'success',
      PENDING: 'warning',
      REJECTED: 'danger',
      SUSPENDED: 'danger',
    };
    return <Badge variant={variants[status] || 'default'}>{status}</Badge>;
  };

  const columns = [
    {
      key: 'title',
      header: 'Activity',
      render: (activity: Activity) => (
        <div>
          <div style={{ fontWeight: '500' }}>{activity.title}</div>
          <div style={{ fontSize: '12px', color: 'var(--color-text-secondary)' }}>
            {activity.providerName}
          </div>
        </div>
      ),
    },
    {
      key: 'category',
      header: 'Category',
    },
    {
      key: 'destination',
      header: 'Destination',
    },
    {
      key: 'moderationStatus',
      header: 'Status',
      render: (activity: Activity) => getStatusBadge(activity.moderationStatus),
    },
    {
      key: 'submittedAt',
      header: 'Submitted',
      render: (activity: Activity) => format(new Date(activity.submittedAt), 'PP'),
    },
    {
      key: 'actions',
      header: 'Actions',
      render: (activity: Activity) => (
        <Button
          variant="secondary"
          onClick={(e) => {
            e.stopPropagation();
            navigate(`/activities/${activity.id}`);
          }}
        >
          View
        </Button>
      ),
    },
  ];

  return (
    <div>
      <div
        style={{
          display: 'flex',
          alignItems: 'center',
          justifyContent: 'space-between',
          marginBottom: '24px',
        }}
      >
        <h1 style={{ fontSize: '28px', fontWeight: '600' }}>
          {t('activities.title')}
        </h1>
        <Button
          variant="primary"
          onClick={() => navigate('/activities/moderation-queue')}
        >
          {t('activities.moderationQueue')}
        </Button>
      </div>

      <Card>
        <div style={{ padding: '20px', borderBottom: '1px solid var(--color-border)' }}>
          <div style={{ display: 'flex', gap: '12px' }}>
            <div style={{ flex: 1, position: 'relative' }}>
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
              value={statusFilter}
              onChange={(e) => setStatusFilter(e.target.value)}
              options={[
                { value: '', label: 'All Statuses' },
                { value: 'PENDING', label: 'Pending' },
                { value: 'APPROVED', label: 'Approved' },
                { value: 'REJECTED', label: 'Rejected' },
                { value: 'SUSPENDED', label: 'Suspended' },
              ]}
              style={{ minWidth: '200px' }}
            />
            <Button variant="secondary">
              <Download size={18} />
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
            onRowClick={(activity) => navigate(`/activities/${activity.id}`)}
            pagination={{
              page,
              pageSize: 20,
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
