import assert from 'node:assert/strict';
import fs from 'node:fs';
import { test } from 'node:test';
import { requestFailure } from '../../checks/navigation.mjs';

for (const base of ['/', '/slop/']) test('only cancelled local pictures are harmless under ' + base, t => {
  const dist = fs.mkdtempSync('.private/navigation-');
  t.after(() => fs.rmSync(dist, { recursive: true }));
  fs.mkdirSync(dist + '/pictures');
  fs.writeFileSync(dist + '/pictures/aveline.png', 'fixture');
  const origin = 'https://artifact.invalid';
  const picture = base + 'pictures/aveline.png';
  const failed = (url, type = 'image', errorText = 'net::ERR_ABORTED') => requestFailure({
    url: () => url, resourceType: () => type, failure: () => ({ errorText }),
  }, { dist, origin, base });

  assert.equal(failed(origin + picture), undefined);
  for (const url of [origin + base + 'pictures/missing.png', origin + base + 'pictures',
    'https://outside.invalid' + picture]) {
    assert.equal(failed(url), 'net::ERR_ABORTED ' + url);
  }
  if (base !== '/') assert.ok(failed(origin + '/else/pictures/aveline.png'));
  assert.ok(failed(origin + picture, 'script'));
  assert.equal(failed(origin + picture, 'image', 'net::ERR_FAILED'), 'net::ERR_FAILED ' + origin + picture);
});
