import type { UseQueryResult } from '@tanstack/react-query';
import type { ReactNode } from 'react';
import type { Page } from '@shared/api/types';
import { Notice } from '@shared/components/Notice';
import { Pager } from '@shared/components/Pager';
import { Loaded } from './Loaded';

interface Props<T> {
  query: UseQueryResult<Page<T>>;
  empty: string;
  /** For items without a number of their own. */
  keyOf?: (item: T) => string;
  children: (item: T) => ReactNode;
}

export function List<T extends object>({ query, empty, keyOf = (item) => (item as { id: string }).id, children }: Props<T>) {
  return (
    <Loaded query={query}>
      {(page) => (page.items.length === 0 ? <Notice>{empty}</Notice> : (
        <>
          <ul className="divide-y divide-line border-y border-line">
            {page.items.map((item) => <li key={keyOf(item)} className="py-4">{children(item)}</li>)}
          </ul>
          <Pager page={page.page} totalPages={page.totalPages} />
        </>
      ))}
    </Loaded>
  );
}
