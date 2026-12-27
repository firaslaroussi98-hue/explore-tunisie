/** Files that exist are served before this. A missing one must not cost a whole page. */
export const loader = () => new Response('Not found', { status: 404, headers: { 'Content-Type': 'text/plain' } });
