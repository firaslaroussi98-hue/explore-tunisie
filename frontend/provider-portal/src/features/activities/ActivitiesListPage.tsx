import { useState } from 'react';
import { useQuery } from '@tanstack/react-query';
import type { ProviderActivity } from '@shared/api/types';
import { activitiesApi } from '@/lib/api';
import { Badge } from '@/components/ui/Badge';
import { Card } from '@/components/ui/Card';
import { Pager } from '@/components/ui/Pager';
import { Table } from '@/components/ui/Table';
import { formatCurrency } from '@/lib/utils';

const statusVariant: Partial<Record<string, 'success' | 'warning' | 'error' | 'info'>> = {
  PUBLISHED: 'success', PENDING_REVIEW: 'warning', REJECTED: 'error', SUSPENDED: 'error',
};

const columns = [
  { key: 'title', header: 'Activity', render: (activity: ProviderActivity) => activity.title ?? activity.slug },
  { key: 'durationMinutes', header: 'Duration', render: (activity: ProviderActivity) => (activity.durationMinutes ? `${activity.durationMinutes} min` : '') },
  { key: 'price', header: 'Price', render: (activity: ProviderActivity) => (
    activity.priceAmount && activity.priceCurrency ? formatCurrency(activity.priceAmount, activity.priceCurrency) : ''
  ) },
  { key: 'status', header: 'Status', render: (activity: ProviderActivity) => <Badge variant={statusVariant[activity.status ?? '']}>{(activity.status ?? '').replace('_', ' ')}</Badge> },
];

export function ActivitiesListPage() {
  const [page, setPage] = useState(0);
  const { data, isLoading } = useQuery({ queryKey: ['activities', page], queryFn: () => activitiesApi.list(page) });
  return (
    <div className="space-y-6">
      <h1 className="text-3xl font-bold text-gray-900">Activities</h1>
      <Card padding={false}>
        <Table data={data?.items ?? []} columns={columns} loading={isLoading} emptyMessage="You have no activities yet." />
        <Pager page={page} totalPages={data?.totalPages ?? 0} onChange={setPage} />
      </Card>
    </div>
  );
}
