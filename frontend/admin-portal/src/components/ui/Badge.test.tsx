import { render, screen } from '@testing-library/react';
import { describe, expect, it } from 'vitest';
import { Badge } from './Badge';

describe('Badge Component', () => {
  it('renders badge content', () => {
    render(<Badge>Verified</Badge>);
    expect(screen.getByText('Verified')).toBeInTheDocument();
  });

  it('applies success styling', () => {
    render(<Badge variant="success">Approved</Badge>);
    const badge = screen.getByText('Approved');
    expect(badge).toHaveStyle({ backgroundColor: '#dcfce7', color: '#166534' });
  });

  it('applies danger styling', () => {
    render(<Badge variant="danger">Rejected</Badge>);
    const badge = screen.getByText('Rejected');
    expect(badge).toHaveStyle({ backgroundColor: '#fee2e2', color: '#991b1b' });
  });

  it('applies custom inline styles when provided', () => {
    render(<Badge style={{ margin: '10px' }}>Custom</Badge>);
    const badge = screen.getByText('Custom');
    expect(badge).toHaveStyle({ margin: '10px' });
  });
});
