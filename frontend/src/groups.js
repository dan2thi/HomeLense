import { addDays } from './calendar.js'

export const defaults = [
  'Exterior', 'Lawn', 'Interior', 'HVAC & Climate', 'Plumbing', 'Electrical',
  'Safety', 'Appliances', 'Structural', 'Laundry room', 'Pest Control',
]

const key = s => s.trim().toLowerCase()
// Empty overrides suppress deleted slots. Keep original keys for the remaining icons.
function builtIns(data) {
  const slots = new Map()
  if (!data.home.vehicle) {
    for (const original of defaults) {
      const display = data.home.groupNames?.[original] ?? original
      if (display) slots.set(display, original)
    }
  }
  return slots
}
export function groupNames(data) {
  const names = new Map()
  for (const name of [...builtIns(data).keys(), ...data.appliances.map(a => a.groupName),
    ...data.tasks.filter(t => !t.applianceId).map(t => t.groupName)]) {
    if (!names.has(key(name))) names.set(key(name), name.trim())
  }
  return [...names.values()]
}

export function buildGroups(data) {
  const slots = builtIns(data)
  const groups = new Map(groupNames(data).map(name => [key(name), {
    name, builtIn: slots.get(name), devices: [], standalone: [], tasks: [],
  }]))
  for (const { id, groupName } of data.groupIcons ?? []) {
    const group = groups.get(key(groupName))
    if (group && !group.builtIn) {
      group.iconUrl = `api/home/group/icon/${id}?houseId=${data.home.id}&rev=${data.home.revision}`
    }
  }
  const links = new Map()
  for (const device of data.appliances) {
    const group = groups.get(key(device.groupName))
    const deviceTasks = { device, tasks: [] }
    group.devices.push(deviceTasks)
    links.set(device.id, { group, deviceTasks })
  }
  for (const task of data.tasks) {
    const link = links.get(task.applianceId)
    const group = link?.group ?? groups.get(key(task.groupName))
    if (!group) continue
    group.tasks.push(task)
    if (link) link.deviceTasks.tasks.push(task)
    else group.standalone.push(task)
  }
  return [...groups.values()]
}

export const completed = t => t.archived && t.unitName === 'once' && !!t.lastDone
export const visibleTask = t => !t.archived || completed(t)
export function status(t, today) {
  if (completed(t)) return 'Completed'
  if (t.due < today) return 'Overdue'
  return t.due <= addDays(today, 21) ? 'Upcoming' : 'Completed'
}
