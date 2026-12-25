import { useState } from 'react';
import { useQuery, useMutation, useQueryClient } from '@tanstack/react-query';
import { useParams, useNavigate } from 'react-router-dom';
import { useTranslation } from 'react-i18next';
import { Card } from '@/components/ui/Card';
import { Badge } from '@/components/ui/Badge';
import { Button } from '@/components/ui/Button';
import { Modal } from '@/components/ui/Modal';
import { reportsApi } from '@/lib/api';
import { format } from 'date-fns';
import { ArrowLeft, CheckCircle, XCircle } from 'lucide-react';

export function ReportDetailsPage() {
  const { id } = useParams<{ id: string }>();
  const { t } = useTranslation();
  const navigate = useNavigate();
  const queryClient = useQueryClient();
  const [showResolveModal, setShowResolveModal] = useState(false);
  const [resolution, setResolution] = useState('');

  const { data: report, isLoading } = useQuery({
    queryKey: ['report', id],
    queryFn: () => reportsApi.getReport(id!),
    enabled: !!id,
  });

  const resolveMutation = useMutation({
    mutationFn: (resolution: string) => reportsApi.resolveReport(id!, resolution),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ['report', id] });
      setShowResolveModal(false);
      setResolution('');
    },
  });

  const updateStatusMutation = useMutation({
    mutationFn: (status: string) => reportsApi.updateReportStatus(id!, status),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ['report', id] });
    },
  });

  const handleResolve = () => {
    resolveMutation.mutate(resolution);
  };

  if (isLoading || !report) {
    return (
      <div style={{ padding: '40px', textAlign: 'center' }}>
        {t('common.loading')}
      </div>
    );
  }

  const getStatusBadge = (status: string) => {
    const variants: Record<string, 'success' | 'warning' | 'danger' | 'info'> = {
      RESOLVED: 'success',
      OPEN: 'warning',
      IN_PROGRESS: 'info',
      DISMISSED: 'danger',
    };
    return <Badge variant={variants[status] || 'default'}>{status}</Badge>;
  };

  const getPriorityBadge = (priority: string) => {
    const variants: Record<string, 'success' | 'warning' | 'danger' | 'info'> = {
      LOW: 'success',
      MEDIUM: 'info',
      HIGH: 'warning',
      CRITICAL: 'danger',
    };
    return <Badge variant={variants[priority] || 'default'}>{priority}</Badge>;
  };

  return (
    <div>
      <div style={{ marginBottom: '24px' }}>
        <Button
          variant="secondary"
          onClick={() => navigate('/reports')}
          style={{ marginBottom: '16px' }}
        >
          <ArrowLeft size={18} style={{ marginRight: '8px' }} />
          Back to Reports
        </Button>

        <div
          style={{
            display: 'flex',
            alignItems: 'center',
            justifyContent: 'space-between',
          }}
        >
          <div>
            <h1 style={{ fontSize: '28px', fontWeight: '600', marginBottom: '8px' }}>
              {report.reason}
            </h1>
            <div style={{ display: 'flex', alignItems: 'center', gap: '12px' }}>
              <Badge>{report.type}</Badge>
              {getStatusBadge(report.status)}
              {getPriorityBadge(report.priority)}
            </div>
          </div>

          <div style={{ display: 'flex', gap: '12px' }}>
            {report.status === 'OPEN' && (
              <Button
                variant="primary"
                onClick={() => updateStatusMutation.mutate('IN_PROGRESS')}
              >
                Start Investigation
              </Button>
            )}
            {(report.status === 'OPEN' || report.status === 'IN_PROGRESS') && (
              <>
                <Button
                  variant="success"
                  onClick={() => setShowResolveModal(true)}
                >
                  <CheckCircle size={18} style={{ marginRight: '8px' }} />
                  Resolve
                </Button>
                <Button
                  variant="danger"
                  onClick={() => updateStatusMutation.mutate('DISMISSED')}
                >
                  <XCircle size={18} style={{ marginRight: '8px' }} />
                  Dismiss
                </Button>
              </>
            )}
          </div>
        </div>
      </div>

      <div style={{ display: 'grid', gridTemplateColumns: '2fr 1fr', gap: '20px' }}>
        <div style={{ display: 'flex', flexDirection: 'column', gap: '20px' }}>
          <Card title="Report Details">
            <div style={{ display: 'flex', flexDirection: 'column', gap: '16px' }}>
              <div>
                <div style={{ fontSize: '12px', color: 'var(--color-text-secondary)' }}>
                  Description
                </div>
                <div style={{ fontSize: '14px', marginTop: '4px', lineHeight: '1.6' }}>
                  {report.description}
                </div>
              </div>

              <div style={{ display: 'grid', gridTemplateColumns: '1fr 1fr', gap: '16px' }}>
                <div>
                  <div style={{ fontSize: '12px', color: 'var(--color-text-secondary)' }}>
                    Type
                  </div>
                  <div style={{ fontSize: '14px', marginTop: '4px' }}>
                    {report.type}
                  </div>
                </div>
                <div>
                  <div style={{ fontSize: '12px', color: 'var(--color-text-secondary)' }}>
                    Target Type
                  </div>
                  <div style={{ fontSize: '14px', marginTop: '4px' }}>
                    {report.targetType}
                  </div>
                </div>
                <div>
                  <div style={{ fontSize: '12px', color: 'var(--color-text-secondary)' }}>
                    Target ID
                  </div>
                  <div
                    style={{
                      fontSize: '14px',
                      marginTop: '4px',
                      fontFamily: 'monospace',
                    }}
                  >
                    {report.targetId}
                  </div>
                </div>
              </div>
            </div>
          </Card>

          {report.resolution && (
            <Card title="Resolution">
              <div style={{ fontSize: '14px', lineHeight: '1.6' }}>
                {report.resolution}
              </div>
              {report.resolvedAt && (
                <div
                  style={{
                    fontSize: '12px',
                    color: 'var(--color-text-secondary)',
                    marginTop: '12px',
                  }}
                >
                  Resolved on {format(new Date(report.resolvedAt), 'PPp')}
                </div>
              )}
            </Card>
          )}
        </div>

        <div style={{ display: 'flex', flexDirection: 'column', gap: '20px' }}>
          <Card title="Timeline">
            <div style={{ display: 'flex', flexDirection: 'column', gap: '16px' }}>
              <div>
                <div style={{ fontSize: '12px', color: 'var(--color-text-secondary)' }}>
                  Reported
                </div>
                <div style={{ fontSize: '14px', marginTop: '4px' }}>
                  {format(new Date(report.createdAt), 'PPp')}
                </div>
              </div>
              <div>
                <div style={{ fontSize: '12px', color: 'var(--color-text-secondary)' }}>
                  Reported By
                </div>
                <div style={{ fontSize: '14px', marginTop: '4px' }}>
                  {report.reportedBy}
                </div>
              </div>
              {report.assignedTo && (
                <div>
                  <div style={{ fontSize: '12px', color: 'var(--color-text-secondary)' }}>
                    Assigned To
                  </div>
                  <div style={{ fontSize: '14px', marginTop: '4px' }}>
                    {report.assignedTo}
                  </div>
                </div>
              )}
            </div>
          </Card>
        </div>
      </div>

      <Modal
        isOpen={showResolveModal}
        onClose={() => setShowResolveModal(false)}
        title="Resolve Report"
        footer={
          <>
            <Button variant="secondary" onClick={() => setShowResolveModal(false)}>
              Cancel
            </Button>
            <Button variant="success" onClick={handleResolve}>
              Resolve Report
            </Button>
          </>
        }
      >
        <div>
          <label
            style={{
              fontSize: '14px',
              fontWeight: '500',
              marginBottom: '8px',
              display: 'block',
            }}
          >
            Resolution details
          </label>
          <textarea
            value={resolution}
            onChange={(e) => setResolution(e.target.value)}
            style={{
              width: '100%',
              padding: '10px 12px',
              fontSize: '14px',
              border: '1px solid var(--color-border)',
              borderRadius: '6px',
              backgroundColor: 'var(--color-bg)',
              color: 'var(--color-text)',
              minHeight: '120px',
              resize: 'vertical',
            }}
            placeholder="Describe how this report was resolved..."
          />
        </div>
      </Modal>
    </div>
  );
}
