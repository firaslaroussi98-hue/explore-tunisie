import { useProblem } from '@shared/useProblem';

/** Next to the button that failed. */
export function Failure({ error }: { error: unknown }) {
  const problem = useProblem();
  return error ? <p role="alert" className="border-s-4 border-red-700 ps-4 text-red-800">{problem(error)}</p> : null;
}
