import type { ReactNode } from 'react';

interface Props {
  /** Fills the whole area. Without a photo the sea colour stays. */
  photo?: ReactNode;
  tall?: boolean;
  children: ReactNode;
}

/** The top of a page that sells something. The site header lies on it: see `handle` in the routes. */
export function Hero({ photo, tall = false, children }: Props) {
  const height = !photo ? 'pt-28 sm:pt-36' : tall ? 'min-h-[min(92svh,60rem)] pt-28' : 'min-h-[min(74svh,48rem)] pt-28';
  return (
    <section className={`on-dark relative flex items-end overflow-hidden bg-deep text-white ${height}`}>
      {photo}
      {photo && <div className="shade absolute inset-0" />}
      <div className="page relative pb-8 sm:pb-14">{children}</div>
    </section>
  );
}

/** Photos are about 3:2, so on a tall phone the browser needs one much wider than the screen. */
export const heroSizes = (height: number) => `max(100vw, ${Math.round(height * 1.4)}svh)`;
export const heroPhoto = 'absolute inset-0 size-full object-cover';

/** Lets the header lie on the photo. */
export const overPhoto = { overPhoto: true };
