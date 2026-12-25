export type PreferredLanguage = 'EN' | 'FR' | 'AR';

export interface UserProfile {
  id: string;
  email: string;
  displayName: string;
  phoneNumber?: string;
  avatarUrl?: string;
  preferredLanguage: PreferredLanguage;
  createdAt: string;
}

export interface UpdateProfileRequest {
  displayName?: string;
  phoneNumber?: string;
  preferredLanguage?: PreferredLanguage;
}

export interface UserPreferences {
  emailNotifications: boolean;
  smsNotifications: boolean;
  marketingEmails: boolean;
}
