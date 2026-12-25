import { render, screen } from '@testing-library/react';
import { MemoryRouter } from 'react-router-dom';
import { describe, expect, it } from 'vitest';
import { ActivityCard } from './ActivityCard';
import type { ActivitySummary } from '../types';

const activity: ActivitySummary = {
  id: 'a1',
  providerId: 'p1',
  slug: 'boat-trip',
  title: 'Boat trip',
  summary: 'Along the coast of El Haouaria',
  status: 'PUBLISHED',
  categoryId: 'c1',
  destinationId: 'd1',
  durationMinutes: 120,
  minParticipants: 1,
  maxParticipants: 10,
  priceAmount: 45,
  priceCurrency: 'TND',
  languages: ['FR', 'EN'],
  tags: ['sea'],
};

describe('ActivityCard', () => {
  it('renders the title and formatted price', () => {
    render(
      <MemoryRouter>
        <ActivityCard activity={activity} />
      </MemoryRouter>,
    );

    expect(screen.getByRole('heading', { name: 'Boat trip' })).toBeInTheDocument();
    expect(screen.getByText(/45/)).toBeInTheDocument();
    expect(screen.getByRole('link', { name: /view details/i })).toHaveAttribute(
      'href',
      '/activities/a1',
    );
  });
});
