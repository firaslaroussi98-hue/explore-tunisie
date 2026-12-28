/**
 * Where the visitor is, for "Near me". Only in the memory of this page: never in an address, which servers and browsers write down,
 * and never in browser storage.
 */
let known: string | null = null;

export const visitorPosition = () => known;
export const forgetPosition = () => { known = null; };

/** Two decimals, about one kilometre. The service refuses more. */
export const rounded = (latitude: number, longitude: number) => `${Number(latitude.toFixed(2))},${Number(longitude.toFixed(2))}`;

/** Asks the browser, which asks the visitor. A rough position is enough, and quicker. */
export function findPosition(): Promise<string> {
  return new Promise((resolve, reject) => {
    if (!('geolocation' in navigator)) return reject(new Error('No position in this browser'));
    navigator.geolocation.getCurrentPosition(
      ({ coords }) => resolve(known = rounded(coords.latitude, coords.longitude)),
      reject,
      { enableHighAccuracy: false, timeout: 15_000, maximumAge: 600_000 },
    );
  });
}

export const positionHeader = (position: string) => ({ 'X-Visitor-Position': position });
