import { z } from 'zod';

export const providerProfileSchema = z.object({
  businessName: z.string().min(2, 'Business name must be at least 2 characters'),
  businessType: z.string().min(1, 'Business type is required'),
  contactEmail: z.string().email('Invalid email address'),
  contactPhone: z.string().min(8, 'Phone number must be at least 8 characters'),
  address: z.string().min(5, 'Address must be at least 5 characters'),
  city: z.string().min(2, 'City is required'),
  country: z.string().min(2, 'Country is required'),
  description: z.string().min(50, 'Description must be at least 50 characters'),
});

export const activityBasicInfoSchema = z.object({
  title: z.string().min(5, 'Title must be at least 5 characters'),
  description: z.string().min(100, 'Description must be at least 100 characters'),
  category: z.string().min(1, 'Category is required'),
  destination: z.string().min(1, 'Destination is required'),
});

export const activityDetailsSchema = z.object({
  duration: z.number().min(1, 'Duration must be at least 1'),
  durationUnit: z.enum(['HOURS', 'DAYS']),
  languages: z.array(z.string()).min(1, 'At least one language is required'),
  requirements: z.string(),
  minCapacity: z.number().min(1, 'Minimum capacity must be at least 1'),
  maxCapacity: z.number().min(1, 'Maximum capacity must be at least 1'),
});

export const activityPricingSchema = z.object({
  price: z.number().min(0, 'Price must be positive'),
  currency: z.string().min(1, 'Currency is required'),
  groupDiscounts: z.array(
    z.object({
      minParticipants: z.number().min(2),
      discountPercent: z.number().min(0).max(100),
    })
  ),
});

export const activityPoliciesSchema = z.object({
  cancellationPolicy: z.string().min(20, 'Cancellation policy must be at least 20 characters'),
  refundPolicy: z.string().min(20, 'Refund policy must be at least 20 characters'),
});

export const scheduleSchema = z.object({
  activityId: z.string().min(1, 'Activity is required'),
  date: z.string().min(1, 'Date is required'),
  time: z.string().min(1, 'Time is required'),
  capacity: z.number().min(1, 'Capacity must be at least 1'),
});

export type ProviderProfileFormData = z.infer<typeof providerProfileSchema>;
export type ActivityBasicInfoFormData = z.infer<typeof activityBasicInfoSchema>;
export type ActivityDetailsFormData = z.infer<typeof activityDetailsSchema>;
export type ActivityPricingFormData = z.infer<typeof activityPricingSchema>;
export type ActivityPoliciesFormData = z.infer<typeof activityPoliciesSchema>;
export type ScheduleFormData = z.infer<typeof scheduleSchema>;
