import test from 'node:test'
import assert from 'node:assert/strict'
import { vehicleSettings } from '../src/property.js'
import { totalStats } from '../src/calendar.js'

test('vehicle edits preserve the details and distinguish automatic names from nicknames', () => {
  const attributes = { make: 'Example', model: 'One', year: '2025', color: 'White', licensePlate: 'TEST 42' }
  const home = { name: '2025 Example One', attributes, zone: 'America/Regina', details: 'Winter tires' }
  assert.deepEqual(vehicleSettings(home), { ...attributes, zone: home.zone, details: home.details, nickname: '' })
  assert.equal(vehicleSettings({ ...home, name: 'Daily' }).nickname, 'Daily')
})

test('dashboard work and care totals include active vehicle tasks', () => {
  const today = '2026-10-01'
  const home = { home: {}, today, tasks: [{ due: today }] }
  const vehicle = { home: { vehicle: true }, today, tasks: [{ due: '2026-09-26' }, { due: today, archived: true }] }
  assert.deepEqual(totalStats([home, vehicle]), { late: 1, soon: 1, care: 50 })
})
