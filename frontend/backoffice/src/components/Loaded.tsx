import type { UseQueryResult } from '@tanstack/react-query';
import type { ReactNode } from 'react';
import { Loading, Notice } from '@shared/components/Notice';
import { useProblem } from '@shared/useProblem';

/** Shows a query: waiting, failed with a retry, or its data. */
export function Loaded<T>({ query, children }: { query: UseQueryResult<T>; children: (data: T) => ReactNode }) {
  const problem = useProblem();
  if (query.data !== undefined) return children(query.data);
  if (query.isError) return <Notice onRetry={() => void query.refetch()}>{problem(query.error)}</Notice>;
  return <Loading />;
}
