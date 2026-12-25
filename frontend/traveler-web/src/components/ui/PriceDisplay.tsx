import { formatPrice } from '@/lib/format';

export interface PriceDisplayProps {
  amount: number;
  currency: string;
  size?: 'sm' | 'md' | 'lg';
  showCurrency?: boolean;
  className?: string;
}

export function PriceDisplay({
  amount,
  currency,
  size = 'md',
  showCurrency = true,
  className = '',
}: PriceDisplayProps) {
  const sizes = {
    sm: 'text-sm',
    md: 'text-lg',
    lg: 'text-2xl',
  };

  const formattedPrice = formatPrice(amount, currency);

  return (
    <span className={`font-semibold text-slate-900 ${sizes[size]} ${className}`}>
      {formattedPrice}
      {showCurrency && currency !== 'TND' && (
        <span className="text-sm ml-1 text-slate-500">{currency}</span>
      )}
    </span>
  );
}
