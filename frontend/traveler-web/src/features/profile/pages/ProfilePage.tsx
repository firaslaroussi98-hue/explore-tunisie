import { useState } from 'react';
import { useTranslation } from 'react-i18next';
import { Card } from '@/components/ui/Card';
import { Button } from '@/components/ui/Button';
import { Input } from '@/components/ui/Input';
import { Select } from '@/components/ui/Select';
import { useToast } from '@/components/ui/Toast';
import type { UserProfile, PreferredLanguage } from '../types';

export function ProfilePage() {
  const { t, i18n } = useTranslation();
  const { showToast } = useToast();

  const [profile, setProfile] = useState<UserProfile>({
    id: '1',
    email: 'traveler@example.com',
    displayName: 'Amira Ben Ali',
    phoneNumber: '+216 98 123 456',
    preferredLanguage: 'EN',
    createdAt: '2026-01-15T10:00:00Z',
  });

  const [isEditing, setIsEditing] = useState(false);
  const [formData, setFormData] = useState({
    displayName: profile.displayName,
    phoneNumber: profile.phoneNumber || '',
    preferredLanguage: profile.preferredLanguage,
  });

  const handleSubmit = (e: React.FormEvent) => {
    e.preventDefault();
    setProfile({
      ...profile,
      displayName: formData.displayName,
      phoneNumber: formData.phoneNumber,
      preferredLanguage: formData.preferredLanguage,
    });
    i18n.changeLanguage(formData.preferredLanguage.toLowerCase());
    setIsEditing(false);
    showToast(t('profile.updated', 'Profile updated successfully'), 'success');
  };

  return (
    <div className="min-h-screen bg-slate-50 py-8">
      <div className="container mx-auto max-w-2xl px-4">
        <h1 className="text-3xl font-bold text-slate-900 mb-6">
          {t('profile.title', 'My Profile')}
        </h1>

        <Card>
          <div className="flex items-center gap-4 pb-6 border-b border-slate-200">
            <div className="w-16 h-16 bg-emerald-100 rounded-full flex items-center justify-center text-emerald-600 text-2xl font-bold">
              {profile.displayName[0]}
            </div>
            <div>
              <h2 className="text-xl font-semibold text-slate-900">
                {profile.displayName}
              </h2>
              <p className="text-slate-600">{profile.email}</p>
            </div>
          </div>

          {isEditing ? (
            <form onSubmit={handleSubmit} className="mt-6 space-y-4">
              <Input
                label={t('profile.displayName', 'Display Name')}
                value={formData.displayName}
                onChange={(e) =>
                  setFormData({ ...formData, displayName: e.target.value })
                }
                required
              />

              <Input
                label={t('profile.phoneNumber', 'Phone Number')}
                value={formData.phoneNumber}
                onChange={(e) =>
                  setFormData({ ...formData, phoneNumber: e.target.value })
                }
              />

              <Select
                label={t('profile.language', 'Preferred Language')}
                options={[
                  { value: 'EN', label: 'English' },
                  { value: 'FR', label: 'Français' },
                  { value: 'AR', label: 'العربية' },
                ]}
                value={formData.preferredLanguage}
                onChange={(e) =>
                  setFormData({
                    ...formData,
                    preferredLanguage: e.target.value as PreferredLanguage,
                  })
                }
              />

              <div className="flex gap-3 pt-4">
                <Button
                  type="button"
                  variant="outline"
                  onClick={() => setIsEditing(false)}
                >
                  {t('common.cancel', 'Cancel')}
                </Button>
                <Button type="submit">{t('common.save', 'Save Changes')}</Button>
              </div>
            </form>
          ) : (
            <div className="mt-6 space-y-4">
              <div>
                <label className="text-sm text-slate-500">
                  {t('profile.displayName', 'Display Name')}
                </label>
                <p className="font-medium text-slate-900">{profile.displayName}</p>
              </div>

              <div>
                <label className="text-sm text-slate-500">
                  {t('profile.email', 'Email Address')}
                </label>
                <p className="font-medium text-slate-900">{profile.email}</p>
              </div>

              <div>
                <label className="text-sm text-slate-500">
                  {t('profile.phoneNumber', 'Phone Number')}
                </label>
                <p className="font-medium text-slate-900">
                  {profile.phoneNumber || t('profile.notSet', 'Not set')}
                </p>
              </div>

              <div>
                <label className="text-sm text-slate-500">
                  {t('profile.language', 'Preferred Language')}
                </label>
                <p className="font-medium text-slate-900">
                  {profile.preferredLanguage === 'EN'
                    ? 'English'
                    : profile.preferredLanguage === 'FR'
                    ? 'Français'
                    : 'العربية'}
                </p>
              </div>

              <div className="pt-4 border-t border-slate-200">
                <Button onClick={() => setIsEditing(true)}>
                  {t('profile.edit', 'Edit Profile')}
                </Button>
              </div>
            </div>
          )}
        </Card>
      </div>
    </div>
  );
}
