import type { UseQueryResult } from '@tanstack/react-query';
import type { ReactNode } from 'react';
import type { Page } from '@shared/api/types';
import { Notice } from '@shared/components/Notice';
import { Pager } from '@shared/components/Pager';
import { Loaded } from './Loaded';

interface Props<T> {
  query: UseQueryResult<Page<T>>;
  empty: string;
  children: (item: T) => ReactNode;
}

export function List<T extends { id: string }>({ query, empty, children }: Props<T>) {
  return (
    <Loaded query={query}>
      {(page) => (page.items.length === 0 ? <Notice>{empty}</Notice> : (
        <>
          <ul className="divide-y divide-line border-y border-line">
            {page.items.map((item) => <li key={item.id} className="py-4">{children(item)}</li>)}
          </ul>
          <Pager page={page.page} totalPages={page.totalPages} />
        </>
      ))}
    </Loaded>
  );
}
