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
import { usersApi } from '@/lib/api';
import { User } from '@/types';
import { Search, Download } from 'lucide-react';
import { format } from 'date-fns';

export function UsersPage() {
  const { t } = useTranslation();
  const navigate = useNavigate();
  const [page, setPage] = useState(1);
  const [search, setSearch] = useState('');
  const [roleFilter, setRoleFilter] = useState('');
  const [statusFilter, setStatusFilter] = useState('');

  const { data, isLoading } = useQuery({
    queryKey: ['users', page, search, roleFilter, statusFilter],
    queryFn: () =>
      usersApi.getUsers({
        page,
        pageSize: 20,
        search: search || undefined,
        role: roleFilter || undefined,
        status: statusFilter || undefined,
      }),
  });

  const getStatusBadge = (status: string) => {
    const variants: Record<string, 'success' | 'warning' | 'danger'> = {
      ACTIVE: 'success',
      SUSPENDED: 'warning',
      BANNED: 'danger',
    };
    return <Badge variant={variants[status] || 'default'}>{status}</Badge>;
  };

  const columns = [
    {
      key: 'email',
      header: 'User',
      render: (user: User) => (
        <div>
          <div style={{ fontWeight: '500' }}>
            {user.firstName} {user.lastName}
          </div>
          <div style={{ fontSize: '12px', color: 'var(--color-text-secondary)' }}>
            {user.email}
          </div>
        </div>
      ),
    },
    {
      key: 'role',
      header: 'Role',
      render: (user: User) => <Badge variant="info">{user.role}</Badge>,
    },
    {
      key: 'status',
      header: 'Status',
      render: (user: User) => getStatusBadge(user.status),
    },
    {
      key: 'createdAt',
      header: 'Joined',
      render: (user: User) => format(new Date(user.createdAt), 'PP'),
    },
    {
      key: 'lastLoginAt',
      header: 'Last Login',
      render: (user: User) =>
        user.lastLoginAt ? format(new Date(user.lastLoginAt), 'PP') : 'Never',
    },
    {
      key: 'actions',
      header: 'Actions',
      render: (user: User) => (
        <Button
          variant="secondary"
          onClick={(e) => {
            e.stopPropagation();
            navigate(`/users/${user.id}`);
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
        {t('users.title')}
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
              value={roleFilter}
              onChange={(e) => setRoleFilter(e.target.value)}
              options={[
                { value: '', label: 'All Roles' },
                { value: 'ADMIN', label: 'Admin' },
                { value: 'SUPPORT', label: 'Support' },
                { value: 'MODERATOR', label: 'Moderator' },
              ]}
              style={{ minWidth: '150px' }}
            />
            <Select
              value={statusFilter}
              onChange={(e) => setStatusFilter(e.target.value)}
              options={[
                { value: '', label: 'All Statuses' },
                { value: 'ACTIVE', label: 'Active' },
                { value: 'SUSPENDED', label: 'Suspended' },
                { value: 'BANNED', label: 'Banned' },
              ]}
              style={{ minWidth: '150px' }}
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
            onRowClick={(user) => navigate(`/users/${user.id}`)}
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
