#!/usr/bin/env node

import { readFileSync } from 'node:fs';

const endpoint = required('GOLDSKY_SUBGRAPH_URL');
const query = readFileSync(process.env.GOLDSKY_POOL_ACTIVITY_QUERY_FILE || 'infra/goldsky/pool-activity-subgraph/query.graphql', 'utf8');
const poolId = required('GOLDSKY_POOL_ID');
const windowName = process.env.GOLDSKY_POOL_ACTIVITY_WINDOW || '24h';
const windowHours = windowName === '24h' ? 24 : windowName === '7d' ? 168 : invalidWindow(windowName);
const endTime = Math.floor(Date.now() / 3600000) * 3600;
const startTime = endTime - windowHours * 3600;

const response = await fetch(endpoint, {
  method: 'POST',
  headers: {
    'content-type': 'application/json',
    ...(process.env.GOLDSKY_SUBGRAPH_API_KEY
      ? { authorization: `Bearer ${process.env.GOLDSKY_SUBGRAPH_API_KEY}` }
      : {})
  },
  body: JSON.stringify({
    query,
    variables: { poolIds: [poolId], startTime, endTime, first: 1000, skip: 0 }
  })
});

if (!response.ok) {
  throw new Error(`Goldsky HTTP ${response.status}`);
}

const document = await response.json();
if (Array.isArray(document.errors) && document.errors.length > 0) {
  throw new Error('Goldsky GraphQL response contains errors');
}
const data = document.data;
if (!data || !Array.isArray(data.swaps) || !data._meta || !data._meta.block) {
  throw new Error('Goldsky response does not match the PoolActivityProvider contract');
}

const blockNumber = requiredNonNegativeInteger(data._meta.block.number, 'meta.block.number');
const blockTimestamp = nullableNonNegativeInteger(data._meta.block.timestamp, 'meta.block.timestamp');
const swapTimestamps = data.swaps.map((swap) => requiredNonNegativeInteger(swap.timestamp, 'swap.timestamp'));
const latestSwapTimestamp = swapTimestamps.length === 0 ? null : Math.max(...swapTimestamps);
const freshnessTimestamp = blockTimestamp ?? latestSwapTimestamp;
const freshnessBasis = blockTimestamp === null ? 'LATEST_SWAP' : 'INDEXED_BLOCK';
const freshnessStatus = freshnessTimestamp === null
  ? 'UNPROVEN'
  : freshnessTimestamp < endTime - 2 * 3600
    ? 'STALE'
    : freshnessTimestamp < endTime
      ? 'PARTIAL_WINDOW' : 'CURRENT';

const result = {
  endpoint,
  window: windowName,
  startTime: new Date(startTime * 1000).toISOString(),
  endTime: new Date(endTime * 1000).toISOString(),
  swapCount: data.swaps.length,
  indexedBlock: blockNumber,
  freshnessAt: freshnessTimestamp === null ? null : new Date(freshnessTimestamp * 1000).toISOString(),
  freshnessBasis,
  freshnessStatus
};
console.log(JSON.stringify(result, null, 2));
if (freshnessStatus === 'UNPROVEN') {
  process.exitCode = 2;
}

function required(name) {
  const value = process.env[name];
  if (!value || value.trim() === '') {
    throw new Error(`${name} must be configured`);
  }
  return value.trim();
}

function requiredNonNegativeInteger(value, name) {
  if (!Number.isInteger(value) || value < 0) {
    throw new Error(`${name} must be a non-negative integer`);
  }
  return value;
}

function nullableNonNegativeInteger(value, name) {
  if (value === null || value === undefined) {
    return null;
  }
  return requiredNonNegativeInteger(value, name);
}

function invalidWindow(value) {
  throw new Error(`GOLDSKY_POOL_ACTIVITY_WINDOW must be 24h or 7d, got ${value}`);
}
