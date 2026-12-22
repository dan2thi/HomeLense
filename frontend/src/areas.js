import { addDays } from './calendar.js'

export const defaults = [
  'Exterior', 'Lawn', 'Interior', 'HVAC & Climate', 'Plumbing', 'Electrical',
  'Safety', 'Appliances', 'Structural', 'Laundry room', 'Pest Control',
]

const key = s => s.trim().toLowerCase()
const builtIns = data => defaults.map(name => data.home.areaNames?.[name] ?? name)
export function areaNames(data) {
  const names = new Map()
  for (const name of [...builtIns(data), ...data.appliances.map(a => a.area),
    ...data.tasks.filter(t => !t.applianceId).map(t => t.area)]) {
    if (!names.has(key(name))) names.set(key(name), name.trim())
  }
  return [...names.values()]
}

export function groupAreas(data) {
  const slots = builtIns(data)
  const areas = new Map(areaNames(data).map(name => [key(name), {
    name, icon: defaults[slots.indexOf(name)], devices: [], standalone: [], tasks: [],
  }]))
  const links = new Map()
  for (const device of data.appliances) {
    const area = areas.get(key(device.area))
    const group = { device, tasks: [] }
    area.devices.push(group)
    links.set(device.id, { area, group })
  }
  for (const task of data.tasks) {
    const link = links.get(task.applianceId)
    const area = link?.area ?? areas.get(key(task.area))
    if (!area) continue
    area.tasks.push(task)
    if (link) link.group.tasks.push(task)
    else area.standalone.push(task)
  }
  return [...areas.values()]
}

export const completed = t => t.archived && t.unitName === 'once' && !!t.lastDone
export const visibleTask = t => !t.archived || completed(t)
export function status(t, today) {
  if (completed(t)) return 'Completed'
  if (t.due < today) return 'Overdue'
  return t.due <= addDays(today, 21) ? 'Upcoming' : 'Completed'
}
