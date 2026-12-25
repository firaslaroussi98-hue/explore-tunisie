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
import { bookingsApi } from '@/lib/api';
import { Booking } from '@/types';
import { Search, Download } from 'lucide-react';
import { format } from 'date-fns';

export function BookingsPage() {
  const { t } = useTranslation();
  const navigate = useNavigate();
  const [page, setPage] = useState(1);
  const [search, setSearch] = useState('');
  const [statusFilter, setStatusFilter] = useState('');

  const { data, isLoading } = useQuery({
    queryKey: ['bookings', page, search, statusFilter],
    queryFn: () =>
      bookingsApi.getBookings({
        page,
        pageSize: 20,
        search: search || undefined,
        status: statusFilter || undefined,
      }),
  });

  const getStatusBadge = (status: string) => {
    const variants: Record<string, 'success' | 'warning' | 'danger' | 'info'> = {
      CONFIRMED: 'success',
      PENDING: 'warning',
      CANCELLED: 'danger',
      COMPLETED: 'info',
      REFUNDED: 'info',
    };
    return <Badge variant={variants[status] || 'default'}>{status}</Badge>;
  };

  const columns = [
    {
      key: 'id',
      header: 'Booking ID',
      render: (booking: Booking) => (
        <span style={{ fontFamily: 'monospace', fontSize: '13px' }}>
          {booking.id.substring(0, 8)}
        </span>
      ),
    },
    {
      key: 'activityTitle',
      header: 'Activity',
      render: (booking: Booking) => (
        <div>
          <div style={{ fontWeight: '500' }}>{booking.activityTitle}</div>
          <div style={{ fontSize: '12px', color: 'var(--color-text-secondary)' }}>
            {booking.providerName}
          </div>
        </div>
      ),
    },
    {
      key: 'userEmail',
      header: 'Customer',
    },
    {
      key: 'date',
      header: 'Date',
      render: (booking: Booking) => format(new Date(booking.date), 'PP'),
    },
    {
      key: 'totalAmount',
      header: 'Amount',
      render: (booking: Booking) => `${booking.totalAmount} TND`,
    },
    {
      key: 'status',
      header: 'Status',
      render: (booking: Booking) => getStatusBadge(booking.status),
    },
    {
      key: 'actions',
      header: 'Actions',
      render: (booking: Booking) => (
        <Button
          variant="secondary"
          onClick={(e) => {
            e.stopPropagation();
            navigate(`/bookings/${booking.id}`);
          }}
        >
          View
        </Button>
      ),
    },
  ];

  return (
    <div>
      <h1 style={{ fontSize: '28px', fontWeight: '600', marginBottom: '24px' }}>
        {t('bookings.title')}
      </h1>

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
                { value: 'CONFIRMED', label: 'Confirmed' },
                { value: 'CANCELLED', label: 'Cancelled' },
                { value: 'COMPLETED', label: 'Completed' },
                { value: 'REFUNDED', label: 'Refunded' },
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
            onRowClick={(booking) => navigate(`/bookings/${booking.id}`)}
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
