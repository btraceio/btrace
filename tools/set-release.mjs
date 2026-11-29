// Record the release the site shows, in site/release.json. Run `npm run build` afterwards.
//
//   node tools/set-release.mjs <version> [--force]
//
// <version> is x.y.z or x.y.z-RCn; isRc follows from it. The file is left alone when it already
// names this release or a newer one (3.0.0-RC1 < 3.0.0-RC2 < 3.0.0 < 3.0.1-RC1), so a patch
// release of an older line does not take the site backwards; --force writes it regardless.
// The btrace release workflow (job update-site) runs this after every published release.
import { readFile, writeFile } from 'node:fs/promises';

const file = new URL('../site/release.json', import.meta.url);
const SHAPE = /^(\d+)\.(\d+)\.(\d+)(?:-RC(\d+))?$/;
const args = process.argv.slice(2);
const force = args.includes('--force');
const [version, ...rest] = args.filter(a => a !== '--force');
if (!version || rest.length || !SHAPE.test(version)) {
  console.error('usage: node tools/set-release.mjs <x.y.z | x.y.z-RCn> [--force]');
  process.exit(2);
}
const order = v => {
  const [, major, minor, patch, rc] = v.match(SHAPE);
  return [Number(major), Number(minor), Number(patch), rc === undefined ? Infinity : Number(rc)];
};
const newer = (a, b) => {
  const x = order(a), y = order(b);
  for (let i = 0; i < 4; i++) if (x[i] !== y[i]) return x[i] > y[i];
  return false;
};
const current = JSON.parse(await readFile(file, 'utf8')).version;
if (!force && SHAPE.test(current) && !newer(version, current)) {
  console.log(`site/release.json names ${current}, and ${version} is not newer; unchanged.`);
  process.exit(0);
}
await writeFile(file, JSON.stringify({ version, isRc: /-RC\d+$/.test(version) }, null, 2) + '\n');
console.log(`site/release.json: ${current} -> ${version}`);
