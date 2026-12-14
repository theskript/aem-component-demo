import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';
import { test } from 'node:test';
import { spawnSync } from 'node:child_process';
import { fileURLToPath } from 'node:url';

import { check, diff, flatten, isAllowed } from './jcr-diff.mjs';

const fixture = (name) => JSON.parse(readFileSync(new URL(`./fixtures/${name}`, import.meta.url), 'utf8'));
const cli = fileURLToPath(new URL('./jcr-diff.mjs', import.meta.url));
const run = (...args) => spawnSync(process.execPath, [cli, ...args], { encoding: 'utf8' });
const file = (name) => fileURLToPath(new URL(`./fixtures/${name}`, import.meta.url));

const BODY = '/root/safetyinfo@body';

test('flatten skips the properties AEM rewrites on every save', () => {
  const { properties } = flatten(fixture('before.json'));
  assert.equal(properties.has('/@cq:lastModified'), false);
  assert.equal(properties.has('/@cq:lastModifiedBy'), false);
  assert.equal(properties.get(BODY).startsWith('"<p>Do not use'), true);
});

test('identical snapshots have no changes, even when only the save stamp moved', () => {
  const before = fixture('before.json');
  const touched = structuredClone(before);
  touched['cq:lastModified'] = 'later';
  touched['cq:lastModifiedBy'] = 'someone else';
  assert.deepEqual(diff(before, touched), []);
});

test('the requested edit is a single changed property', () => {
  const changes = diff(fixture('before.json'), fixture('after-requested-edit.json'));
  assert.equal(changes.length, 1);
  assert.equal(changes[0].kind, 'property-changed');
  assert.equal(`${changes[0].path}@${changes[0].property}`, BODY);
});

test('a requested edit passes when it is the allowed property', () => {
  const result = check(fixture('before.json'), fixture('after-requested-edit.json'), [BODY]);
  assert.deepEqual(result.unexpected, []);
});

test('side effects are reported: changed, removed, added properties and an added node', () => {
  const changes = diff(fixture('before.json'), fixture('after-side-effects.json'));
  const summary = changes.map((c) => `${c.kind} ${c.path}@${c.property}`);
  assert.deepEqual(summary, [
    'property-changed /root/safetyinfo@body',
    'property-changed /root/safetyinfo@cq:tags',
    'property-removed /root/safetyinfo@reviewedOn',
    'node-added /root/teaser@(node)',
    'property-changed /root/title@type',
  ]);
});

test('only the named property is excused, not the rest of the node', () => {
  const { unexpected } = check(fixture('before.json'), fixture('after-side-effects.json'), [BODY]);
  assert.equal(unexpected.length, 4);
  assert.equal(unexpected.some((c) => c.property === 'body'), false);
});

test('a wildcard allows any property on that node but not the node being added', () => {
  const added = { kind: 'node-added', path: '/root/teaser', property: '(node)' };
  const edited = { kind: 'property-changed', path: '/root/teaser', property: 'jcr:title' };
  assert.equal(isAllowed(edited, ['/root/teaser@*']), true);
  assert.equal(isAllowed(added, ['/root/teaser@*']), false);
  assert.equal(isAllowed(added, ['/root/teaser@(node)']), true);
});

test('a property with the same name on another node is not allowed', () => {
  const change = { kind: 'property-changed', path: '/root/title', property: 'body' };
  assert.equal(isAllowed(change, [BODY]), false);
});

test('a removed node is reported once, not once per property', () => {
  const before = fixture('before.json');
  const after = structuredClone(before);
  delete after.root.safetyinfo;
  const changes = diff(before, after);
  assert.deepEqual(changes.map((c) => c.kind), ['node-removed']);
});

test('cli exits 0 for the requested edit and 1 for the side effects', () => {
  const ok = run('--before', file('before.json'), '--after', file('after-requested-edit.json'), '--allow', BODY);
  assert.equal(ok.status, 0);
  assert.match(ok.stdout, /1 change\(s\): 1 allowed, 0 unexpected/);

  const bad = run('--before', file('before.json'), '--after', file('after-side-effects.json'), '--allow', BODY);
  assert.equal(bad.status, 1);
  assert.match(bad.stdout, /UNEXPECTED .*\/root\/title@type/);
});

test('cli exits 2 without both snapshots', () => {
  assert.equal(run('--before', file('before.json')).status, 2);
});
