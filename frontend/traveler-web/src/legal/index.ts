/** One part of a legal text. {site} and {owner} are filled in; `rules` marks the place of the cancellation rules. */
export interface Part {
  title: string;
  text?: string[];
  points?: string[];
  rules?: true;
}

/** The day of the last change of the words. Change it with them. */
export const legalTextsOf = '2026-12-27';

export function fill(text: string, values: { site: string; owner: string }): string {
  return text.replaceAll('{site}', values.site).replaceAll('{owner}', values.owner);
}
