import { useState } from 'react';
import { useQuery, useMutation, useQueryClient } from '@tanstack/react-query';
import { useParams, useNavigate } from 'react-router-dom';
import { useTranslation } from 'react-i18next';
import { Card } from '@/components/ui/Card';
import { Badge } from '@/components/ui/Badge';
import { Button } from '@/components/ui/Button';
import { Modal } from '@/components/ui/Modal';
import { activitiesApi } from '@/lib/api';
import { format } from 'date-fns';
import { ArrowLeft, CheckCircle, XCircle, AlertTriangle } from 'lucide-react';

export function ActivityDetailsPage() {
  const { id } = useParams<{ id: string }>();
  const { t } = useTranslation();
  const navigate = useNavigate();
  const queryClient = useQueryClient();
  const [showModerationModal, setShowModerationModal] = useState(false);
  const [showSuspendModal, setShowSuspendModal] = useState(false);
  const [moderationDecision, setModerationDecision] = useState<'approve' | 'reject'>('approve');
  const [reason, setReason] = useState('');

  const { data: activity, isLoading } = useQuery({
    queryKey: ['activity', id],
    queryFn: () => activitiesApi.getActivity(id!),
    enabled: !!id,
  });

  const moderateMutation = useMutation({
    mutationFn: activitiesApi.moderateActivity,
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ['activity', id] });
      setShowModerationModal(false);
      setReason('');
    },
  });

  const suspendMutation = useMutation({
    mutationFn: activitiesApi.suspendActivity,
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ['activity', id] });
      setShowSuspendModal(false);
      setReason('');
    },
  });

  const handleModerate = () => {
    if (!id) return;
    moderateMutation.mutate({
      activityId: id,
      approved: moderationDecision === 'approve',
      reason: moderationDecision === 'reject' ? reason : undefined,
    });
  };

  const handleSuspend = () => {
    if (!id) return;
    suspendMutation.mutate({
      targetId: id,
      targetType: 'ACTIVITY',
      suspended: activity?.moderationStatus !== 'SUSPENDED',
      reason,
    });
  };

  if (isLoading || !activity) {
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
          onClick={() => navigate('/activities')}
          style={{ marginBottom: '16px' }}
        >
          <ArrowLeft size={18} style={{ marginRight: '8px' }} />
          Back to Activities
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
              {activity.title}
            </h1>
            <div style={{ display: 'flex', alignItems: 'center', gap: '12px' }}>
              <Badge
                variant={
                  activity.moderationStatus === 'APPROVED'
                    ? 'success'
                    : activity.moderationStatus === 'PENDING'
                    ? 'warning'
                    : 'danger'
                }
              >
                {activity.moderationStatus}
              </Badge>
            </div>
          </div>

          <div style={{ display: 'flex', gap: '12px' }}>
            {activity.moderationStatus === 'PENDING' && (
              <>
                <Button
                  variant="success"
                  onClick={() => {
                    setModerationDecision('approve');
                    setShowModerationModal(true);
                  }}
                >
                  <CheckCircle size={18} style={{ marginRight: '8px' }} />
                  Approve
                </Button>
                <Button
                  variant="danger"
                  onClick={() => {
                    setModerationDecision('reject');
                    setShowModerationModal(true);
                  }}
                >
                  <XCircle size={18} style={{ marginRight: '8px' }} />
                  Reject
                </Button>
              </>
            )}
            {activity.moderationStatus === 'APPROVED' && (
              <Button variant="danger" onClick={() => setShowSuspendModal(true)}>
                <AlertTriangle size={18} style={{ marginRight: '8px' }} />
                Suspend
              </Button>
            )}
          </div>
        </div>
      </div>

      <div style={{ display: 'grid', gridTemplateColumns: '2fr 1fr', gap: '20px' }}>
        <div style={{ display: 'flex', flexDirection: 'column', gap: '20px' }}>
          <Card title="Activity Details">
            <div style={{ marginBottom: '16px' }}>
              <div style={{ fontSize: '12px', color: 'var(--color-text-secondary)' }}>
                Description
              </div>
              <div style={{ fontSize: '14px', marginTop: '4px', lineHeight: '1.6' }}>
                {activity.description}
              </div>
            </div>

            <div style={{ display: 'grid', gridTemplateColumns: '1fr 1fr', gap: '16px' }}>
              <div>
                <div style={{ fontSize: '12px', color: 'var(--color-text-secondary)' }}>
                  Category
                </div>
                <div style={{ fontSize: '14px', marginTop: '4px' }}>
                  {activity.category}
                </div>
              </div>
              <div>
                <div style={{ fontSize: '12px', color: 'var(--color-text-secondary)' }}>
                  Destination
                </div>
                <div style={{ fontSize: '14px', marginTop: '4px' }}>
                  {activity.destination}
                </div>
              </div>
              <div>
                <div style={{ fontSize: '12px', color: 'var(--color-text-secondary)' }}>
                  Price
                </div>
                <div style={{ fontSize: '14px', marginTop: '4px' }}>
                  {activity.price} TND
                </div>
              </div>
              <div>
                <div style={{ fontSize: '12px', color: 'var(--color-text-secondary)' }}>
                  Duration
                </div>
                <div style={{ fontSize: '14px', marginTop: '4px' }}>
                  {activity.duration} hours
                </div>
              </div>
              <div>
                <div style={{ fontSize: '12px', color: 'var(--color-text-secondary)' }}>
                  Max Group Size
                </div>
                <div style={{ fontSize: '14px', marginTop: '4px' }}>
                  {activity.maxGroupSize} people
                </div>
              </div>
            </div>
          </Card>

          {activity.images.length > 0 && (
            <Card title="Images">
              <div
                style={{
                  display: 'grid',
                  gridTemplateColumns: 'repeat(auto-fill, minmax(200px, 1fr))',
                  gap: '12px',
                }}
              >
                {activity.images.map((image, index) => (
                  <img
                    key={index}
                    src={image}
                    alt={`Activity ${index + 1}`}
                    style={{
                      width: '100%',
                      height: '150px',
                      objectFit: 'cover',
                      borderRadius: '6px',
                    }}
                  />
                ))}
              </div>
            </Card>
          )}
        </div>

        <div style={{ display: 'flex', flexDirection: 'column', gap: '20px' }}>
          <Card title="Provider">
            <div style={{ fontSize: '14px', fontWeight: '500', marginBottom: '4px' }}>
              {activity.providerName}
            </div>
            <Button
              variant="secondary"
              onClick={() => navigate(`/providers/${activity.providerId}`)}
              style={{ marginTop: '12px', width: '100%' }}
            >
              View Provider
            </Button>
          </Card>

          <Card title="Timeline">
            <div style={{ display: 'flex', flexDirection: 'column', gap: '16px' }}>
              <div>
                <div style={{ fontSize: '12px', color: 'var(--color-text-secondary)' }}>
                  Submitted
                </div>
                <div style={{ fontSize: '14px', marginTop: '4px' }}>
                  {format(new Date(activity.submittedAt), 'PPp')}
                </div>
              </div>
              {activity.reviewedAt && (
                <div>
                  <div style={{ fontSize: '12px', color: 'var(--color-text-secondary)' }}>
                    Reviewed
                  </div>
                  <div style={{ fontSize: '14px', marginTop: '4px' }}>
                    {format(new Date(activity.reviewedAt), 'PPp')}
                  </div>
                </div>
              )}
              {activity.rejectionReason && (
                <div>
                  <div style={{ fontSize: '12px', color: 'var(--color-text-secondary)' }}>
                    Rejection Reason
                  </div>
                  <div style={{ fontSize: '14px', marginTop: '4px' }}>
                    {activity.rejectionReason}
                  </div>
                </div>
              )}
            </div>
          </Card>
        </div>
      </div>

      <Modal
        isOpen={showModerationModal}
        onClose={() => setShowModerationModal(false)}
        title={`${moderationDecision === 'approve' ? 'Approve' : 'Reject'} Activity`}
        footer={
          <>
            <Button variant="secondary" onClick={() => setShowModerationModal(false)}>
              Cancel
            </Button>
            <Button
              variant={moderationDecision === 'approve' ? 'success' : 'danger'}
              onClick={handleModerate}
            >
              Confirm
            </Button>
          </>
        }
      >
        {moderationDecision === 'reject' && (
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
        {moderationDecision === 'approve' && (
          <p>Are you sure you want to approve this activity? It will be published.</p>
        )}
      </Modal>

      <Modal
        isOpen={showSuspendModal}
        onClose={() => setShowSuspendModal(false)}
        title="Suspend Activity"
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
          <label
            style={{
              fontSize: '14px',
              fontWeight: '500',
              marginBottom: '8px',
              display: 'block',
            }}
          >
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
