/** Who gets money from the site: the address of the service, and the page of finance. */
export const payees = {
  providers: { api: '/admin/earnings', page: 'finance/earnings' },
  partners: { api: '/admin/partner-earnings', page: 'finance/partners' },
} as const;
export type Payees = keyof typeof payees;
