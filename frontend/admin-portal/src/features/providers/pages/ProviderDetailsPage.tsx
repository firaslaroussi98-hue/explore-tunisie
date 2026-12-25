import { useState } from 'react';
import { useQuery, useMutation, useQueryClient } from '@tanstack/react-query';
import { useParams, useNavigate } from 'react-router-dom';
import { useTranslation } from 'react-i18next';
import { Card } from '@/components/ui/Card';
import { Badge } from '@/components/ui/Badge';
import { Button } from '@/components/ui/Button';
import { Modal } from '@/components/ui/Modal';
import { providersApi } from '@/lib/api';
import { format } from 'date-fns';
import { ArrowLeft, CheckCircle, XCircle, AlertTriangle } from 'lucide-react';

export function ProviderDetailsPage() {
  const { id } = useParams<{ id: string }>();
  const { t } = useTranslation();
  const navigate = useNavigate();
  const queryClient = useQueryClient();
  const [showVerificationModal, setShowVerificationModal] = useState(false);
  const [showSuspendModal, setShowSuspendModal] = useState(false);
  const [verificationDecision, setVerificationDecision] = useState<'approve' | 'reject'>('approve');
  const [reason, setReason] = useState('');

  const { data: provider, isLoading } = useQuery({
    queryKey: ['provider', id],
    queryFn: () => providersApi.getProvider(id!),
    enabled: !!id,
  });

  const verifyMutation = useMutation({
    mutationFn: providersApi.verifyProvider,
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ['provider', id] });
      setShowVerificationModal(false);
      setReason('');
    },
  });

  const suspendMutation = useMutation({
    mutationFn: providersApi.suspendProvider,
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ['provider', id] });
      setShowSuspendModal(false);
      setReason('');
    },
  });

  const handleVerify = () => {
    if (!id) return;
    verifyMutation.mutate({
      providerId: id,
      approved: verificationDecision === 'approve',
      reason: verificationDecision === 'reject' ? reason : undefined,
    });
  };

  const handleSuspend = () => {
    if (!id) return;
    suspendMutation.mutate({
      targetId: id,
      targetType: 'PROVIDER',
      suspended: provider?.verificationStatus !== 'SUSPENDED',
      reason,
    });
  };

  if (isLoading || !provider) {
    return (
      <div style={{ padding: '40px', textAlign: 'center' }}>
        {t('common.loading')}
      </div>
    );
  }

  return (
    <div>
      <div style={{ marginBottom: '24px' }}>
        <Button
          variant="secondary"
          onClick={() => navigate('/providers')}
          style={{ marginBottom: '16px' }}
        >
          <ArrowLeft size={18} style={{ marginRight: '8px' }} />
          Back to Providers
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
              {provider.businessName}
            </h1>
            <div style={{ display: 'flex', alignItems: 'center', gap: '12px' }}>
              <Badge
                variant={
                  provider.verificationStatus === 'APPROVED'
                    ? 'success'
                    : provider.verificationStatus === 'PENDING'
                    ? 'warning'
                    : 'danger'
                }
              >
                {provider.verificationStatus}
              </Badge>
            </div>
          </div>

          <div style={{ display: 'flex', gap: '12px' }}>
            {provider.verificationStatus === 'PENDING' && (
              <>
                <Button
                  variant="success"
                  onClick={() => {
                    setVerificationDecision('approve');
                    setShowVerificationModal(true);
                  }}
                >
                  <CheckCircle size={18} style={{ marginRight: '8px' }} />
                  Approve
                </Button>
                <Button
                  variant="danger"
                  onClick={() => {
                    setVerificationDecision('reject');
                    setShowVerificationModal(true);
                  }}
                >
                  <XCircle size={18} style={{ marginRight: '8px' }} />
                  Reject
                </Button>
              </>
            )}
            {provider.verificationStatus === 'APPROVED' && (
              <Button
                variant="danger"
                onClick={() => setShowSuspendModal(true)}
              >
                <AlertTriangle size={18} style={{ marginRight: '8px' }} />
                Suspend
              </Button>
            )}
          </div>
        </div>
      </div>

      <div style={{ display: 'grid', gridTemplateColumns: '2fr 1fr', gap: '20px' }}>
        <div style={{ display: 'flex', flexDirection: 'column', gap: '20px' }}>
          <Card title="Business Information">
            <div style={{ display: 'grid', gridTemplateColumns: '1fr 1fr', gap: '16px' }}>
              <div>
                <div style={{ fontSize: '12px', color: 'var(--color-text-secondary)' }}>
                  Business Name
                </div>
                <div style={{ fontSize: '14px', marginTop: '4px' }}>
                  {provider.businessName}
                </div>
              </div>
              <div>
                <div style={{ fontSize: '12px', color: 'var(--color-text-secondary)' }}>
                  Business Type
                </div>
                <div style={{ fontSize: '14px', marginTop: '4px' }}>
                  {provider.businessType}
                </div>
              </div>
              <div>
                <div style={{ fontSize: '12px', color: 'var(--color-text-secondary)' }}>
                  Email
                </div>
                <div style={{ fontSize: '14px', marginTop: '4px' }}>
                  {provider.email}
                </div>
              </div>
              <div>
                <div style={{ fontSize: '12px', color: 'var(--color-text-secondary)' }}>
                  Phone
                </div>
                <div style={{ fontSize: '14px', marginTop: '4px' }}>
                  {provider.phone}
                </div>
              </div>
              {provider.taxId && (
                <div>
                  <div style={{ fontSize: '12px', color: 'var(--color-text-secondary)' }}>
                    Tax ID
                  </div>
                  <div style={{ fontSize: '14px', marginTop: '4px' }}>
                    {provider.taxId}
                  </div>
                </div>
              )}
            </div>
          </Card>

          <Card title="Documents">
            <div style={{ display: 'flex', flexDirection: 'column', gap: '12px' }}>
              {provider.documents.map((doc) => (
                <div
                  key={doc.id}
                  style={{
                    padding: '12px',
                    backgroundColor: 'var(--color-bg-secondary)',
                    borderRadius: '6px',
                    display: 'flex',
                    justifyContent: 'space-between',
                    alignItems: 'center',
                  }}
                >
                  <div>
                    <div style={{ fontSize: '14px', fontWeight: '500' }}>
                      {doc.type.replace(/_/g, ' ')}
                    </div>
                    <div
                      style={{
                        fontSize: '12px',
                        color: 'var(--color-text-secondary)',
                        marginTop: '4px',
                      }}
                    >
                      Uploaded {format(new Date(doc.uploadedAt), 'PP')}
                    </div>
                  </div>
                  <div style={{ display: 'flex', gap: '8px', alignItems: 'center' }}>
                    <Badge
                      variant={
                        doc.status === 'VERIFIED'
                          ? 'success'
                          : doc.status === 'REJECTED'
                          ? 'danger'
                          : 'warning'
                      }
                    >
                      {doc.status}
                    </Badge>
                    <Button
                      variant="secondary"
                      onClick={() => window.open(doc.url, '_blank')}
                    >
                      View
                    </Button>
                  </div>
                </div>
              ))}
            </div>
          </Card>
        </div>

        <div style={{ display: 'flex', flexDirection: 'column', gap: '20px' }}>
          <Card title="Timeline">
            <div style={{ display: 'flex', flexDirection: 'column', gap: '16px' }}>
              <div>
                <div style={{ fontSize: '12px', color: 'var(--color-text-secondary)' }}>
                  Submitted
                </div>
                <div style={{ fontSize: '14px', marginTop: '4px' }}>
                  {format(new Date(provider.submittedAt), 'PPp')}
                </div>
              </div>
              {provider.reviewedAt && (
                <div>
                  <div style={{ fontSize: '12px', color: 'var(--color-text-secondary)' }}>
                    Reviewed
                  </div>
                  <div style={{ fontSize: '14px', marginTop: '4px' }}>
                    {format(new Date(provider.reviewedAt), 'PPp')}
                  </div>
                </div>
              )}
              {provider.rejectionReason && (
                <div>
                  <div style={{ fontSize: '12px', color: 'var(--color-text-secondary)' }}>
                    Rejection Reason
                  </div>
                  <div style={{ fontSize: '14px', marginTop: '4px' }}>
                    {provider.rejectionReason}
                  </div>
                </div>
              )}
            </div>
          </Card>
        </div>
      </div>

      <Modal
        isOpen={showVerificationModal}
        onClose={() => setShowVerificationModal(false)}
        title={`${verificationDecision === 'approve' ? 'Approve' : 'Reject'} Provider`}
        footer={
          <>
            <Button variant="secondary" onClick={() => setShowVerificationModal(false)}>
              Cancel
            </Button>
            <Button
              variant={verificationDecision === 'approve' ? 'success' : 'danger'}
              onClick={handleVerify}
            >
              Confirm
            </Button>
          </>
        }
      >
        {verificationDecision === 'reject' && (
          <div>
            <label style={{ fontSize: '14px', fontWeight: '500', marginBottom: '8px', display: 'block' }}>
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
        {verificationDecision === 'approve' && (
          <p>Are you sure you want to approve this provider? They will be able to publish activities.</p>
        )}
      </Modal>

      <Modal
        isOpen={showSuspendModal}
        onClose={() => setShowSuspendModal(false)}
        title="Suspend Provider"
        footer={
          <>
            <Button variant="secondary" onClick={() => setShowSuspendModal(false)}>
              Cancel
            </Button>
            <Button variant="danger" onClick={handleSuspend}>
              Confirm
            </Button>
          </>
        }
      >
        <div>
          <label style={{ fontSize: '14px', fontWeight: '500', marginBottom: '8px', display: 'block' }}>
            Reason for suspension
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
            placeholder="Enter suspension reason..."
          />
        </div>
      </Modal>
    </div>
  );
}
