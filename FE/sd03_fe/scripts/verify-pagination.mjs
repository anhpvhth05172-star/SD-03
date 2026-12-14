import assert from 'node:assert/strict'
import { buildCompactPages } from '../src/utils/pagination.js'

assert.deepEqual(buildCompactPages(0, 0), [])
assert.deepEqual(buildCompactPages(1, 0), [0])
assert.deepEqual(buildCompactPages(3, 1), [0, 1, 2])
assert.deepEqual(buildCompactPages(4, 2), [0, 1, 2, 3])

assert.deepEqual(buildCompactPages(7, 0), [0, 1, null, 6])
assert.deepEqual(buildCompactPages(7, 1), [0, 1, null, 6])
assert.deepEqual(buildCompactPages(7, 2), [0, null, 2, null, 6])
assert.deepEqual(buildCompactPages(7, 3), [0, null, 3, null, 6])
assert.deepEqual(buildCompactPages(7, 4), [0, null, 4, null, 6])
assert.deepEqual(buildCompactPages(7, 5), [0, null, 5, 6])
assert.deepEqual(buildCompactPages(7, 6), [0, null, 5, 6])

console.log('verify-pagination: ALL PASS (11 assertions)')
