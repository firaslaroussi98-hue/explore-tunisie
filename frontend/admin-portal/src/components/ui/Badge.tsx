import { ReactNode, CSSProperties } from 'react';

interface BadgeProps {
  children: ReactNode;
  variant?: 'default' | 'success' | 'warning' | 'danger' | 'info';
  style?: CSSProperties;
}

export function Badge({ children, variant = 'default', style }: BadgeProps) {
  const variantStyles: Record<string, CSSProperties> = {
    default: {
      backgroundColor: 'var(--color-bg-tertiary)',
      color: 'var(--color-text)',
    },
    success: {
      backgroundColor: '#dcfce7',
      color: '#166534',
    },
    warning: {
      backgroundColor: '#fed7aa',
      color: '#9a3412',
    },
    danger: {
      backgroundColor: '#fee2e2',
      color: '#991b1b',
    },
    info: {
      backgroundColor: '#dbeafe',
      color: '#1e40af',
    },
  };

  return (
    <span
      style={{
        display: 'inline-block',
        padding: '4px 12px',
        fontSize: '12px',
        fontWeight: '500',
        borderRadius: '12px',
        ...variantStyles[variant],
        ...style,
      }}
    >
      {children}
    </span>
  );
}
