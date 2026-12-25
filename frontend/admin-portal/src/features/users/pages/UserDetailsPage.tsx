import { useState } from 'react';
import { useQuery, useMutation, useQueryClient } from '@tanstack/react-query';
import { useParams, useNavigate } from 'react-router-dom';
import { useTranslation } from 'react-i18next';
import { Card } from '@/components/ui/Card';
import { Badge } from '@/components/ui/Badge';
import { Button } from '@/components/ui/Button';
import { Modal } from '@/components/ui/Modal';
import { Select } from '@/components/ui/Select';
import { usersApi } from '@/lib/api';
import { format } from 'date-fns';
import { ArrowLeft, Ban, CheckCircle } from 'lucide-react';

export function UserDetailsPage() {
  const { id } = useParams<{ id: string }>();
  const { t } = useTranslation();
  const navigate = useNavigate();
  const queryClient = useQueryClient();
  const [showSuspendModal, setShowSuspendModal] = useState(false);
  const [showRoleModal, setShowRoleModal] = useState(false);
  const [reason, setReason] = useState('');
  const [newRole, setNewRole] = useState('');

  const { data: user, isLoading } = useQuery({
    queryKey: ['user', id],
    queryFn: () => usersApi.getUser(id!),
    enabled: !!id,
  });

  const suspendMutation = useMutation({
    mutationFn: usersApi.suspendUser,
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ['user', id] });
      setShowSuspendModal(false);
      setReason('');
    },
  });

  const roleUpdateMutation = useMutation({
    mutationFn: ({ userId, role }: { userId: string; role: string }) =>
      usersApi.updateUserRole(userId, role),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ['user', id] });
      setShowRoleModal(false);
    },
  });

  const handleSuspend = () => {
    if (!id) return;
    suspendMutation.mutate({
      targetId: id,
      targetType: 'USER',
      suspended: user?.status !== 'SUSPENDED',
      reason,
    });
  };

  const handleRoleUpdate = () => {
    if (!id || !newRole) return;
    roleUpdateMutation.mutate({ userId: id, role: newRole });
  };

  if (isLoading || !user) {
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
          onClick={() => navigate('/users')}
          style={{ marginBottom: '16px' }}
        >
          <ArrowLeft size={18} style={{ marginRight: '8px' }} />
          Back to Users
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
              {user.firstName} {user.lastName}
            </h1>
            <div style={{ display: 'flex', alignItems: 'center', gap: '12px' }}>
              <Badge variant="info">{user.role}</Badge>
              <Badge
                variant={
                  user.status === 'ACTIVE'
                    ? 'success'
                    : user.status === 'SUSPENDED'
                    ? 'warning'
                    : 'danger'
                }
              >
                {user.status}
              </Badge>
            </div>
          </div>

          <div style={{ display: 'flex', gap: '12px' }}>
            <Button variant="secondary" onClick={() => setShowRoleModal(true)}>
              Change Role
            </Button>
            {user.status === 'ACTIVE' ? (
              <Button variant="danger" onClick={() => setShowSuspendModal(true)}>
                <Ban size={18} style={{ marginRight: '8px' }} />
                Suspend
              </Button>
            ) : user.status === 'SUSPENDED' ? (
              <Button variant="success" onClick={() => setShowSuspendModal(true)}>
                <CheckCircle size={18} style={{ marginRight: '8px' }} />
                Activate
              </Button>
            ) : null}
          </div>
        </div>
      </div>

      <div style={{ display: 'grid', gridTemplateColumns: '2fr 1fr', gap: '20px' }}>
        <div style={{ display: 'flex', flexDirection: 'column', gap: '20px' }}>
          <Card title="User Information">
            <div style={{ display: 'grid', gridTemplateColumns: '1fr 1fr', gap: '16px' }}>
              <div>
                <div style={{ fontSize: '12px', color: 'var(--color-text-secondary)' }}>
                  First Name
                </div>
                <div style={{ fontSize: '14px', marginTop: '4px' }}>
                  {user.firstName}
                </div>
              </div>
              <div>
                <div style={{ fontSize: '12px', color: 'var(--color-text-secondary)' }}>
                  Last Name
                </div>
                <div style={{ fontSize: '14px', marginTop: '4px' }}>
                  {user.lastName}
                </div>
              </div>
              <div>
                <div style={{ fontSize: '12px', color: 'var(--color-text-secondary)' }}>
                  Email
                </div>
                <div style={{ fontSize: '14px', marginTop: '4px' }}>
                  {user.email}
                </div>
              </div>
              <div>
                <div style={{ fontSize: '12px', color: 'var(--color-text-secondary)' }}>
                  Role
                </div>
                <div style={{ fontSize: '14px', marginTop: '4px' }}>
                  {user.role}
                </div>
              </div>
            </div>
          </Card>
        </div>

        <div style={{ display: 'flex', flexDirection: 'column', gap: '20px' }}>
          <Card title="Account Timeline">
            <div style={{ display: 'flex', flexDirection: 'column', gap: '16px' }}>
              <div>
                <div style={{ fontSize: '12px', color: 'var(--color-text-secondary)' }}>
                  Joined
                </div>
                <div style={{ fontSize: '14px', marginTop: '4px' }}>
                  {format(new Date(user.createdAt), 'PPp')}
                </div>
              </div>
              {user.lastLoginAt && (
                <div>
                  <div style={{ fontSize: '12px', color: 'var(--color-text-secondary)' }}>
                    Last Login
                  </div>
                  <div style={{ fontSize: '14px', marginTop: '4px' }}>
                    {format(new Date(user.lastLoginAt), 'PPp')}
                  </div>
                </div>
              )}
            </div>
          </Card>
        </div>
      </div>

      <Modal
        isOpen={showSuspendModal}
        onClose={() => setShowSuspendModal(false)}
        title={user.status === 'ACTIVE' ? 'Suspend User' : 'Activate User'}
        footer={
          <>
            <Button variant="secondary" onClick={() => setShowSuspendModal(false)}>
              Cancel
            </Button>
            <Button
              variant={user.status === 'ACTIVE' ? 'danger' : 'success'}
              onClick={handleSuspend}
            >
              Confirm
            </Button>
          </>
        }
      >
        {user.status === 'ACTIVE' && (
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
        )}
        {user.status !== 'ACTIVE' && (
          <p>Are you sure you want to reactivate this user?</p>
        )}
      </Modal>

      <Modal
        isOpen={showRoleModal}
        onClose={() => setShowRoleModal(false)}
        title="Change User Role"
        footer={
          <>
            <Button variant="secondary" onClick={() => setShowRoleModal(false)}>
              Cancel
            </Button>
            <Button variant="primary" onClick={handleRoleUpdate}>
              Update Role
            </Button>
          </>
        }
      >
        <Select
          value={newRole}
          onChange={(e) => setNewRole(e.target.value)}
          options={[
            { value: '', label: 'Select a role' },
            { value: 'ADMIN', label: 'Admin' },
            { value: 'SUPPORT', label: 'Support' },
            { value: 'MODERATOR', label: 'Moderator' },
          ]}
          label="New Role"
        />
      </Modal>
    </div>
  );
}
