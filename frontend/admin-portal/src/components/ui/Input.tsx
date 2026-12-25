import { CSSProperties, ChangeEvent } from 'react';

interface InputProps {
  type?: 'text' | 'email' | 'password' | 'number' | 'date' | 'search';
  value: string | number;
  onChange: (e: ChangeEvent<HTMLInputElement>) => void;
  placeholder?: string;
  disabled?: boolean;
  style?: CSSProperties;
  label?: string;
}

export function Input({
  type = 'text',
  value,
  onChange,
  placeholder,
  disabled = false,
  style,
  label,
}: InputProps) {
  return (
    <div style={{ display: 'flex', flexDirection: 'column', gap: '6px' }}>
      {label && (
        <label style={{ fontSize: '14px', fontWeight: '500' }}>{label}</label>
      )}
      <input
        type={type}
        value={value}
        onChange={onChange}
        placeholder={placeholder}
        disabled={disabled}
        style={{
          padding: '10px 12px',
          fontSize: '14px',
          border: '1px solid var(--color-border)',
          borderRadius: '6px',
          backgroundColor: disabled ? 'var(--color-bg-secondary)' : 'var(--color-bg)',
          color: 'var(--color-text)',
          outline: 'none',
          ...style,
        }}
      />
    </div>
  );
}
