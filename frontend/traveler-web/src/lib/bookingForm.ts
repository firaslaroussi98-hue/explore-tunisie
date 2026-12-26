/** Phones in Arabic often write ٠١٢; the service and the provider's phone need 012. */
export function phoneDigits(typed: string): string {
  return typed.replace(/[٠-٩۰-۹]/g, (digit) => String(digit.charCodeAt(0) % 16));
}

/**
 * The same request keeps its key, so that a repeated click or a lost answer never books twice.
 * Changed content is another booking and needs another key.
 */
export function requestKeys(newKey: () => string = () => crypto.randomUUID()) {
  let last: { body: string; key: string } | undefined;
  return (body: string): string => {
    if (last?.body !== body) last = { body, key: newKey() };
    return last.key;
  };
}

/** "14:05" until the end, never below zero. */
export function timeLeft(until: string, now: number): string {
  const seconds = Math.max(0, Math.ceil((Date.parse(until) - now) / 1000));
  return `${Math.floor(seconds / 60)}:${String(seconds % 60).padStart(2, '0')}`;
}
