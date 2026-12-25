import { describe, expect, it } from 'vitest';
import {
  providerProfileSchema,
  activityBasicInfoSchema,
  activityDetailsSchema,
  activityPricingSchema,
  activityPoliciesSchema,
  scheduleSchema,
} from './schemas';

describe('Validation Schemas', () => {
  describe('providerProfileSchema', () => {
    it('validates a valid provider profile', () => {
      const validData = {
        businessName: 'Tunisia Adventures',
        businessType: 'TOUR_OPERATOR',
        contactEmail: 'contact@tunisia-adventures.com',
        contactPhone: '+216 71 123 456',
        address: '123 Avenue Habib Bourguiba',
        city: 'Tunis',
        country: 'Tunisia',
        description: 'A' .repeat(50),
      };

      const result = providerProfileSchema.safeParse(validData);
      expect(result.success).toBe(true);
    });

    it('rejects short business name', () => {
      const invalidData = {
        businessName: 'A',
        businessType: 'TOUR_OPERATOR',
        contactEmail: 'contact@example.com',
        contactPhone: '+216 71 123 456',
        address: '123 Street',
        city: 'Tunis',
        country: 'Tunisia',
        description: 'A' .repeat(50),
      };

      const result = providerProfileSchema.safeParse(invalidData);
      expect(result.success).toBe(false);
      if (!result.success) {
        expect(result.error.issues[0].message).toContain('Business name must be at least 2 characters');
      }
    });

    it('rejects invalid email address', () => {
      const invalidData = {
        businessName: 'Valid Name',
        businessType: 'TOUR_OPERATOR',
        contactEmail: 'not-an-email',
        contactPhone: '+216 71 123 456',
        address: '123 Street',
        city: 'Tunis',
        country: 'Tunisia',
        description: 'A' .repeat(50),
      };

      const result = providerProfileSchema.safeParse(invalidData);
      expect(result.success).toBe(false);
      if (!result.success) {
        expect(result.error.issues[0].message).toContain('Invalid email address');
      }
    });

    it('rejects short description', () => {
      const invalidData = {
        businessName: 'Valid Name',
        businessType: 'TOUR_OPERATOR',
        contactEmail: 'contact@example.com',
        contactPhone: '+216 71 123 456',
        address: '123 Street',
        city: 'Tunis',
        country: 'Tunisia',
        description: 'Too short',
      };

      const result = providerProfileSchema.safeParse(invalidData);
      expect(result.success).toBe(false);
      if (!result.success) {
        expect(result.error.issues[0].message).toContain('Description must be at least 50 characters');
      }
    });
  });

  describe('activityBasicInfoSchema', () => {
    it('validates valid basic info', () => {
      const validData = {
        title: 'El Haouaria Sea Caves Exploration',
        description: 'A'.repeat(100),
        category: 'ADVENTURE',
        destination: 'EL_HAOUARIA',
      };

      const result = activityBasicInfoSchema.safeParse(validData);
      expect(result.success).toBe(true);
    });

    it('rejects short title', () => {
      const invalidData = {
        title: 'Trip',
        description: 'A'.repeat(100),
        category: 'ADVENTURE',
        destination: 'EL_HAOUARIA',
      };

      const result = activityBasicInfoSchema.safeParse(invalidData);
      expect(result.success).toBe(false);
    });

    it('rejects short description under 100 characters', () => {
      const invalidData = {
        title: 'El Haouaria Sea Caves Exploration',
        description: 'Short description',
        category: 'ADVENTURE',
        destination: 'EL_HAOUARIA',
      };

      const result = activityBasicInfoSchema.safeParse(invalidData);
      expect(result.success).toBe(false);
    });
  });

  describe('activityPricingSchema', () => {
    it('validates price and discounts', () => {
      const validData = {
        price: 75.5,
        currency: 'TND',
        groupDiscounts: [
          { minParticipants: 4, discountPercent: 10 },
          { minParticipants: 8, discountPercent: 20 },
        ],
      };

      const result = activityPricingSchema.safeParse(validData);
      expect(result.success).toBe(true);
    });

    it('rejects negative price', () => {
      const invalidData = {
        price: -10,
        currency: 'TND',
        groupDiscounts: [],
      };

      const result = activityPricingSchema.safeParse(invalidData);
      expect(result.success).toBe(false);
    });
  });

  describe('scheduleSchema', () => {
    it('validates valid schedule', () => {
      const validData = {
        activityId: 'act-123',
        date: '2026-11-15',
        time: '09:00',
        capacity: 12,
      };

      const result = scheduleSchema.safeParse(validData);
      expect(result.success).toBe(true);
    });

    it('rejects zero capacity', () => {
      const invalidData = {
        activityId: 'act-123',
        date: '2026-11-15',
        time: '09:00',
        capacity: 0,
      };

      const result = scheduleSchema.safeParse(invalidData);
      expect(result.success).toBe(false);
    });
  });
});
