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
import { providersApi } from '@/lib/api';
import { Provider } from '@/types';
import { Search, Download } from 'lucide-react';
import { format } from 'date-fns';

export function ProvidersPage() {
  const { t } = useTranslation();
  const navigate = useNavigate();
  const [page, setPage] = useState(1);
  const [search, setSearch] = useState('');
  const [statusFilter, setStatusFilter] = useState('');

  const { data, isLoading } = useQuery({
    queryKey: ['providers', page, search, statusFilter],
    queryFn: () =>
      providersApi.getProviders({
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
      key: 'businessName',
      header: t('providers.businessName'),
      render: (provider: Provider) => (
        <div>
          <div style={{ fontWeight: '500' }}>{provider.businessName}</div>
          <div style={{ fontSize: '12px', color: 'var(--color-text-secondary)' }}>
            {provider.email}
          </div>
        </div>
      ),
    },
    {
      key: 'businessType',
      header: t('providers.businessType'),
    },
    {
      key: 'verificationStatus',
      header: t('providers.status'),
      render: (provider: Provider) => getStatusBadge(provider.verificationStatus),
    },
    {
      key: 'submittedAt',
      header: t('providers.submittedAt'),
      render: (provider: Provider) => format(new Date(provider.submittedAt), 'PP'),
    },
    {
      key: 'actions',
      header: t('common.actions'),
      render: (provider: Provider) => (
        <Button
          variant="secondary"
          onClick={(e) => {
            e.stopPropagation();
            navigate(`/providers/${provider.id}`);
          }}
        >
          {t('common.view')}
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
          {t('providers.title')}
        </h1>
        <Button
          variant="primary"
          onClick={() => navigate('/providers/verification-queue')}
        >
          {t('providers.verificationQueue')}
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
            onRowClick={(provider) => navigate(`/providers/${provider.id}`)}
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
