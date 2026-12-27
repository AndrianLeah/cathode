// Serves the built site as GitHub Pages does: plain files under /cathode/, a folder by its index.html, and 404.html for
// anything else.
// Usage: node serve.mjs [port]. SITE_DIR is the folder, build/site when it isn't set.
import { existsSync } from 'node:fs';
import { readFile } from 'node:fs/promises';
import { createServer } from 'node:http';
import { extname, join, resolve, sep } from 'node:path';
import { fileURLToPath } from 'node:url';

const BASE = '/cathode/';
const TYPES = {
  '.html': 'text/html; charset=utf-8',
  '.css': 'text/css; charset=utf-8',
  '.js': 'text/javascript; charset=utf-8',
  '.json': 'application/json',
  '.svg': 'image/svg+xml',
  '.txt': 'text/plain; charset=utf-8',
  '.webp': 'image/webp',
  '.woff2': 'font/woff2',
};

const port = Number(process.argv[2] ?? 4186);
const root = resolve(process.env.SITE_DIR ?? fileURLToPath(new URL('../../build/site', import.meta.url)));

if (!existsSync(join(root, 'index.html'))) {
  console.error(`No page in ${root}: run scripts/build-site.py, or say where it is with SITE_DIR.`);
  process.exit(1);
}

/** The file an address stands for, or null when it isn't one of the page's. */
function fileOf(address) {
  try {
    const path = decodeURIComponent(address.split('?')[0]);
    if (!path.startsWith(BASE)) return null;
    const file = resolve(root, path.slice(BASE.length), path.endsWith('/') ? 'index.html' : '');
    return file.startsWith(root + sep) && extname(file) in TYPES ? file : null;
  } catch {
    return null; // an address that can't be decoded
  }
}

createServer(async (request, response) => {
  const file = fileOf(request.url);
  const body = file && await readFile(file).catch(() => null);
  if (!body) {
    const missing = await readFile(join(root, '404.html')).catch(() => 'Not found');
    response.writeHead(404, { 'content-type': TYPES['.html'] }).end(missing);
    return;
  }
  // Pages lets a browser keep a file for ten minutes
  response.writeHead(200, { 'content-type': TYPES[extname(file)], 'cache-control': 'max-age=600' }).end(body);
}).listen(port, '127.0.0.1');
