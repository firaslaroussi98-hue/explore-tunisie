import { CSSProperties, ChangeEvent } from 'react';

interface SelectProps {
  value: string;
  onChange: (e: ChangeEvent<HTMLSelectElement>) => void;
  options: { value: string; label: string }[];
  placeholder?: string;
  disabled?: boolean;
  style?: CSSProperties;
  label?: string;
}

export function Select({
  value,
  onChange,
  options,
  placeholder,
  disabled = false,
  style,
  label,
}: SelectProps) {
  return (
    <div style={{ display: 'flex', flexDirection: 'column', gap: '6px' }}>
      {label && (
        <label style={{ fontSize: '14px', fontWeight: '500' }}>{label}</label>
      )}
      <select
        value={value}
        onChange={onChange}
        disabled={disabled}
        style={{
          padding: '10px 12px',
          fontSize: '14px',
          border: '1px solid var(--color-border)',
          borderRadius: '6px',
          backgroundColor: disabled ? 'var(--color-bg-secondary)' : 'var(--color-bg)',
          color: 'var(--color-text)',
          outline: 'none',
          cursor: 'pointer',
          ...style,
        }}
      >
        {placeholder && (
          <option value="" disabled>
            {placeholder}
          </option>
        )}
        {options.map((option) => (
          <option key={option.value} value={option.value}>
            {option.label}
          </option>
        ))}
      </select>
    </div>
  );
}
