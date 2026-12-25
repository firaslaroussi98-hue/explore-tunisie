/**
 * The seaside quarries of El Haouaria: dark chambers cut in the rock, lit from an opening in the
 * roof, with the sea beyond. A drawing, until there are real photographs with known rights.
 */
export function Coast({ className }: { className?: string }) {
  return (
    <svg viewBox="0 0 640 420" preserveAspectRatio="xMidYMax slice" aria-hidden="true" className={className}>
      <defs>
        <linearGradient id="light" x1="0" y1="0" x2="0" y2="1">
          <stop offset="0" stopColor="#f4b740" stopOpacity=".85" />
          <stop offset="1" stopColor="#f4b740" stopOpacity="0" />
        </linearGradient>
      </defs>
      <rect width="640" height="420" fill="#07323c" />
      <path d="M0 0h640v78l-92 22-70-14-96 30-88-22-104 26-90-24L0 112z" fill="#0a4350" />
      <path d="M96 420 176 96h132l92 324z" fill="#052730" />
      <path d="m214 96 58 0 74 324H142z" fill="url(#light)" />
      <path d="m214 96 58 0-8-34h-40z" fill="#f4b740" />
      <path d="m430 420 44-206h96l38 206z" fill="#0b6272" />
      <path d="M452 318h136l19 102H430z" fill="#2f93a1" />
      <path d="M449 340h140M443 366h150M437 394h162" stroke="#a9dbdf" strokeWidth="3" />
      <circle cx="540" cy="262" r="17" fill="#f4b740" />
      <path d="M0 420v-86l70-18 58 30 40 74z" fill="#0a4350" />
    </svg>
  );
}
