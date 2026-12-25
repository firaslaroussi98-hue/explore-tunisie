import { useState } from 'react';
import { useQuery, useMutation, useQueryClient } from '@tanstack/react-query';
import { useTranslation } from 'react-i18next';
import { Card } from '@/components/ui/Card';
import { Table } from '@/components/ui/Table';
import { Badge } from '@/components/ui/Badge';
import { Button } from '@/components/ui/Button';
import { Modal } from '@/components/ui/Modal';
import { reviewsApi } from '@/lib/api';
import { Review } from '@/types';
import { format } from 'date-fns';
import { CheckCircle, XCircle, Star } from 'lucide-react';

export function ReviewsPage() {
  const { t } = useTranslation();
  const queryClient = useQueryClient();
  const [page, setPage] = useState(1);
  const [selectedReview, setSelectedReview] = useState<Review | null>(null);
  const [showModal, setShowModal] = useState(false);
  const [decision, setDecision] = useState<'approve' | 'reject'>('approve');
  const [reason, setReason] = useState('');

  const { data, isLoading } = useQuery({
    queryKey: ['pending-reviews', page],
    queryFn: () => reviewsApi.getPendingReviews(page, 20),
  });

  const moderateMutation = useMutation({
    mutationFn: reviewsApi.moderateReview,
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ['pending-reviews'] });
      setShowModal(false);
      setSelectedReview(null);
      setReason('');
    },
  });

  const handleModerate = () => {
    if (!selectedReview) return;
    moderateMutation.mutate({
      reviewId: selectedReview.id,
      approved: decision === 'approve',
      reason: decision === 'reject' ? reason : undefined,
    });
  };

  const openModal = (review: Review, approveOrReject: 'approve' | 'reject') => {
    setSelectedReview(review);
    setDecision(approveOrReject);
    setShowModal(true);
  };

  const renderStars = (rating: number) => {
    return (
      <div style={{ display: 'flex', gap: '2px' }}>
        {[1, 2, 3, 4, 5].map((star) => (
          <Star
            key={star}
            size={14}
            fill={star <= rating ? '#fbbf24' : 'none'}
            stroke={star <= rating ? '#fbbf24' : 'currentColor'}
          />
        ))}
      </div>
    );
  };

  const columns = [
    {
      key: 'activityTitle',
      header: 'Activity',
      render: (review: Review) => (
        <div>
          <div style={{ fontWeight: '500' }}>{review.activityTitle}</div>
          <div style={{ fontSize: '12px', color: 'var(--color-text-secondary)' }}>
            {review.userEmail}
          </div>
        </div>
      ),
    },
    {
      key: 'rating',
      header: 'Rating',
      render: (review: Review) => renderStars(review.rating),
    },
    {
      key: 'comment',
      header: 'Comment',
      render: (review: Review) => (
        <div
          style={{
            maxWidth: '300px',
            overflow: 'hidden',
            textOverflow: 'ellipsis',
            whiteSpace: 'nowrap',
          }}
        >
          {review.comment}
        </div>
      ),
    },
    {
      key: 'createdAt',
      header: 'Date',
      render: (review: Review) => format(new Date(review.createdAt), 'PP'),
    },
    {
      key: 'actions',
      header: 'Actions',
      render: (review: Review) => (
        <div style={{ display: 'flex', gap: '8px' }}>
          <Button
            variant="success"
            onClick={(e) => {
              e.stopPropagation();
              openModal(review, 'approve');
            }}
            style={{ padding: '6px 12px', fontSize: '13px' }}
          >
            <CheckCircle size={16} />
          </Button>
          <Button
            variant="danger"
            onClick={(e) => {
              e.stopPropagation();
              openModal(review, 'reject');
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
        {t('reviews.title')}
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
            No pending reviews
          </div>
        )}
      </Card>

      <Modal
        isOpen={showModal}
        onClose={() => setShowModal(false)}
        title={`${decision === 'approve' ? 'Approve' : 'Reject'} Review`}
        footer={
          <>
            <Button variant="secondary" onClick={() => setShowModal(false)}>
              Cancel
            </Button>
            <Button
              variant={decision === 'approve' ? 'success' : 'danger'}
              onClick={handleModerate}
              disabled={moderateMutation.isPending}
            >
              {moderateMutation.isPending ? 'Processing...' : 'Confirm'}
            </Button>
          </>
        }
      >
        {selectedReview && (
          <div>
            <div style={{ marginBottom: '16px' }}>
              <div style={{ fontSize: '14px', fontWeight: '500', marginBottom: '8px' }}>
                {selectedReview.activityTitle}
              </div>
              <div style={{ marginBottom: '8px' }}>{renderStars(selectedReview.rating)}</div>
              <div
                style={{
                  fontSize: '14px',
                  padding: '12px',
                  backgroundColor: 'var(--color-bg-secondary)',
                  borderRadius: '6px',
                }}
              >
                {selectedReview.comment}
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
          </div>
        )}
      </Modal>
    </div>
  );
}
