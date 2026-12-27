// One Node process uses one processor. This starts WEB_WORKERS of them on the same port, and a new one when one dies.
import cluster from 'node:cluster';
import { availableParallelism } from 'node:os';
import { fileURLToPath } from 'node:url';

const workers = Number(process.env.WEB_WORKERS) || Math.min(4, availableParallelism());
// Browsers only follow the sign-out to an address that the page allows, so a wrong one leaves the login open.
const production = (process.env.SPRING_PROFILES_ACTIVE ?? '').split(',').some((profile) => profile.trim() === 'prod');
const wrong = ['KEYCLOAK_PUBLIC_URL', 'PUBLIC_URL'].filter((name) => !(process.env[name] ?? '').startsWith(production ? 'https://' : 'http'));
if (wrong.length) {
  console.error(`The site does not start: ${wrong.join(' and ')} must be an address${production ? ' with https://' : ''}`);
  process.exit(1);
}

let stopping = false;
let started = false;

cluster.setupPrimary({
  exec: fileURLToPath(import.meta.resolve('@react-router/serve/package.json')).replace(/package\.json$/, 'bin.cjs'),
  args: [fileURLToPath(new URL('build/server/index.js', import.meta.url))],
});
for (let i = 0; i < workers; i++) cluster.fork();
cluster.on('listening', () => { started = true; });
cluster.on('exit', (worker, code) => {
  if (stopping) return;
  if (!started) process.exit(code || 1); // it cannot start at all: say so, instead of trying for ever
  console.error(`Web worker ${worker.process.pid} ended with ${code}; another one starts`);
  setTimeout(() => cluster.fork(), 1000);
});
for (const signal of ['SIGTERM', 'SIGINT']) {
  process.on(signal, () => {
    stopping = true;
    for (const worker of Object.values(cluster.workers)) worker.process.kill(signal);
  });
}
