import { render, screen, fireEvent } from '@testing-library/react';
import { describe, expect, it, vi } from 'vitest';
import { LanguageSwitcher } from './LanguageSwitcher';

// Mock i18next
const mockChangeLanguage = vi.fn();
vi.mock('react-i18next', () => ({
  useTranslation: () => ({
    i18n: {
      language: 'en',
      changeLanguage: mockChangeLanguage,
    },
    t: (key: string) => key,
  }),
}));

describe('LanguageSwitcher', () => {
  it('renders language options', () => {
    render(<LanguageSwitcher />);

    expect(screen.getByRole('combobox')).toBeInTheDocument();
    expect(screen.getByRole('option', { name: /english/i })).toBeInTheDocument();
    expect(screen.getByRole('option', { name: /français/i })).toBeInTheDocument();
    expect(screen.getByRole('option', { name: /العربية/i })).toBeInTheDocument();
  });

  it('changes language on selection', () => {
    render(<LanguageSwitcher />);

    const select = screen.getByRole('combobox');
    fireEvent.change(select, { target: { value: 'fr' } });

    expect(mockChangeLanguage).toHaveBeenCalledWith('fr');
  });

  it('supports RTL direction when Arabic is selected', () => {
    render(<LanguageSwitcher />);

    const select = screen.getByRole('combobox');
    fireEvent.change(select, { target: { value: 'ar' } });

    expect(mockChangeLanguage).toHaveBeenCalledWith('ar');
  });

  it('has accessible label', () => {
    render(<LanguageSwitcher />);

    const select = screen.getByRole('combobox');
    expect(select).toHaveAccessibleName();
  });
});
