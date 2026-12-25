import test from 'node:test'
import assert from 'node:assert/strict'
import { buildGroups, groupNames, status, visibleTask } from '../src/groups.js'

test('deleted defaults stay out of suggestions without shifting icons or reserving names', () => {
  const data = { home: { groupNames: { Exterior: '', Lawn: 'Garden' } }, tasks: [], appliances: [] }
  assert.equal(groupNames(data).includes('Exterior'), false)
  assert.equal(groupNames(data).includes(''), false)
  assert.equal(buildGroups(data)[0].builtIn, 'Lawn')
  assert.equal(buildGroups(data)[0].name, 'Garden')
  data.tasks.push({ id: 1, groupName: 'Exterior' })
  assert.equal(buildGroups(data).find(g => g.name === 'Exterior').builtIn, undefined)
  data.tasks = []
  assert.equal(buildGroups(data).some(g => g.name === 'Exterior'), false)
})

test('vehicle groups and suggestions come entirely from their tasks', () => {
  const data = { home: { vehicle: true }, tasks: [], appliances: [] }
  assert.deepEqual(groupNames(data), [])
  assert.deepEqual(buildGroups(data), [])
  data.tasks.push({ id: 1, groupName: 'Tires' }, { id: 2, groupName: 'tires' }, { id: 3, groupName: 'Safety' })
  assert.deepEqual(groupNames(data), ['Tires', 'Safety'])
  const groups = buildGroups(data)
  assert.equal(groups[0].standalone.length, 2)
  assert.equal(groups[1].builtIn, undefined)
  data.tasks[2].groupName = 'Tires'
  assert.deepEqual(groupNames(data), ['Tires'])
})

test('grouping retains active, completed and archived maintenance tasks', () => {
  const data = {
    home: {}, appliances: [{ id: 3, groupName: 'Interior' }],
    tasks: [
      { id: 1, groupName: 'Interior', due: '2026-12-20' },
      { id: 2, groupName: 'Interior', archived: true, due: '2026-12-28', unitName: 'months', applianceId: 3 },
      { id: 3, groupName: 'Interior', archived: true, unitName: 'once', lastDone: '2026-12-20' }
    ]
  }
  const group = buildGroups(data).find(a => a.name === 'Interior')
  assert.deepEqual(group.tasks.map(t => status(t, '2026-12-21')), ['Overdue', 'Upcoming', 'Completed'])
  assert.deepEqual(group.tasks.filter(visibleTask).map(t => t.id), [1, 3])
  assert.equal(group.devices[0].tasks[0].id, 2)
})

test('built-in slots keep their icons and custom icons follow the group, including linked tasks', () => {
  const data = {
    home: { id: 2, revision: 7, groupNames: { Exterior: 'Garden' } },
    appliances: [{ id: 3, groupName: 'Workshop' }],
    tasks: [
      { id: 1, groupName: 'Exterior' },
      { id: 2, groupName: 'Interior', applianceId: 3 },
      { id: 3, groupName: 'workshop' },
    ],
    groupIcons: [{ id: 9, groupName: 'WORKSHOP' }, { id: 10, groupName: 'Garden' }],
  }
  const groups = buildGroups(data)
  assert.equal(groups.length, 13)
  const garden = groups.find(g => g.name === 'Garden')
  assert.equal(garden.builtIn, 'Exterior')
  assert.equal(garden.iconUrl, undefined)
  const custom = groups.find(g => g.name === 'Exterior')
  assert.equal(custom.builtIn, undefined)
  assert.equal(custom.iconUrl, undefined)
  const workshop = groups.find(g => g.name === 'Workshop')
  assert.equal(workshop.iconUrl, 'api/home/group/icon/9?houseId=2&rev=7')
  assert.deepEqual(workshop.tasks.map(t => t.id), [2, 3])
  assert.equal(workshop.devices[0].tasks[0].id, 2)
})

test('group badges include today and day 21 in Upcoming across a year boundary', () => {
  const today = '2026-12-22'
  const dates = ['2026-12-21', today, '2027-01-12', '2027-01-13']
  assert.deepEqual(dates.map(due => status({ due }, today)),
    ['Overdue', 'Upcoming', 'Upcoming', 'Completed'])
})
