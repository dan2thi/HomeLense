import { useState } from 'react'
import { fmt, money, repeat } from './calendar'
import { buildGroups } from './groups'
import Icon from './Icon'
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
        <small>{[t.groupName, appliance(t.applianceId)].filter(Boolean).join(' · ')}</small>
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
            e.groupName,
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
    <article className="appliance-card">
      {a.retired && <div className="eyebrow">Retired</div>}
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
        <button onClick={() => edit('task', { groupName: a.groupName, applianceId: a.id })}>+ Task</button>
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

const documentKind = 'Documents'

function Records({ data, edit, historyRow }) {
  const [query, setQuery] = useState('')
  const [archived, setArchived] = useState(false)
  const match = (r) =>
    [r.title, r.category, r.provider, r.notes, r.recorded]
      .join(' ')
      .toLowerCase()
      .includes(query.toLowerCase().trim())
  const items = data.records.filter((r) => r.kind === documentKind && archived === r.archived && match(r))
  const linked = archived ? [] : data.entries.filter((e) => (e.fileName || e.attachments?.length) && match(e))
  return (
    <>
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
            <button onClick={() => edit('record', r, documentKind)}>Edit</button>
          </div>
        ))}
        {!items.length && <p className="empty">No matching documents.</p>}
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
  const [filter, setFilter] = useState('')
  const groups = buildGroups(data).filter(group => group.devices.length)
    .sort((a, b) => a.name.localeCompare(b.name))
  const search = query.trim().toLowerCase()
  const match = ({ device: a }) =>
    [a.name, a.groupName, a.model, a.serial, a.notes]
      .join(' ').toLowerCase().includes(search)
  const filtered = groups.filter(group => !filter || group.name === filter)
    .map(group => ({ ...group, devices: group.devices.filter(match) }))
    .filter(group => group.devices.length)
  return (
    <>
      <div className="controls">
        <input type="search" aria-label="Search appliances" placeholder="Search appliances"
          value={query} onChange={e => setQuery(e.target.value)} />
        <select aria-label="Group" value={filter} onChange={e => setFilter(e.target.value)}>
          <option value="">All groups</option>
          {groups.map(group => <option key={group.name}>{group.name}</option>)}
        </select>
      </div>
      <div className="cards appliance-groups">
        {filtered.length ? filtered.map(group => (
          <section className="tile appliance-group" key={group.name}>
            <h2 className="eyebrow">{group.name}</h2>
            {group.devices.map(({ device }) => (
              <Device item={device} key={device.id} data={data} edit={edit} />
            ))}
          </section>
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
export default function Workspace({ data, page, edit, go }) {
  const [month, setMonth] = useState(data.today.slice(0, 7))
  const appliance = (id) => data.appliances.find((a) => a.id === id)?.name
  const taskRow = (t) => (
    <TaskRow key={t.id + '-' + t.due} task={t} data={data} edit={edit} appliance={appliance} />
  )
  const historyRow = (e) => (
    <HistoryRow key={e.id} entry={e} data={data} edit={edit} appliance={appliance} />
  )
  const props = { data, edit, historyRow, taskRow }
  const records = page === 'Records'
  const addType = page === 'Appliances' ? 'appliance' : records ? 'record' : 'task'
  return (
    <>
      {records && (
        <button className="plain hd-back" onClick={() => go('Overview')}>
          <Icon name="back" size={16} />{data.home.name}
        </button>
      )}
      <div className="line">
        <div>
          <div className="eyebrow">
            {data.home.name} / {fmt(data.today)}
          </div>
          <h1>{titles[page]}</h1>
        </div>
        <button className="primary" onClick={() => edit(addType, {}, records ? documentKind : undefined)}>
          + Add {addType}
        </button>
      </div>
      <section id="content">
        {page === 'Plan' ? (
          <Plan {...props} month={month} setMonth={setMonth} />
        ) : records ? (
          <Records {...props} />
        ) : (
          <ApplianceList key={page} data={data} edit={edit} />
        )}
      </section>
    </>
  )
}
