#!/usr/bin/env node
// Compares two JSON snapshots of a JCR subtree (the shape AEM returns for
// <path>.infinity.json) and fails when anything changed outside the
// properties the change request named.
//
//   node tools/jcr-diff.mjs --before before.json --after after.json \
//        --allow "/jcr:content/root/container/safetyinfo@body"
//
// Exit codes: 0 only allowed changes (or none), 1 unexpected changes, 2 bad usage.

import { readFileSync } from 'node:fs';
import { pathToFileURL } from 'node:url';

// Properties AEM rewrites on every save; a change to them is never a content change.
export const VOLATILE = new Set([
  'jcr:lastModified',
  'jcr:lastModifiedBy',
  'cq:lastModified',
  'cq:lastModifiedBy',
  'cq:lastRolledout',
  'cq:lastRolledoutBy',
]);

const isNode = (value) => value !== null && typeof value === 'object' && !Array.isArray(value);

/** Flattens a snapshot into a Map of "node path@property" -> JSON text, plus the set of node paths. */
export function flatten(tree, root = '') {
  const properties = new Map();
  const nodes = new Set();
  const walk = (node, path) => {
    nodes.add(path || '/');
    for (const [key, value] of Object.entries(node)) {
      if (isNode(value)) {
        walk(value, `${path}/${key}`);
      } else if (!VOLATILE.has(key)) {
        properties.set(`${path || '/'}@${key}`, JSON.stringify(value));
      }
    }
  };
  walk(tree, root);
  return { properties, nodes };
}

/** Returns a sorted list of { kind, path, property, before, after }. */
export function diff(beforeTree, afterTree) {
  const before = flatten(beforeTree);
  const after = flatten(afterTree);
  const changes = [];

  for (const node of after.nodes) {
    if (!before.nodes.has(node)) changes.push({ kind: 'node-added', path: node, property: '(node)' });
  }
  for (const node of before.nodes) {
    if (!after.nodes.has(node)) changes.push({ kind: 'node-removed', path: node, property: '(node)' });
  }

  const split = (key) => {
    const at = key.lastIndexOf('@');
    return { path: key.slice(0, at), property: key.slice(at + 1) };
  };
  for (const [key, value] of after.properties) {
    const { path, property } = split(key);
    if (!before.nodes.has(path)) continue; // reported once as node-added
    if (!before.properties.has(key)) {
      changes.push({ kind: 'property-added', path, property, after: value });
    } else if (before.properties.get(key) !== value) {
      changes.push({ kind: 'property-changed', path, property, before: before.properties.get(key), after: value });
    }
  }
  for (const [key, value] of before.properties) {
    const { path, property } = split(key);
    if (!after.nodes.has(path)) continue; // reported once as node-removed
    if (!after.properties.has(key)) changes.push({ kind: 'property-removed', path, property, before: value });
  }

  return changes.sort((a, b) => `${a.path}@${a.property}`.localeCompare(`${b.path}@${b.property}`));
}

/**
 * An allow entry is "<node path>@<property>"; the property may be "*" (any property on
 * that node) or "(node)" (the node itself being added or removed).
 */
export function isAllowed(change, allow) {
  return allow.some((entry) => {
    const at = entry.lastIndexOf('@');
    if (at < 1) return false;
    const path = entry.slice(0, at);
    const property = entry.slice(at + 1);
    if (path !== change.path) return false;
    return property === '*' ? change.property !== '(node)' : property === change.property;
  });
}

export function check(beforeTree, afterTree, allow = []) {
  const changes = diff(beforeTree, afterTree);
  return {
    changes,
    unexpected: changes.filter((change) => !isAllowed(change, allow)),
  };
}

function parseArgs(argv) {
  const args = { allow: [] };
  for (let i = 0; i < argv.length; i += 1) {
    const flag = argv[i];
    const value = argv[i + 1];
    if (!['--before', '--after', '--allow'].includes(flag) || value === undefined) return null;
    if (flag === '--allow') args.allow.push(value);
    else args[flag.slice(2)] = value;
    i += 1;
  }
  return args.before && args.after ? args : null;
}

function describe(change) {
  const where = `${change.path}@${change.property}`;
  if (change.kind === 'property-changed') return `~ ${where}  ${change.before} -> ${change.after}`;
  if (change.kind === 'property-added') return `+ ${where}  ${change.after}`;
  if (change.kind === 'property-removed') return `- ${where}  ${change.before}`;
  return `${change.kind === 'node-added' ? '+' : '-'} ${change.path}  (node)`;
}

function main() {
  const args = parseArgs(process.argv.slice(2));
  if (!args) {
    console.error('usage: jcr-diff.mjs --before <file> --after <file> [--allow "<node path>@<property>"]...');
    return 2;
  }
  const { changes, unexpected } = check(
    JSON.parse(readFileSync(args.before, 'utf8')),
    JSON.parse(readFileSync(args.after, 'utf8')),
    args.allow,
  );
  const allowedCount = changes.length - unexpected.length;
  for (const change of changes) {
    console.log(`${unexpected.includes(change) ? 'UNEXPECTED' : 'allowed   '} ${describe(change)}`);
  }
  console.log(`${changes.length} change(s): ${allowedCount} allowed, ${unexpected.length} unexpected`);
  return unexpected.length === 0 ? 0 : 1;
}

if (import.meta.url === pathToFileURL(process.argv[1] ?? '').href) {
  process.exitCode = main();
}
