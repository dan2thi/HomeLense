import { fmt, forecast, overview, money, nextMonth, reminders } from './calendar'

function Stat({ label, value, hint, late }) {
  return (
    <div className={late ? 'stat late' : 'stat'}>
      {label}
      <b>{value}</b>
      <small>{hint}</small>
    </div>
  )
}
export default function Plan({ data, month, setMonth, taskRow, historyRow }) {
  const active = data.tasks.filter((t) => !t.archived)
  const late = active.filter((t) => t.due < data.today)
  const { soon, care } = overview(data)
  const current = data.today.slice(0, 7),
    now = month === current
  const year = month.slice(0, 4)
  const schedule = forecast(active, year, data.today)
  const jobs = schedule.filter((t) => t.due.startsWith(month) && (!now || t.due >= data.today))
  const logged = data.entries.filter((e) => e.done.startsWith(month))
  const label = fmt(month + '-01', { month: 'long', year: 'numeric' })
  const total = (field) => jobs.reduce((v, t) => v + (t[field] || 0), 0)
  return (
    <>
      <section className="hero">
        <Stat label="Overdue" value={late.length} hint="Before today" late />
        <Stat label="Due soon" value={soon} hint="Next seven days" />
        <Stat label="On track" value={care == null ? '–' : care + '%'} hint="Active jobs on time" />
        <Stat label="Completed" value={logged.length} hint={label} />
      </section>
      <div className="line">
        <h2>{label}</h2>
        <div className="actions">
          <button disabled={month === '1900-01'} onClick={() => setMonth(nextMonth(month, -1))}>
            ‹ Previous
          </button>
          <button onClick={() => setMonth(current)}>Today</button>
          <button disabled={month === '2500-12'} onClick={() => setMonth(nextMonth(month, 1))}>
            Next ›
          </button>
        </div>
      </div>
      <div className="year">
        {Array.from({ length: 12 }, (_, i) => {
          const m = year + '-' + String(i + 1).padStart(2, '0')
          return (
            <button key={m} className={m === month ? 'active' : ''} onClick={() => setMonth(m)}>
              {fmt(m + '-01', { month: 'short' })}
              <small>{schedule.filter((t) => t.due.startsWith(m)).length}</small>
            </button>
          )
        })}
      </div>
      <p>
        Projected repeats assume you complete each job on time and catch up on overdue work today.
        Logging work updates this forecast.
      </p>
      {jobs.some((t) => t.budget != null || t.estimate != null) && (
        <p className="hint">
          Scheduled work · {money(total('budget'))} budgeted · {total('estimate')} min estimated
        </p>
      )}
      {now && late.length > 0 && (
        <>
          <h3 className="sub late">Overdue · {late.length}</h3>
          <div className="box">{late.map(taskRow)}</div>
        </>
      )}
      <h3 className="sub">
        {now ? 'Remaining this month' : 'Scheduled'} · {jobs.length}
      </h3>
      <div className="box">
        {jobs.length ? (
          jobs.map(taskRow)
        ) : (
          <p className="empty">No outstanding tasks scheduled for this month.</p>
        )}
      </div>
      <div className="line">
        <h3>Completed this month · {logged.length}</h3>
      </div>
      <div className="box">
        {logged.length ? (
          logged.map(historyRow)
        ) : (
          <p className="empty">Completed work will appear here.</p>
        )}
      </div>
      <div className="actions space">
        <button onClick={() => reminders(data)}>Export reminders (.ics)</button>
      </div>
    </>
  )
}
