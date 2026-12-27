import { AsyncLocalStorage } from 'node:async_hooks';
import { serverHeaders } from '@shared/api/client';

const header = 'X-Etx-Visitor';
const visitor = new AsyncLocalStorage<string | null>();

serverHeaders.current = (): Record<string, string> => {
  const signed = visitor.getStore();
  return signed ? { [header]: signed } : {};
};

/** Calls to the gateway made while a page is prepared carry the number that the gateway gave to its visitor. */
export function onBehalfOf<T>(request: Request, work: () => Promise<T>): Promise<T> {
  return visitor.run(request.headers.get(header), work);
}
