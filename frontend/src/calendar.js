const date = (s) => new Date(s + 'T12:00:00Z'),
  iso = (d) => d.toISOString().slice(0, 10)
const fmt = (s, opt = { month: 'short', day: 'numeric', year: 'numeric' }) =>
  s ? date(s).toLocaleDateString('en-CA', { ...opt, timeZone: 'UTC' }) : '—'
const addDays = (s, n) => iso(new Date(+date(s) + n * 86400000))
const nextMonth = (s, n) => {
  let d = date(s.slice(0, 7) + '-01')
  d.setUTCMonth(d.getUTCMonth() + n)
  return iso(d).slice(0, 7)
}
const money = (c) => Number(c).toLocaleString('en-CA', { style: 'currency', currency: 'CAD' })
export const monthLabels = 'Jan Feb Mar Apr May Jun Jul Aug Sep Oct Nov Dec'.split(' ')
export const inSeason = (s, mask) => !mask || !!(mask & (1 << (Number(s.slice(5, 7)) - 1)))
export function rollForward(s, mask) {
  if (inSeason(s, mask)) return s
  for (let offset = 1; offset < 12; offset++) {
    const candidate = advance(s, 'months', offset)
    if (inSeason(candidate, mask)) return candidate
  }
  throw Error('Invalid seasonal window')
}
const repeat = (t) =>
  t.unitName === 'once'
    ? 'One time'
    : `Every ${t.intervalCount} ${t.intervalCount === 1 ? t.unitName.slice(0, -1) : t.unitName}`
function localDate() {
  const d = new Date()
  return [
    d.getFullYear(),
    String(d.getMonth() + 1).padStart(2, '0'),
    String(d.getDate()).padStart(2, '0'),
  ].join('-')
}
function newHouse() {
  return {
    home: {
      id: null,
      configured: false,
      name: '',
      zone: 'America/Regina',
      revision: 0,
    },
    today: localDate(),
    tasks: [],
    entries: [],
    records: [],
    appliances: [],
  }
}
function overview(h) {
  const active = h.tasks.filter((t) => !t.archived)
  const late = active.filter((t) => t.due < h.today).length
  const soon = active.filter((t) => t.due >= h.today && t.due <= addDays(h.today, 7)).length
  return { late, soon, care: active.length ? Math.round(100 * (1 - late / active.length)) : null }
}
function totalStats(homes) {
  const rows = homes.map(overview),
    scores = rows.filter((x) => x.care != null)
  return {
    late: rows.reduce((n, x) => n + x.late, 0),
    soon: rows.reduce((n, x) => n + x.soon, 0),
    care: scores.length ? Math.round(scores.reduce((n, x) => n + x.care, 0) / scores.length) : null,
  }
}
function advance(s, unit, n) {
  if (unit === 'days' || unit === 'weeks') return addDays(s, n * (unit === 'weeks' ? 7 : 1))
  const m = nextMonth(s, n * (unit === 'years' ? 12 : 1))
  const last = addDays(nextMonth(m, 1) + '-01', -1).slice(-2)
  return m + '-' + (s.slice(-2) > last ? last : s.slice(-2))
}
export function snoozeDate(due, today, unit, amount, mask) {
  const next = rollForward(advance(due < today ? today : due, unit, amount), mask)
  return next <= '2500-12-31' ? next : null
}
function forecast(tasks, year, today) {
  const out = [],
    start = year + '-01-01',
    end = year + '-12-31'
  for (const t of tasks) {
    if (t.due >= start && t.due <= end) out.push(t)
    if (t.unitName === 'once' || t.due > end || t.intervalCount < 1) continue
    let due = t.due
    if (due < today) {
      if (t.timing === 'floating') due = advance(today, t.unitName, t.intervalCount)
      else {
        let n = 1
        if (['days', 'weeks'].includes(t.unitName))
          n =
            Math.floor(
              (date(today) - date(due)) /
                (86400000 * t.intervalCount * (t.unitName === 'weeks' ? 7 : 1))
            ) + 1
        else
          n = Math.max(
            1,
            Math.floor(
              ((date(today).getUTCFullYear() - date(due).getUTCFullYear()) * 12 +
                date(today).getUTCMonth() -
                date(due).getUTCMonth()) /
                ((t.unitName === 'years' ? 12 : 1) * t.intervalCount)
            )
          )
        do {
          due = advance(t.due, t.unitName, n++ * t.intervalCount)
        } while (due <= today)
      }
    } else due = advance(due, t.unitName, t.intervalCount)
    due = rollForward(due, t.seasonMask)
    if (!t.seasonMask && due < start && ['days', 'weeks'].includes(t.unitName)) {
      const step = t.intervalCount * (t.unitName === 'weeks' ? 7 : 1)
      due = addDays(due, Math.ceil((date(start) - date(due)) / (86400000 * step)) * step)
    }
    while (due <= end) {
      if (due >= start) out.push({ ...t, due, projection: true })
      due = rollForward(advance(due, t.unitName, t.intervalCount), t.seasonMask)
    }
  }
  return out.sort((a, b) => a.due.localeCompare(b.due))
}
function download(name, mime, text) {
  let url = URL.createObjectURL(new Blob([text], { type: mime })),
    a = document.createElement('a')
  a.href = url
  a.download = name
  a.click()
  setTimeout(() => URL.revokeObjectURL(url), 30000)
}
function reminders(data) {
  let lines = ['BEGIN:VCALENDAR', 'VERSION:2.0', 'PRODID:-//HomeLense//Home plan//EN']
  for (const t of data.tasks.filter((t) => !t.archived)) {
    const title = t.title
      .replaceAll('\\', '\\\\')
      .replace(/[\r\n]/g, ' ')
      .replace(/([,;])/g, '\\$1')
    lines.push(
      'BEGIN:VEVENT',
      'UID:homelense-' + t.id + '@homelense.local',
      'DTSTAMP:' + new Date().toISOString().replace(/[-:]/g, '').slice(0, 15) + 'Z',
      'DTSTART;VALUE=DATE:' + t.due.replaceAll('-', ''),
      'SUMMARY:' + title,
      'BEGIN:VALARM',
      'TRIGGER:-PT15H',
      'ACTION:DISPLAY',
      'DESCRIPTION:' + title,
      'END:VALARM',
      'END:VEVENT'
    )
  }
  download('homelense-dates.ics', 'text/calendar', lines.concat('END:VCALENDAR', '').join('\r\n'))
}

export {
  fmt,
  addDays,
  nextMonth,
  money,
  repeat,
  newHouse,
  overview,
  totalStats,
  forecast,
  reminders,
}
