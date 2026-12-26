import test from 'node:test'
import assert from 'node:assert/strict'
import { snoozeDate } from '../src/calendar.js'

test('snooze starts from the home date for overdue tasks and the selected due date otherwise', () => {
  const today = '2026-12-25'
  assert.equal(snoozeDate('2026-12-15', today, 'days', 1), '2026-12-26')
  assert.equal(snoozeDate(today, today, 'days', 3), '2026-12-28')
  assert.equal(snoozeDate('2026-12-30', today, 'days', 5), '2027-01-04')
  for (const weeks of [1, 2, 3]) {
    assert.equal(snoozeDate('2027-03-01', today, 'weeks', weeks),
      '2027-03-' + String(1 + weeks * 7).padStart(2, '0'))
  }
})

test('snooze clamps calendar months, respects seasonal windows and stops at the date limit', () => {
  const today = '2027-01-01'
  assert.equal(snoozeDate('2028-01-31', today, 'months', 1), '2028-02-29')
  assert.equal(snoozeDate('2027-01-31', today, 'months', 3), '2027-04-30')
  assert.equal(snoozeDate('2027-08-31', today, 'months', 6), '2028-02-29')
  assert.equal(snoozeDate('2027-08-31', today, 'days', 1, 224), '2028-06-01')
  assert.equal(snoozeDate('2500-12-31', today, 'days', 1), null)
})
