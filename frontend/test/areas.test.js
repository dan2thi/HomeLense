import test from 'node:test'
import assert from 'node:assert/strict'
import { groupAreas, status, visibleTask } from '../src/areas.js'

test('area grouping retains active, completed and archived maintenance tasks', () => {
  const data = {
    home: {}, appliances: [{ id: 3, area: 'Interior' }],
    tasks: [
      { id: 1, area: 'Interior', due: '2026-12-20' },
      { id: 2, area: 'Interior', archived: true, due: '2026-12-28', unitName: 'months', applianceId: 3 },
      { id: 3, area: 'Interior', archived: true, unitName: 'once', lastDone: '2026-12-20' }
    ]
  }
  const area = groupAreas(data).find(a => a.name === 'Interior')
  assert.deepEqual(area.tasks.map(t => status(t, '2026-12-21')), ['Overdue', 'Upcoming', 'Completed'])
  assert.deepEqual(area.tasks.filter(visibleTask).map(t => t.id), [1, 3])
  assert.equal(area.devices[0].tasks[0].id, 2)
})

test('area badges include today and day 21 in Upcoming across a year boundary', () => {
  const today = '2026-12-22'
  const dates = ['2026-12-21', today, '2027-01-12', '2027-01-13']
  assert.deepEqual(dates.map(due => status({ due }, today)),
    ['Overdue', 'Upcoming', 'Upcoming', 'Completed'])
})
