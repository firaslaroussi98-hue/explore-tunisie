import React from 'react';
import { useQuery } from '@tanstack/react-query';
import { activitiesApi } from '@/lib/api';
import { Card, CardHeader, CardTitle } from '@/components/ui/Card';
import { Table } from '@/components/ui/Table';
import { Badge } from '@/components/ui/Badge';
import { Button } from '@/components/ui/Button';
import { Link } from 'react-router-dom';
import { Plus, Edit, Eye } from 'lucide-react';
import { formatCurrency, formatDate } from '@/lib/utils';
import type { Activity } from '@/types';

export const ActivitiesListPage: React.FC = () => {
  const { data: activities, isLoading } = useQuery({
    queryKey: ['activities'],
    queryFn: activitiesApi.list,
  });

  const getStatusVariant = (status: Activity['status']) => {
    switch (status) {
      case 'PUBLISHED':
        return 'success';
      case 'APPROVED':
        return 'info';
      case 'PENDING_REVIEW':
        return 'warning';
      case 'REJECTED':
        return 'error';
      default:
        return 'default';
    }
  };

  const columns = [
    {
      key: 'title',
      header: 'Activity',
      render: (activity: Activity) => (
        <div>
          <div className="font-medium text-gray-900">{activity.title}</div>
          <div className="text-sm text-gray-500">{activity.category}</div>
        </div>
      ),
    },
    {
      key: 'destination',
      header: 'Destination',
    },
    {
      key: 'price',
      header: 'Price',
      render: (activity: Activity) =>
        formatCurrency(activity.price, activity.currency),
    },
    {
      key: 'rating',
      header: 'Rating',
      render: (activity: Activity) => (
        <div className="flex items-center">
          <span className="font-medium">
            {activity.rating ? activity.rating.toFixed(1) : 'N/A'}
          </span>
          {activity.reviewCount !== undefined && (
            <span className="ml-1 text-sm text-gray-500">
              ({activity.reviewCount})
            </span>
          )}
        </div>
      ),
    },
    {
      key: 'status',
      header: 'Status',
      render: (activity: Activity) => (
        <Badge variant={getStatusVariant(activity.status)}>
          {activity.status.replace('_', ' ')}
        </Badge>
      ),
    },
    {
      key: 'createdAt',
      header: 'Created',
      render: (activity: Activity) => formatDate(activity.createdAt),
    },
    {
      key: 'actions',
      header: 'Actions',
      render: (activity: Activity) => (
        <div className="flex items-center space-x-2">
          <Link to={`/activities/${activity.id}`}>
            <Button variant="ghost" size="sm">
              <Eye className="w-4 h-4" />
            </Button>
          </Link>
          <Link to={`/activities/${activity.id}/edit`}>
            <Button variant="ghost" size="sm">
              <Edit className="w-4 h-4" />
            </Button>
          </Link>
        </div>
      ),
    },
  ];

  return (
    <div className="space-y-6">
      <div className="flex items-center justify-between">
        <h1 className="text-3xl font-bold text-gray-900">Activities</h1>
        <Link to="/activities/new">
          <Button>
            <Plus className="w-4 h-4 mr-2" />
            Create Activity
          </Button>
        </Link>
      </div>

      <Card padding={false}>
        <div className="p-6 border-b border-gray-200">
          <CardTitle>All Activities</CardTitle>
        </div>
        <Table
          data={activities || []}
          columns={columns}
          loading={isLoading}
          emptyMessage="No activities yet. Create your first activity to get started!"
        />
      </Card>
    </div>
  );
};
