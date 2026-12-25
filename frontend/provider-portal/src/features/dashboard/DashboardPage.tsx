import React from 'react';
import { useQuery } from '@tanstack/react-query';
import { notBuilt } from '@shared/Portal';
import { dashboardApi } from '@/lib/api';
import { StatCard } from '@/components/ui/StatCard';
import { Card, CardHeader, CardTitle } from '@/components/ui/Card';
import { Table } from '@/components/ui/Table';
import { Badge } from '@/components/ui/Badge';
import { Button } from '@/components/ui/Button';
import { Link } from 'react-router';
import {
  DollarSign,
  Calendar,
  Star,
  Package,
  ArrowRight,
} from 'lucide-react';
import { formatCurrency, formatDateTime } from '@/lib/utils';
import type { Booking } from '@/types';

export const DashboardPage: React.FC = () => {
  const { data: stats, isLoading: statsLoading } = useQuery({
    queryKey: ['dashboard-stats'],
    queryFn: dashboardApi.getStats,
  });

  const { data: recentBookings, isLoading: bookingsLoading } = useQuery({
    queryKey: ['recent-bookings'],
    queryFn: (): Promise<Booking[]> => notBuilt(),
  });

  const bookingColumns = [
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
    },
    {
      key: 'userName',
      header: 'Customer',
    },
    {
      key: 'scheduleDate',
      header: 'Date',
      render: (booking: Booking) => formatDateTime(booking.scheduleDate),
    },
    {
      key: 'participants',
      header: 'Participants',
    },
    {
      key: 'totalPrice',
      header: 'Amount',
      render: (booking: Booking) =>
        formatCurrency(booking.totalPrice, booking.currency),
    },
    {
      key: 'status',
      header: 'Status',
      render: (booking: Booking) => (
        <Badge
          variant={
            booking.status === 'CONFIRMED'
              ? 'success'
              : booking.status === 'CANCELLED'
              ? 'error'
              : 'default'
          }
        >
          {booking.status}
        </Badge>
      ),
    },
  ];

  if (statsLoading) {
    return (
      <div className="flex items-center justify-center h-64">
        <div className="animate-spin rounded-full h-12 w-12 border-b-2 border-blue-600" />
      </div>
    );
  }

  return (
    <div className="space-y-6">
      <div className="flex items-center justify-between">
        <h1 className="text-3xl font-bold text-gray-900">Dashboard</h1>
        <Link to="/activities/new">
          <Button>Create Activity</Button>
        </Link>
      </div>

      {/* Stats Grid */}
      <div className="grid grid-cols-1 gap-6 sm:grid-cols-2 lg:grid-cols-4">
        <StatCard
          title="Upcoming Bookings"
          value={stats?.upcomingBookings || 0}
          icon={<Calendar className="w-6 h-6 text-blue-600" />}
        />
        <StatCard
          title="Total Revenue"
          value={formatCurrency(stats?.totalRevenue || 0, stats?.currency || 'TND')}
          icon={<DollarSign className="w-6 h-6 text-green-600" />}
        />
        <StatCard
          title="Average Rating"
          value={(stats?.averageRating || 0).toFixed(1)}
          icon={<Star className="w-6 h-6 text-yellow-600" />}
        />
        <StatCard
          title="Active Activities"
          value={stats?.activeActivities || 0}
          icon={<Package className="w-6 h-6 text-purple-600" />}
        />
      </div>

      {/* Quick Actions */}
      <Card>
        <CardHeader>
          <CardTitle>Quick Actions</CardTitle>
        </CardHeader>
        <div className="grid grid-cols-1 gap-4 sm:grid-cols-3">
          <Link to="/activities/new">
            <Button variant="outline" className="w-full">
              Create New Activity
            </Button>
          </Link>
          <Link to="/schedules">
            <Button variant="outline" className="w-full">
              Manage Schedules
            </Button>
          </Link>
          <Link to="/bookings">
            <Button variant="outline" className="w-full">
              View All Bookings
            </Button>
          </Link>
        </div>
      </Card>

      {/* Recent Bookings */}
      <Card padding={false}>
        <div className="p-6 border-b border-gray-200">
          <div className="flex items-center justify-between">
            <CardTitle>Recent Bookings</CardTitle>
            <Link to="/bookings">
              <Button variant="ghost" size="sm">
                View All
                <ArrowRight className="w-4 h-4 ml-2" />
              </Button>
            </Link>
          </div>
        </div>
        <Table
          data={recentBookings?.slice(0, 5) || []}
          columns={bookingColumns}
          loading={bookingsLoading}
          emptyMessage="No recent bookings"
        />
      </Card>

      {/* Alerts */}
      {stats?.pendingActivities && stats.pendingActivities > 0 && (
        <Card className="bg-yellow-50 border-yellow-200">
          <div className="flex items-center justify-between">
            <div>
              <h4 className="font-semibold text-yellow-900">
                Activities Pending Review
              </h4>
              <p className="text-sm text-yellow-700 mt-1">
                You have {stats.pendingActivities} activities awaiting moderation
              </p>
            </div>
            <Link to="/activities">
              <Button variant="outline" size="sm">
                View Activities
              </Button>
            </Link>
          </div>
        </Card>
      )}
    </div>
  );
};
