import { useState } from 'react';
import { useTranslation } from 'react-i18next';
import { Card } from '@/components/ui/Card';
import { Button } from '@/components/ui/Button';
import { Badge } from '@/components/ui/Badge';
import { EmptyState } from '@/components/ui/EmptyState';
import type { Notification } from '../types';

export function NotificationsPage() {
  const { t } = useTranslation();
  const [notifications, setNotifications] = useState<Notification[]>([
    {
      id: '1',
      userId: 'user1',
      type: 'BOOKING_CONFIRMED',
      title: 'Booking Confirmed!',
      message: 'Your booking for Sahara Desert Safari has been confirmed.',
      read: false,
      actionUrl: '/bookings/1',
      createdAt: '2026-02-15T14:30:00Z',
    },
    {
      id: '2',
      userId: 'user1',
      type: 'PAYMENT_SUCCEEDED',
      title: 'Payment Successful',
      message: 'We received your payment of 120 TND.',
      read: true,
      actionUrl: '/bookings/1',
      createdAt: '2026-02-15T14:28:00Z',
    },
  ]);

  const markAsRead = (id: string) => {
    setNotifications(
      notifications.map((n) => (n.id === id ? { ...n, read: true } : n))
    );
  };

  const markAllAsRead = () => {
    setNotifications(notifications.map((n) => ({ ...n, read: true })));
  };

  return (
    <div className="min-h-screen bg-slate-50 py-8">
      <div className="container mx-auto max-w-2xl px-4">
        <div className="flex items-center justify-between mb-6">
          <h1 className="text-3xl font-bold text-slate-900">
            {t('notifications.title', 'Notifications')}
          </h1>
          {notifications.some((n) => !n.read) && (
            <Button variant="ghost" size="sm" onClick={markAllAsRead}>
              {t('notifications.markAllRead', 'Mark all as read')}
            </Button>
          )}
        </div>

        {notifications.length > 0 ? (
          <div className="space-y-3">
            {notifications.map((notification) => (
              <Card
                key={notification.id}
                className={`${!notification.read ? 'bg-emerald-50/50' : ''}`}
              >
                <div className="flex items-start justify-between gap-4">
                  <div className="flex-1">
                    <div className="flex items-center gap-2 mb-1">
                      <h3 className="font-semibold text-slate-900">
                        {notification.title}
                      </h3>
                      {!notification.read && (
                        <Badge variant="info" size="sm">
                          New
                        </Badge>
                      )}
                    </div>
                    <p className="text-slate-600 text-sm mb-2">
                      {notification.message}
                    </p>
                    <span className="text-xs text-slate-400">
                      {new Date(notification.createdAt).toLocaleString()}
                    </span>
                  </div>
                  {!notification.read && (
                    <Button
                      variant="ghost"
                      size="sm"
                      onClick={() => markAsRead(notification.id)}
                    >
                      {t('notifications.markRead', 'Mark read')}
                    </Button>
                  )}
                </div>
              </Card>
            ))}
          </div>
        ) : (
          <EmptyState
            title={t('notifications.empty', 'No notifications')}
            description={t(
              'notifications.emptyDescription',
              "You're all caught up! We'll notify you when something important happens."
            )}
          />
        )}
      </div>
    </div>
  );
}
