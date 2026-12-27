import http from 'k6/http';

export const site = __ENV.SITE || 'http://localhost:8080';

/**
 * Every visitor has an address of their own, as behind the proxy in production: the limits count for each visitor.
 * The gateway only believes this header with FORWARD_HEADERS_STRATEGY=framework.
 */
export function visitor(number) {
  return { 'X-Forwarded-For': `10.${(number >> 16) & 255}.${(number >> 8) & 255}.${number & 255}` };
}

export function get(path, number, name) {
  return http.get(site + path, { headers: visitor(number), tags: { name: name || path } });
}

const paths = ['/fr', '/ar', '/fr/activities', '/fr/destinations/el-haouaria', '/en/categories/hiking'];

/** One page as a person opens it: the page, then the data that it asks for. */
export function openPage(number) {
  const page = paths[number % paths.length];
  const answers = [get(page, number)];
  answers.push(get('/api/v1/session', number));
  if (page === '/fr/activities') answers.push(get(`/api/v1/activities?size=12&q=${number % 2 ? 'mer' : 'zz'}`, number, '/api/v1/activities'));
  return answers;
}
