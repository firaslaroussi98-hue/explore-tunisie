export function loader() {
  const site = process.env.PUBLIC_URL ?? 'http://localhost:8080';
  const text = ['User-agent: *', 'Disallow: /api/', 'Disallow: /backoffice/', 'Disallow: /login', '', `Sitemap: ${new URL('/sitemap.xml', site).href}`, ''];
  return new Response(text.join('\n'), { headers: { 'Content-Type': 'text/plain; charset=utf-8', 'Cache-Control': 'public, max-age=3600' } });
}
