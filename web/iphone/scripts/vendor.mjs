import { copyFile, mkdir } from 'node:fs/promises';
const root = new URL('../', import.meta.url);
await mkdir(new URL('dist/vendor/', root), { recursive: true });
for (const [source, target] of [
  ['bwip-js/dist/bwip-js-min.js', 'bwip-js.min.js'],
  ['@zxing/browser/umd/zxing-browser.min.js', 'zxing-browser.min.js'],
  ['bwip-js/LICENSE', 'bwip-js.LICENSE'],
  ['@zxing/browser/LICENSE', 'zxing-browser.LICENSE']
]) await copyFile(new URL(`node_modules/${source}`, root), new URL(`dist/vendor/${target}`, root));
