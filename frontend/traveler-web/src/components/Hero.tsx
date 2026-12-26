import type { ReactNode } from 'react';

interface Props {
  /** Fills the whole area. Without a photo the sea colour stays. */
  photo?: ReactNode;
  tall?: boolean;
  children: ReactNode;
}

/** The top of a page that sells something. The site header lies on it (see `handle` in the routes), on up to three lines on a phone. */
export function Hero({ photo, tall = false, children }: Props) {
  const height = !photo ? '' : tall ? 'min-h-[min(92svh,60rem)]' : 'min-h-[min(74svh,48rem)]';
  return (
    <section className={`on-dark relative flex items-end overflow-hidden bg-deep pt-44 text-white sm:pt-36 ${height}`}>
      {photo}
      {photo && <div className="shade absolute inset-0" />}
      <div className="page relative pb-8 sm:pb-14">{children}</div>
    </section>
  );
}

/**
 * Photos are about 3:2, so a tall screen shows only the middle of a wide one. A phone still gets the medium
 * copy: the large one takes seconds there.
 */
export const heroSizes = (height: number) => `(max-width: 40rem) 75vw, max(100vw, ${Math.round(height * 1.4)}svh)`;
export const heroPhoto = 'absolute inset-0 size-full object-cover';

/** Lets the header lie on the photo. */
export const overPhoto = { overPhoto: true };
