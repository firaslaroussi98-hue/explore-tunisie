import { useQuery } from '@tanstack/react-query';
import { useTranslation } from 'react-i18next';
import { Card } from '@/components/ui/Card';
import { dashboardApi } from '@/lib/api';
import {
  Users,
  Building2,
  Activity,
  Calendar,
  AlertCircle,
  FileText,
  Star,
  DollarSign,
  TrendingUp,
} from 'lucide-react';
import { format } from 'date-fns';

export function DashboardPage() {
  const { t } = useTranslation();

  const { data: metrics, isLoading } = useQuery({
    queryKey: ['dashboard-metrics'],
    queryFn: () => dashboardApi.getMetrics(),
  });

  const { data: recentActivities } = useQuery({
    queryKey: ['dashboard-recent-activities'],
    queryFn: () => dashboardApi.getRecentActivities(10),
  });

  const { data: alerts } = useQuery({
    queryKey: ['dashboard-alerts'],
    queryFn: () => dashboardApi.getAlerts(),
  });

  if (isLoading) {
    return (
      <div style={{ padding: '40px', textAlign: 'center' }}>
        {t('common.loading')}
      </div>
    );
  }

  const statCards = [
    {
      label: 'Total Users',
      value: metrics?.totalUsers || 0,
      icon: Users,
      color: '#3b82f6',
    },
    {
      label: 'Total Providers',
      value: metrics?.totalProviders || 0,
      icon: Building2,
      color: '#8b5cf6',
    },
    {
      label: 'Total Activities',
      value: metrics?.totalActivities || 0,
      icon: Activity,
      color: '#10b981',
    },
    {
      label: 'Total Bookings',
      value: metrics?.totalBookings || 0,
      icon: Calendar,
      color: '#f59e0b',
    },
  ];

  const actionCards = [
    {
      label: 'Pending Verifications',
      value: metrics?.pendingVerifications || 0,
      icon: Building2,
      color: '#f59e0b',
    },
    {
      label: 'Pending Moderations',
      value: metrics?.pendingModerations || 0,
      icon: Activity,
      color: '#f59e0b',
    },
    {
      label: 'Pending Reviews',
      value: metrics?.pendingReviews || 0,
      icon: Star,
      color: '#f59e0b',
    },
    {
      label: 'Open Reports',
      value: metrics?.openReports || 0,
      icon: AlertCircle,
      color: '#ef4444',
    },
  ];

  return (
    <div>
      <h1 style={{ fontSize: '28px', fontWeight: '600', marginBottom: '24px' }}>
        {t('dashboard.title')}
      </h1>

      <div
        style={{
          display: 'grid',
          gridTemplateColumns: 'repeat(auto-fit, minmax(240px, 1fr))',
          gap: '20px',
          marginBottom: '32px',
        }}
      >
        {statCards.map((stat) => {
          const Icon = stat.icon;
          return (
            <Card key={stat.label}>
              <div style={{ padding: '20px' }}>
                <div
                  style={{
                    display: 'flex',
                    alignItems: 'center',
                    justifyContent: 'space-between',
                    marginBottom: '12px',
                  }}
                >
                  <div
                    style={{
                      fontSize: '14px',
                      color: 'var(--color-text-secondary)',
                    }}
                  >
                    {stat.label}
                  </div>
                  <div
                    style={{
                      width: '40px',
                      height: '40px',
                      borderRadius: '8px',
                      backgroundColor: `${stat.color}20`,
                      display: 'flex',
                      alignItems: 'center',
                      justifyContent: 'center',
                    }}
                  >
                    <Icon size={20} style={{ color: stat.color }} />
                  </div>
                </div>
                <div style={{ fontSize: '32px', fontWeight: '600' }}>
                  {stat.value.toLocaleString()}
                </div>
              </div>
            </Card>
          );
        })}
      </div>

      <h2
        style={{
          fontSize: '20px',
          fontWeight: '600',
          marginBottom: '16px',
        }}
      >
        {t('dashboard.pendingActions')}
      </h2>

      <div
        style={{
          display: 'grid',
          gridTemplateColumns: 'repeat(auto-fit, minmax(240px, 1fr))',
          gap: '20px',
          marginBottom: '32px',
        }}
      >
        {actionCards.map((action) => {
          const Icon = action.icon;
          return (
            <Card key={action.label}>
              <div style={{ padding: '20px' }}>
                <div
                  style={{
                    display: 'flex',
                    alignItems: 'center',
                    gap: '12px',
                    marginBottom: '12px',
                  }}
                >
                  <div
                    style={{
                      width: '36px',
                      height: '36px',
                      borderRadius: '6px',
                      backgroundColor: `${action.color}20`,
                      display: 'flex',
                      alignItems: 'center',
                      justifyContent: 'center',
                    }}
                  >
                    <Icon size={18} style={{ color: action.color }} />
                  </div>
                  <div
                    style={{
                      fontSize: '14px',
                      color: 'var(--color-text-secondary)',
                    }}
                  >
                    {action.label}
                  </div>
                </div>
                <div style={{ fontSize: '28px', fontWeight: '600' }}>
                  {action.value}
                </div>
              </div>
            </Card>
          );
        })}
      </div>

      <div style={{ display: 'grid', gridTemplateColumns: '1fr 1fr', gap: '20px' }}>
        <Card title={t('dashboard.recentActivity')}>
          <div>
            {recentActivities && recentActivities.length > 0 ? (
              recentActivities.map((activity: any, index: number) => (
                <div
                  key={index}
                  style={{
                    padding: '12px 0',
                    borderBottom:
                      index < recentActivities.length - 1
                        ? '1px solid var(--color-border)'
                        : 'none',
                  }}
                >
                  <div style={{ fontSize: '14px', marginBottom: '4px' }}>
                    {activity.description}
                  </div>
                  <div
                    style={{
                      fontSize: '12px',
                      color: 'var(--color-text-secondary)',
                    }}
                  >
                    {format(new Date(activity.timestamp), 'PPp')}
                  </div>
                </div>
              ))
            ) : (
              <div
                style={{
                  padding: '20px',
                  textAlign: 'center',
                  color: 'var(--color-text-secondary)',
                }}
              >
                {t('common.noData')}
              </div>
            )}
          </div>
        </Card>

        <Card title={t('dashboard.alerts')}>
          <div>
            {alerts && alerts.length > 0 ? (
              alerts.map((alert: any, index: number) => (
                <div
                  key={index}
                  style={{
                    padding: '12px',
                    marginBottom: index < alerts.length - 1 ? '8px' : 0,
                    backgroundColor: 'var(--color-bg-secondary)',
                    borderRadius: '6px',
                    borderLeft: `3px solid ${
                      alert.severity === 'high'
                        ? 'var(--color-danger)'
                        : 'var(--color-warning)'
                    }`,
                  }}
                >
                  <div style={{ fontSize: '14px', marginBottom: '4px' }}>
                    {alert.message}
                  </div>
                  <div
                    style={{
                      fontSize: '12px',
                      color: 'var(--color-text-secondary)',
                    }}
                  >
                    {format(new Date(alert.timestamp), 'PPp')}
                  </div>
                </div>
              ))
            ) : (
              <div
                style={{
                  padding: '20px',
                  textAlign: 'center',
                  color: 'var(--color-text-secondary)',
                }}
              >
                No alerts
              </div>
            )}
          </div>
        </Card>
      </div>
    </div>
  );
}
