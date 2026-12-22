import { useState } from 'react'
import { fmt, money, repeat } from './calendar'
import { recordTypes } from './Editor'
import Plan from './Plan'

function TaskRow({ task: t, data, edit, appliance }) {
  const late = t.due < data.today && !t.archived
  const meta = [
    t.approach,
    t.budget == null ? '' : money(t.budget) + ' planned',
    t.estimate == null ? '' : t.estimate + ' min',
  ]
    .filter(Boolean)
    .join(' · ')
  return (
    <div className="row">
      <div className="date">
        {fmt(t.due, { month: 'short' })}
        <b>{t.due.slice(-2)}</b>
        <small>{t.due.slice(0, 4)}</small>
      </div>
      <div className="grow">
        <small>{[t.area, appliance(t.applianceId)].filter(Boolean).join(' · ')}</small>
        <button className="plain" onClick={() => edit('task', t)}>
          {t.title}
        </button>
        <small>
          {repeat(t)} · Last done {fmt(t.lastDone)}
        </small>
        <small>{meta}</small>
      </div>
      <div className="actions">
        {t.projection ? (
          <span className="badge">Projected</span>
        ) : t.archived ? (
          <button onClick={() => edit('task', t)}>Review</button>
        ) : (
          <>
            {late ? (
              <span className="badge late">Overdue</span>
            ) : (
              t.due === data.today && <span className="badge">Today</span>
            )}
            <button onClick={() => edit('complete', t)}>Log work</button>
          </>
        )}
      </div>
    </div>
  )
}

export function HistoryRow({ entry: e, data, edit, appliance, taskOnly = false, newest = false }) {
  const latest = data.tasks.find((t) => t.id === e.taskId)?.lastDone === e.done
  return (
    <div className="row">
      <div className="grow">
        {taskOnly && <div className="task-history-date">
          <span className="task-history-dot" aria-hidden="true" />
          <strong>{fmt(e.done)}</strong>
          {newest && <span className="hd-pill is-done">Latest</span>}
        </div>}
        <small>
          {[
            !taskOnly && fmt(e.done),
            e.area,
            appliance(e.applianceId),
            e.who,
            e.minutes == null ? '' : e.minutes + ' min',
          ]
            .filter(Boolean)
            .join(' · ')}
        </small>
        {!taskOnly && <strong>{e.title}</strong>}
        <p className="note">{e.notes}</p>
        {e.fileName && (
          <a href={'api/files/' + e.id + '?houseId=' + data.home.id} download>
            Download receipt or photo
          </a>
        )}
        {!!e.attachments?.length && (
          <div className="history-attachments">
            {e.attachments.map(file => (
              <a key={file.id} href={'api/files/' + e.id + '/' + file.id + '?houseId=' + data.home.id}
                download>{file.fileName}</a>
            ))}
          </div>
        )}
      </div>
      <b>{e.cost == null ? '' : money(e.cost)}</b>
      {latest && (
        <button className="plain" onClick={() => edit('undo', e)}>
          Undo
        </button>
      )}
    </div>
  )
}

function Device({ item: a, data, edit }) {
  const jobs = data.tasks.filter((t) => t.applianceId === a.id && !t.archived)
  const last = data.entries.find((e) => e.applianceId === a.id)
  return (
    <article className="tile">
      <div className="eyebrow">
        {a.area} {a.retired && '· Retired'}
      </div>
      <h3>{a.name}</h3>
      <p>
        Model · {a.model || '–'}
        <br />
        Serial · {a.serial || '–'}
        <br />
        Warranty ends · {fmt(a.warranty)}
        <br />
        Last service · {fmt(last?.done)}
      </p>
      <p className="note space">{a.notes}</p>
      <div className="actions">
        <button onClick={() => edit('appliance', a)}>Edit</button>
        <button onClick={() => edit('task', { area: a.area, applianceId: a.id })}>+ Task</button>
      </div>
      {jobs.map((t) => (
        <div key={t.id}>
          <button className="plain" onClick={() => edit('task', t)}>
            {t.title} · {fmt(t.due)}
          </button>
        </div>
      ))}
    </article>
  )
}

function Bills({ items }) {
  const totals = new Map()
  for (const item of items) {
    const month = item.recorded.slice(0, 7)
    totals.set(month, (totals.get(month) || 0) + (item.amount || 0))
  }
  const peak = Math.max(1, ...totals.values())
  return (
    <div className="tile sub">
      <h3>Monthly bills · CAD</h3>
      {[...totals].slice(0, 12).map(([month, total]) => (
        <div className="trend" key={month}>
          <span>{fmt(month + '-01', { month: 'short', year: 'numeric' })}</span>
          <meter min={0} max={peak} value={total} />
          <b>{money(total)}</b>
        </div>
      ))}
    </div>
  )
}

function Records({ kind, setKind, data, edit, historyRow }) {
  const [query, setQuery] = useState('')
  const [archived, setArchived] = useState(false)
  const match = (r) =>
    [r.title, r.category, r.provider, r.notes, r.recorded]
      .join(' ')
      .toLowerCase()
      .includes(query.toLowerCase().trim())
  const items = data.records.filter((r) => r.kind === kind && archived === r.archived && match(r))
  const linked =
    kind === 'Documents' && !archived ? data.entries.filter((e) => (e.fileName || e.attachments?.length) && match(e)) : []
  return (
    <>
      <div className="actions sub">
        {Object.keys(recordTypes).map((k) => (
          <button key={k} className={kind === k ? 'active' : ''} onClick={() => setKind(k)}>
            {k}
          </button>
        ))}
      </div>
      <div className="controls">
        <input
          type="search"
          aria-label="Search records"
          placeholder="Search titles, providers and notes"
          value={query}
          onChange={(e) => setQuery(e.target.value)}
        />
        <select
          aria-label="Record status"
          value={archived ? 'Archived' : 'Current'}
          onChange={(e) => setArchived(e.target.value === 'Archived')}
        >
          <option>Current</option>
          <option>Archived</option>
        </select>
      </div>
      {kind === 'Utilities' && items.length > 0 && <Bills items={items} />}
      <div className="box">
        {items.map((r) => (
          <div className="row" key={r.id}>
            <div className="grow">
              <small>{[fmt(r.recorded), r.category, r.provider].filter(Boolean).join(' · ')}</small>
              <strong>{r.title}</strong>
              {r.usageValue != null && (
                <small>
                  {r.usageValue} {r.unit}
                </small>
              )}
              <p className="note">{r.notes}</p>
              {r.fileName && (
                <a href={'api/record/' + r.id + '/file?houseId=' + data.home.id} download>
                  Download attachment
                </a>
              )}
            </div>
            <b>{r.amount == null ? '' : money(r.amount)}</b>
            <button onClick={() => edit('record', r, kind)}>Edit</button>
          </div>
        ))}
        {!items.length && <p className="empty">No matching {kind.toLowerCase()}.</p>}
      </div>
      {linked.length > 0 && (
        <>
          <h3 className="sub">Files from service history</h3>
          <div className="box">{linked.map(historyRow)}</div>
        </>
      )}
    </>
  )
}

function ApplianceList({ data, edit }) {
  const [query, setQuery] = useState('')
  const [area, setArea] = useState('')
  const areas = [...new Set(data.appliances.map(a => a.area))].sort()
  const devices = data.appliances.filter(a =>
    (!area || a.area === area) &&
    [a.name, a.area, a.model, a.serial, a.notes]
      .join(' ').toLowerCase().includes(query.trim().toLowerCase())
  )
  return (
    <>
      <div className="controls">
        <input type="search" aria-label="Search appliances" placeholder="Search appliances"
          value={query} onChange={e => setQuery(e.target.value)} />
        <select aria-label="Area" value={area} onChange={e => setArea(e.target.value)}>
          <option value="">All areas</option>
          {areas.map(a => <option key={a}>{a}</option>)}
        </select>
      </div>
      <div className="cards">
        {devices.length ? devices.map(a => (
          <Device item={a} key={a.id} data={data} edit={edit} />
        )) : <p className="empty">No matching appliances.</p>}
      </div>
    </>
  )
}

const titles = {
  Plan: 'Maintenance plan',
  Appliances: 'Appliances',
  Records: 'Home records',
}
export default function Workspace({ data, page, edit }) {
  const [kind, setKind] = useState('Documents')
  const [month, setMonth] = useState(data.today.slice(0, 7))
  const appliance = (id) => data.appliances.find((a) => a.id === id)?.name
  const taskRow = (t) => (
    <TaskRow key={t.id + '-' + t.due} task={t} data={data} edit={edit} appliance={appliance} />
  )
  const historyRow = (e) => (
    <HistoryRow key={e.id} entry={e} data={data} edit={edit} appliance={appliance} />
  )
  const props = { data, edit, historyRow, taskRow }
  const addType = page === 'Appliances' ? 'appliance' : page === 'Records' ? 'record' : 'task'
  return (
    <>
      <div className="line">
        <div>
          <div className="eyebrow">
            {data.home.name} / {fmt(data.today)}
          </div>
          <h1>{titles[page]}</h1>
        </div>
        <button className="primary" onClick={() => edit(addType, {}, kind)}>
          + Add {addType}
        </button>
      </div>
      <section id="content">
        {page === 'Plan' ? (
          <Plan {...props} month={month} setMonth={setMonth} />
        ) : page === 'Records' ? (
          <Records {...props} key={kind} kind={kind} setKind={setKind} />
        ) : (
          <ApplianceList key={page} data={data} edit={edit} />
        )}
      </section>
    </>
  )
}
