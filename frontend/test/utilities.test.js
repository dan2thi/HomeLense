import test from 'node:test'
import assert from 'node:assert/strict'
import {billsForYear,availableYears,chartUsage,dailyUsage} from '../src/utilities.js'
test('utility periods remain separate and are assigned by end year',()=>{
  const bills=[
    {id:1,kind:'GAS',periodStart:'2025-12-12',periodEnd:'2026-01-10',usage:12,unit:'m3'},
    {id:2,kind:'WATER',periodStart:'2026-01-01',periodEnd:'2026-02-01',usage:1000,unit:'ft3'},
    {id:3,kind:'WATER',periodStart:'2025-10-01',periodEnd:'2025-11-01',usage:1,unit:'m3'},
    {id:4,kind:'WATER',periodStart:'2026-02-02',periodEnd:'2026-02-28',usage:2,unit:'m3'}
  ]
  assert.deepEqual(billsForYear(bills,'WATER',2026).map(b=>b.id),[2,4])
  assert.deepEqual(availableYears(bills,2026),[2026,2025])
  assert.ok(Math.abs(chartUsage(bills[1])-28.316846592)<0.000001)
  assert.equal(chartUsage(bills[3]),2)
  assert.equal(chartUsage(bills[0]),12)
})

test('daily usage uses elapsed days for each bill across clock changes, leap days and year boundaries', () => {
  assert.deepEqual(dailyUsage({kind:'ELECTRICITY', usage:488, periodStart:'2026-02-09', periodEnd:'2026-03-13'}),
    {days:32, average:15.25})
  assert.deepEqual(dailyUsage({kind:'GAS', usage:87, periodStart:'2024-02-01', periodEnd:'2024-03-01'}),
    {days:29, average:3})
  assert.deepEqual(dailyUsage({kind:'GAS', usage:0, periodStart:'2025-12-31', periodEnd:'2026-01-01'}),
    {days:1, average:0})
})

test('daily water usage converts cubic feet to cubic metres before rounding', () => {
  const bill = {kind:'WATER', periodStart:'2026-01-01', periodEnd:'2026-02-01'}
  assert.ok(Math.abs(dailyUsage({...bill, usage:1000, unit:'ft3'}).average - 28.316846592 / 31) < 1e-12)
  assert.equal(dailyUsage({...bill, usage:15.5, unit:'m3'}).average, 0.5)
})
