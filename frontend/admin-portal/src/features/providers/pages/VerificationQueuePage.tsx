import { useState } from 'react';
import { useQuery, useMutation, useQueryClient } from '@tanstack/react-query';
import { useTranslation } from 'react-i18next';
import { Card } from '@/components/ui/Card';
import { Table } from '@/components/ui/Table';
import { Badge } from '@/components/ui/Badge';
import { Button } from '@/components/ui/Button';
import { Modal } from '@/components/ui/Modal';
import { providersApi } from '@/lib/api';
import { Provider } from '@/types';
import { format } from 'date-fns';
import { CheckCircle, XCircle } from 'lucide-react';

export function VerificationQueuePage() {
  const { t } = useTranslation();
  const queryClient = useQueryClient();
  const [page, setPage] = useState(1);
  const [selectedProvider, setSelectedProvider] = useState<Provider | null>(null);
  const [showModal, setShowModal] = useState(false);
  const [decision, setDecision] = useState<'approve' | 'reject'>('approve');
  const [reason, setReason] = useState('');

  const { data, isLoading } = useQuery({
    queryKey: ['verification-queue', page],
    queryFn: () => providersApi.getPendingVerifications(page, 20),
  });

  const verifyMutation = useMutation({
    mutationFn: providersApi.verifyProvider,
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ['verification-queue'] });
      setShowModal(false);
      setSelectedProvider(null);
      setReason('');
    },
  });

  const handleVerify = () => {
    if (!selectedProvider) return;
    verifyMutation.mutate({
      providerId: selectedProvider.id,
      approved: decision === 'approve',
      reason: decision === 'reject' ? reason : undefined,
    });
  };

  const openModal = (provider: Provider, approveOrReject: 'approve' | 'reject') => {
    setSelectedProvider(provider);
    setDecision(approveOrReject);
    setShowModal(true);
  };

  const columns = [
    {
      key: 'businessName',
      header: 'Business Name',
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
      header: 'Type',
    },
    {
      key: 'documents',
      header: 'Documents',
      render: (provider: Provider) => `${provider.documents.length} uploaded`,
    },
    {
      key: 'submittedAt',
      header: 'Submitted',
      render: (provider: Provider) => format(new Date(provider.submittedAt), 'PP'),
    },
    {
      key: 'actions',
      header: 'Actions',
      render: (provider: Provider) => (
        <div style={{ display: 'flex', gap: '8px' }}>
          <Button
            variant="success"
            onClick={(e) => {
              e.stopPropagation();
              openModal(provider, 'approve');
            }}
            style={{ padding: '6px 12px', fontSize: '13px' }}
          >
            <CheckCircle size={16} />
          </Button>
          <Button
            variant="danger"
            onClick={(e) => {
              e.stopPropagation();
              openModal(provider, 'reject');
            }}
            style={{ padding: '6px 12px', fontSize: '13px' }}
          >
            <XCircle size={16} />
          </Button>
        </div>
      ),
    },
  ];

  return (
    <div>
      <h1 style={{ fontSize: '28px', fontWeight: '600', marginBottom: '24px' }}>
        {t('providers.verificationQueue')}
      </h1>

      <Card>
        {isLoading ? (
          <div style={{ padding: '40px', textAlign: 'center' }}>
            {t('common.loading')}
          </div>
        ) : data && data.data.length > 0 ? (
          <Table
            columns={columns}
            data={data.data}
            pagination={{
              page,
              pageSize: 20,
              total: data.total,
              onPageChange: setPage,
            }}
          />
        ) : (
          <div style={{ padding: '40px', textAlign: 'center' }}>
            No pending verifications
          </div>
        )}
      </Card>

      <Modal
        isOpen={showModal}
        onClose={() => setShowModal(false)}
        title={`${decision === 'approve' ? 'Approve' : 'Reject'} Provider`}
        footer={
          <>
            <Button variant="secondary" onClick={() => setShowModal(false)}>
              Cancel
            </Button>
            <Button
              variant={decision === 'approve' ? 'success' : 'danger'}
              onClick={handleVerify}
              disabled={verifyMutation.isPending}
            >
              {verifyMutation.isPending ? 'Processing...' : 'Confirm'}
            </Button>
          </>
        }
      >
        {selectedProvider && (
          <div>
            <div style={{ marginBottom: '16px' }}>
              <div style={{ fontSize: '14px', fontWeight: '500' }}>
                {selectedProvider.businessName}
              </div>
              <div style={{ fontSize: '12px', color: 'var(--color-text-secondary)' }}>
                {selectedProvider.email}
              </div>
            </div>

            {decision === 'reject' && (
              <div>
                <label
                  style={{
                    fontSize: '14px',
                    fontWeight: '500',
                    marginBottom: '8px',
                    display: 'block',
                  }}
                >
                  Reason for rejection
                </label>
                <textarea
                  value={reason}
                  onChange={(e) => setReason(e.target.value)}
                  style={{
                    width: '100%',
                    padding: '10px 12px',
                    fontSize: '14px',
                    border: '1px solid var(--color-border)',
                    borderRadius: '6px',
                    backgroundColor: 'var(--color-bg)',
                    color: 'var(--color-text)',
                    minHeight: '100px',
                    resize: 'vertical',
                  }}
                  placeholder="Enter rejection reason..."
                />
              </div>
            )}
            {decision === 'approve' && (
              <p>
                Are you sure you want to approve this provider? They will be able to
                publish activities.
              </p>
            )}
          </div>
        )}
      </Modal>
    </div>
  );
}
