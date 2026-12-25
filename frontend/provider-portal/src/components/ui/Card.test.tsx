import { render, screen } from '@testing-library/react';
import { describe, expect, it } from 'vitest';
import { Card, CardHeader, CardTitle } from './Card';

describe('Card Component', () => {
  it('renders card content', () => {
    render(
      <Card>
        <CardHeader>
          <CardTitle>Activity Summary</CardTitle>
        </CardHeader>
        <p>Card body content</p>
      </Card>
    );

    expect(screen.getByRole('heading', { name: 'Activity Summary' })).toBeInTheDocument();
    expect(screen.getByText('Card body content')).toBeInTheDocument();
  });

  it('applies padding by default', () => {
    const { container } = render(<Card>Content</Card>);
    expect(container.firstChild).toHaveClass('p-6');
  });

  it('omits padding when padding is false', () => {
    const { container } = render(<Card padding={false}>Content</Card>);
    expect(container.firstChild).not.toHaveClass('p-6');
  });
});
