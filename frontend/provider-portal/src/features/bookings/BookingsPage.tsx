import { useState } from 'react';
import { useQuery } from '@tanstack/react-query';
import type { BookingSummary } from '@shared/api/types';
import { bookingsApi } from '@/lib/api';
import { Badge } from '@/components/ui/Badge';
import { Card } from '@/components/ui/Card';
import { Pager } from '@/components/ui/Pager';
import { Table } from '@/components/ui/Table';
import { formatCurrency, formatDateTime } from '@/lib/utils';

const statusVariant: Partial<Record<string, 'success' | 'warning' | 'error' | 'info'>> = {
  CONFIRMED: 'success', PENDING_PAYMENT: 'warning', COMPLETED: 'info', CANCELLED: 'error',
};

const columns = [
  { key: 'activityTitle', header: 'Activity' },
  { key: 'participantsCount', header: 'Participants' },
  { key: 'total', header: 'Amount', render: (booking: BookingSummary) => formatCurrency(booking.totalAmount, booking.totalCurrency) },
  { key: 'createdAt', header: 'Booked on', render: (booking: BookingSummary) => (booking.createdAt ? formatDateTime(booking.createdAt) : '') },
  { key: 'status', header: 'Status', render: (booking: BookingSummary) => <Badge variant={statusVariant[booking.status ?? '']}>{(booking.status ?? '').replace('_', ' ')}</Badge> },
];

export function BookingsPage() {
  const [page, setPage] = useState(0);
  const { data, isLoading } = useQuery({ queryKey: ['bookings', page], queryFn: () => bookingsApi.list(page) });
  return (
    <div className="space-y-6">
      <h1 className="text-3xl font-bold text-gray-900">Bookings</h1>
      <Card padding={false}>
        <Table data={data?.items ?? []} columns={columns} loading={isLoading} emptyMessage="You have no bookings yet." />
        <Pager page={page} totalPages={data?.totalPages ?? 0} onChange={setPage} />
      </Card>
    </div>
  );
}
