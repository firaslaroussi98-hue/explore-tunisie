/** The parts of the site that keep their own audit log and their own failed messages. */
export const areas = ['identity', 'catalog', 'booking', 'payment', 'review', 'notification'] as const;
export type Area = (typeof areas)[number];

export const areaOf = (value: string | null): Area => areas.find((area) => area === value) ?? 'identity';

/** Of the numbers of accounts and bookings, for an input. */
export const numberPattern = '\\s*[0-9a-fA-F]{8}(-[0-9a-fA-F]{4}){3}-[0-9a-fA-F]{12}\\s*';
export const isNumber = (value: string) => new RegExp(`^${numberPattern}$`).test(value);
