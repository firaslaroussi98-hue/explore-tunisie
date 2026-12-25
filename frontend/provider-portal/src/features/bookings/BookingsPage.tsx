import React, { useState } from 'react';
import { useQuery } from '@tanstack/react-query';
import { bookingsApi } from '@/lib/api';
import { Card, CardHeader, CardTitle } from '@/components/ui/Card';
import { Table } from '@/components/ui/Table';
import { Badge } from '@/components/ui/Badge';
import { Button } from '@/components/ui/Button';
import { Select } from '@/components/ui/Select';
import { Download, Eye } from 'lucide-react';
import { formatCurrency, formatDateTime, exportToCSV } from '@/lib/utils';
import type { Booking } from '@/types';

export const BookingsPage: React.FC = () => {
  const [statusFilter, setStatusFilter] = useState<string>('');

  const { data: bookings, isLoading } = useQuery({
    queryKey: ['bookings', statusFilter],
    queryFn: () =>
      bookingsApi.list(statusFilter ? { status: statusFilter } : undefined),
  });

  const getStatusVariant = (status: Booking['status']) => {
    switch (status) {
      case 'CONFIRMED':
        return 'success';
      case 'COMPLETED':
        return 'info';
      case 'CANCELLED':
        return 'error';
      default:
        return 'default';
    }
  };

  const handleExport = () => {
    if (!bookings) return;

    const exportData = bookings.map((booking) => ({
      Reference: booking.bookingReference,
      Activity: booking.activityTitle,
      Customer: booking.userName,
      Email: booking.userEmail,
      Date: booking.scheduleDate,
      Time: booking.scheduleTime,
      Participants: booking.participants,
      Amount: `${booking.totalPrice} ${booking.currency}`,
      Status: booking.status,
      'Booked At': booking.createdAt,
    }));

    exportToCSV(exportData, `bookings-${new Date().toISOString().split('T')[0]}.csv`);
  };

  const columns = [
    {
      key: 'bookingReference',
      header: 'Reference',
      render: (booking: Booking) => (
        <span className="font-medium text-gray-900">
          {booking.bookingReference}
        </span>
      ),
    },
    {
      key: 'activityTitle',
      header: 'Activity',
      render: (booking: Booking) => (
        <div>
          <div className="font-medium text-gray-900">{booking.activityTitle}</div>
        </div>
      ),
    },
    {
      key: 'userName',
      header: 'Customer',
      render: (booking: Booking) => (
        <div>
          <div className="font-medium text-gray-900">{booking.userName}</div>
          <div className="text-sm text-gray-500">{booking.userEmail}</div>
        </div>
      ),
    },
    {
      key: 'scheduleDate',
      header: 'Date & Time',
      render: (booking: Booking) => (
        <div>
          <div className="font-medium text-gray-900">
            {formatDateTime(booking.scheduleDate)}
          </div>
          <div className="text-sm text-gray-500">{booking.scheduleTime}</div>
        </div>
      ),
    },
    {
      key: 'participants',
      header: 'Participants',
      render: (booking: Booking) => (
        <span className="font-medium">{booking.participants}</span>
      ),
    },
    {
      key: 'totalPrice',
      header: 'Amount',
      render: (booking: Booking) => (
        <span className="font-medium">
          {formatCurrency(booking.totalPrice, booking.currency)}
        </span>
      ),
    },
    {
      key: 'status',
      header: 'Status',
      render: (booking: Booking) => (
        <Badge variant={getStatusVariant(booking.status)}>
          {booking.status}
        </Badge>
      ),
    },
    {
      key: 'actions',
      header: 'Actions',
      render: (booking: Booking) => (
        <div className="flex items-center space-x-2">
          <Button variant="ghost" size="sm">
            <Eye className="w-4 h-4" />
          </Button>
        </div>
      ),
    },
  ];

  return (
    <div className="space-y-6">
      <div className="flex items-center justify-between">
        <h1 className="text-3xl font-bold text-gray-900">Bookings</h1>
        <Button onClick={handleExport} variant="outline">
          <Download className="w-4 h-4 mr-2" />
          Export CSV
        </Button>
      </div>

      <Card padding={false}>
        <div className="p-6 border-b border-gray-200">
          <div className="flex items-center justify-between">
            <CardTitle>All Bookings</CardTitle>
            <div className="w-48">
              <Select
                value={statusFilter}
                onChange={(e) => setStatusFilter(e.target.value)}
                options={[
                  { value: '', label: 'All Status' },
                  { value: 'CONFIRMED', label: 'Confirmed' },
                  { value: 'COMPLETED', label: 'Completed' },
                  { value: 'CANCELLED', label: 'Cancelled' },
                ]}
              />
            </div>
          </div>
        </div>
        <Table
          data={bookings || []}
          columns={columns}
          loading={isLoading}
          emptyMessage="No bookings found"
        />
      </Card>
    </div>
  );
};
