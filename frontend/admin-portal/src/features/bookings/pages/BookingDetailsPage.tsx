import { useState } from 'react';
import { useQuery, useMutation, useQueryClient } from '@tanstack/react-query';
import { useParams, useNavigate } from 'react-router-dom';
import { useTranslation } from 'react-i18next';
import { Card } from '@/components/ui/Card';
import { Badge } from '@/components/ui/Badge';
import { Button } from '@/components/ui/Button';
import { Modal } from '@/components/ui/Modal';
import { Input } from '@/components/ui/Input';
import { bookingsApi } from '@/lib/api';
import { format } from 'date-fns';
import { ArrowLeft, XCircle, DollarSign } from 'lucide-react';

export function BookingDetailsPage() {
  const { id } = useParams<{ id: string }>();
  const { t } = useTranslation();
  const navigate = useNavigate();
  const queryClient = useQueryClient();
  const [showCancelModal, setShowCancelModal] = useState(false);
  const [showRefundModal, setShowRefundModal] = useState(false);
  const [cancelReason, setCancelReason] = useState('');
  const [refundAmount, setRefundAmount] = useState('');

  const { data: booking, isLoading } = useQuery({
    queryKey: ['booking', id],
    queryFn: () => bookingsApi.getBooking(id!),
    enabled: !!id,
  });

  const cancelMutation = useMutation({
    mutationFn: (reason: string) => bookingsApi.cancelBooking(id!, reason),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ['booking', id] });
      setShowCancelModal(false);
      setCancelReason('');
    },
  });

  const refundMutation = useMutation({
    mutationFn: bookingsApi.processRefund,
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ['booking', id] });
      setShowRefundModal(false);
      setRefundAmount('');
    },
  });

  const handleCancel = () => {
    cancelMutation.mutate(cancelReason);
  };

  const handleRefund = () => {
    if (!id || !refundAmount) return;
    refundMutation.mutate({
      bookingId: id,
      approved: true,
      amount: parseFloat(refundAmount),
    });
  };

  if (isLoading || !booking) {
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
          onClick={() => navigate('/bookings')}
          style={{ marginBottom: '16px' }}
        >
          <ArrowLeft size={18} style={{ marginRight: '8px' }} />
          Back to Bookings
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
              Booking #{booking.id.substring(0, 8)}
            </h1>
            <div style={{ display: 'flex', alignItems: 'center', gap: '12px' }}>
              <Badge
                variant={
                  booking.status === 'CONFIRMED'
                    ? 'success'
                    : booking.status === 'PENDING'
                    ? 'warning'
                    : 'danger'
                }
              >
                {booking.status}
              </Badge>
              <Badge
                variant={
                  booking.paymentStatus === 'PAID'
                    ? 'success'
                    : booking.paymentStatus === 'REFUNDED'
                    ? 'info'
                    : 'warning'
                }
              >
                Payment: {booking.paymentStatus}
              </Badge>
            </div>
          </div>

          <div style={{ display: 'flex', gap: '12px' }}>
            {booking.status === 'CONFIRMED' && (
              <Button variant="danger" onClick={() => setShowCancelModal(true)}>
                <XCircle size={18} style={{ marginRight: '8px' }} />
                Cancel Booking
              </Button>
            )}
            {booking.status === 'CANCELLED' &&
              booking.paymentStatus === 'PAID' &&
              !booking.refundStatus && (
                <Button variant="primary" onClick={() => setShowRefundModal(true)}>
                  <DollarSign size={18} style={{ marginRight: '8px' }} />
                  Process Refund
                </Button>
              )}
          </div>
        </div>
      </div>

      <div style={{ display: 'grid', gridTemplateColumns: '2fr 1fr', gap: '20px' }}>
        <div style={{ display: 'flex', flexDirection: 'column', gap: '20px' }}>
          <Card title="Booking Details">
            <div style={{ display: 'grid', gridTemplateColumns: '1fr 1fr', gap: '16px' }}>
              <div>
                <div style={{ fontSize: '12px', color: 'var(--color-text-secondary)' }}>
                  Activity
                </div>
                <div style={{ fontSize: '14px', marginTop: '4px', fontWeight: '500' }}>
                  {booking.activityTitle}
                </div>
              </div>
              <div>
                <div style={{ fontSize: '12px', color: 'var(--color-text-secondary)' }}>
                  Provider
                </div>
                <div style={{ fontSize: '14px', marginTop: '4px' }}>
                  {booking.providerName}
                </div>
              </div>
              <div>
                <div style={{ fontSize: '12px', color: 'var(--color-text-secondary)' }}>
                  Date
                </div>
                <div style={{ fontSize: '14px', marginTop: '4px' }}>
                  {format(new Date(booking.date), 'PPP')}
                </div>
              </div>
              <div>
                <div style={{ fontSize: '12px', color: 'var(--color-text-secondary)' }}>
                  Participants
                </div>
                <div style={{ fontSize: '14px', marginTop: '4px' }}>
                  {booking.participants}
                </div>
              </div>
              <div>
                <div style={{ fontSize: '12px', color: 'var(--color-text-secondary)' }}>
                  Total Amount
                </div>
                <div style={{ fontSize: '14px', marginTop: '4px', fontWeight: '500' }}>
                  {booking.totalAmount} TND
                </div>
              </div>
              {booking.refundAmount && (
                <div>
                  <div style={{ fontSize: '12px', color: 'var(--color-text-secondary)' }}>
                    Refund Amount
                  </div>
                  <div style={{ fontSize: '14px', marginTop: '4px', fontWeight: '500' }}>
                    {booking.refundAmount} TND
                  </div>
                </div>
              )}
            </div>
          </Card>

          <Card title="Customer">
            <div style={{ display: 'grid', gridTemplateColumns: '1fr 1fr', gap: '16px' }}>
              <div>
                <div style={{ fontSize: '12px', color: 'var(--color-text-secondary)' }}>
                  Email
                </div>
                <div style={{ fontSize: '14px', marginTop: '4px' }}>
                  {booking.userEmail}
                </div>
              </div>
              <div>
                <Button
                  variant="secondary"
                  onClick={() => navigate(`/users/${booking.userId}`)}
                >
                  View Customer
                </Button>
              </div>
            </div>
          </Card>

          {booking.cancellationReason && (
            <Card title="Cancellation">
              <div>
                <div style={{ fontSize: '12px', color: 'var(--color-text-secondary)' }}>
                  Reason
                </div>
                <div style={{ fontSize: '14px', marginTop: '4px' }}>
                  {booking.cancellationReason}
                </div>
              </div>
            </Card>
          )}
        </div>

        <div style={{ display: 'flex', flexDirection: 'column', gap: '20px' }}>
          <Card title="Timeline">
            <div style={{ display: 'flex', flexDirection: 'column', gap: '16px' }}>
              <div>
                <div style={{ fontSize: '12px', color: 'var(--color-text-secondary)' }}>
                  Created
                </div>
                <div style={{ fontSize: '14px', marginTop: '4px' }}>
                  {format(new Date(booking.createdAt), 'PPp')}
                </div>
              </div>
              <div>
                <div style={{ fontSize: '12px', color: 'var(--color-text-secondary)' }}>
                  Last Updated
                </div>
                <div style={{ fontSize: '14px', marginTop: '4px' }}>
                  {format(new Date(booking.updatedAt), 'PPp')}
                </div>
              </div>
            </div>
          </Card>

          {booking.refundStatus && (
            <Card title="Refund Status">
              <Badge
                variant={
                  booking.refundStatus === 'PROCESSED'
                    ? 'success'
                    : booking.refundStatus === 'APPROVED'
                    ? 'info'
                    : 'warning'
                }
              >
                {booking.refundStatus}
              </Badge>
            </Card>
          )}
        </div>
      </div>

      <Modal
        isOpen={showCancelModal}
        onClose={() => setShowCancelModal(false)}
        title="Cancel Booking"
        footer={
          <>
            <Button variant="secondary" onClick={() => setShowCancelModal(false)}>
              Cancel
            </Button>
            <Button variant="danger" onClick={handleCancel}>
              Confirm Cancellation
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
            Reason for cancellation
          </label>
          <textarea
            value={cancelReason}
            onChange={(e) => setCancelReason(e.target.value)}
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
            placeholder="Enter cancellation reason..."
          />
        </div>
      </Modal>

      <Modal
        isOpen={showRefundModal}
        onClose={() => setShowRefundModal(false)}
        title="Process Refund"
        footer={
          <>
            <Button variant="secondary" onClick={() => setShowRefundModal(false)}>
              Cancel
            </Button>
            <Button variant="primary" onClick={handleRefund}>
              Process Refund
            </Button>
          </>
        }
      >
        <div>
          <Input
            type="number"
            value={refundAmount}
            onChange={(e) => setRefundAmount(e.target.value)}
            label="Refund Amount (TND)"
            placeholder="Enter refund amount..."
          />
          <div
            style={{
              fontSize: '12px',
              color: 'var(--color-text-secondary)',
              marginTop: '8px',
            }}
          >
            Original amount: {booking.totalAmount} TND
          </div>
        </div>
      </Modal>
    </div>
  );
}
