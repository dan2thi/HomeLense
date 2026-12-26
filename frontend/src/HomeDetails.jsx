import { useState } from 'react'
import { addDays, fmt, overview } from './calendar'
import { defaults, buildGroups, status, visibleTask } from './groups'
import Icon from './Icon'

const properties = [
  ['Colors & paint', "Map each room’s colors", 'Paint', 11],
  ['Utilities', 'Track energy, water and gas', 'Utilities', 12],
  ['Documents', 'Deeds, warranties and receipts', 'Records', 13],
]
const vehicleProperties = [['Documents', 'Registration, insurance and receipts', 'Records', 13]]
const symbols = [
  'M3 11 12 3l9 8M5 10v11h14V10M10 21v-7h4v7',
  'M3 20h18M12 20Q11 10 3 10Q3 17 12 18M12 19Q12 8 21 6Q21 15 12 17M12 12V4',
  'M5 11V7Q5 4 8 4h8q3 0 3 3v4M6 18v2m12-2v2M6 14v-3a2 2 0 0 0-4 0v5q0 2 2 2h16q2 0 2-2v-5a2 2 0 0 0-4 0v3Z',
  'M12 2v20M4 7l16 10M4 17 20 7M9 4l3 3 3-3M9 20l3-3 3 3M4 10l4-1-1-4M17 19l-1-4 4-1M4 14l4 1-1 4M17 5l-1 4 4 1',
  'M3 8h11q6 0 6 6v1h-5v-1q0-2-2-2H3M3 5v10M9 8V4M6 4h6M18 17q-4 5 0 5t0-5Z',
  'M14 2 4 14h7l-1 8 10-13h-7Z',
  'M12 2 3 6v6q0 6 9 10 9-4 9-10V6ZM8 12l3 3 5-6',
  'M5 2h14v20H5zM5 10h14M8 6v1m0 6v3',
  'M2 4h20v16H2zM2 9h20M2 15h20M8 4v5m8 0v6m-8 0v5',
  'M4 2h16v20H4ZM4 7h16M7 4.5h2M17 14a5 5 0 1 1-10 0 5 5 0 1 1 10 0M7 14q2-2 5 0t5 0',
  'M7 10q0-4 5-4t5 4v5a5 5 0 0 1-10 0ZM8 7 6 4m10 3 2-3M7 11 3 9m14 2 4-2M7 14H3m14 0h4M7 17l-4 3m14-3 4 3M12 10v10',
  'M12 3a9 9 0 1 0 0 18q3 0 1-4t4-3q5 1 4-4-2-7-9-7ZM7 12h1m1-4h1m4 0h1m2 3h1',
  'M14 2 4 14h7l-1 8 10-13h-7Z',
  'M2 6q0-2 2-2h6l3 3h7q2 0 2 2v10H2ZM2 10h20',
  'M3 3h9l10 10-9 9L3 12ZM8 8h.1',
]
function TileIcon({ group, index = defaults.indexOf(group?.builtIn) }) {
  if (group?.iconUrl) return <img className="hd-icon" src={group.iconUrl} alt="" />
  const i = index < 0 ? 14 : index
  return <span className={'hd-icon tone-' + [0,0,1,2,2,3,4,5,6,1,3,5,0,3,1][i]}>
    <svg width="21" height="21" viewBox="0 0 24 24" fill="none" stroke="currentColor"
      strokeWidth="1.8" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true">
      <path d={symbols[i]} />
    </svg>
  </span>
}
const count = n => n + (n === 1 ? ' task' : ' tasks')
const last = date => date ? 'Last done ' + fmt(date) : 'Not logged yet'
const active = t => !t.archived
const byDue = (a,b) => a.due.localeCompare(b.due)

function GroupCard({ group, today, open, edit }) {
  const tasks = group.tasks.filter(active).sort(byDue)
  const late = tasks.filter(t => t.due < today).length
  const latest = group.tasks.map(t => t.lastDone).filter(Boolean).sort().at(-1)
  const devices = group.devices.filter(g => !g.device.retired).length
  return <div className="hd-group-tile">
    <button className="hd-card hd-group" onClick={open}>
      <span className="hd-row"><TileIcon group={group} /><span>
        <strong>{group.name}</strong>
        <small>{count(tasks.length)}{late > 0 && <span className="hd-red"> · {late} overdue</span>}</small>
      </span></span>
      <small>{tasks.length ? 'Next due ' + fmt(tasks[0].due) : 'No tasks scheduled'}<br/>
        {latest ? last(latest) : devices ? devices + (devices === 1 ? ' appliance' : ' appliances') : last()}
      </small>
    </button>
    {!group.builtIn && <button className="group-pencil hd-icon-edit" title="Change group icon"
      aria-label={'Change icon for ' + group.name} onClick={() => edit('groupIcon', group)}>
      <Icon name="edit" size={17}/>
    </button>}
  </div>
}

function Summary({ data, groups, openTask }) {
  const { home, today } = data
  const { late, soon, care } = overview(data)
  const pending = groups.flatMap(group => group.tasks.filter(t => active(t) && t.due <= addDays(today, 7))
    .map(task => ({ task, group }))).sort((a,b) => byDue(a.task,b.task))
  return <div className="hd-summary">
    <section className="hd-card hd-score">
      <div className="hd-cover">{home.coverPhoto ? <img src={home.coverPhoto} alt="" /> : <Icon name={home.vehicle ? 'vehicle' : 'home'} size={48}/>}</div>
      <div className="hd-ring" style={{'--score': (care ?? 0) + '%'}}>
        <div><b>{care ?? '–'}</b><small>/ 100</small></div>
      </div>
      <strong>{care == null ? 'No active tasks' : late === 0 ? 'All caught up' : care >= 80 ? 'In good shape' : 'Needs attention'}</strong>
      <small>Care score</small>
      <div className="hd-stats">
        <div><b className="hd-red">{late}</b><small>Overdue</small></div>
        <div><b style={{color:'var(--green)'}}>{soon}</b><small>Due soon</small></div>
        <div><b>{data.tasks.filter(active).length}</b><small>Tasks</small></div>
      </div>
    </section>
    <section className="hd-card hd-attention">
      <h2>Needs attention <span className="hd-pill">{pending.length}</span></h2>
      {!pending.length && <p className="hd-empty">No overdue tasks or tasks due in the next 7 days.</p>}
      <div className="hd-scroll">{pending.map(({task:t, group}) =>
        <button key={t.id} className="hd-row" onClick={() => openTask(t)}>
          <TileIcon group={group}/><span className="hd-grow"><strong>{t.title}</strong>
          <small>{[group.name, data.appliances.find(a => a.id === t.applianceId)?.name,last(t.lastDone)].filter(Boolean).join(' · ')}</small></span>
          <span className={'hd-pill ' + (t.due < today ? 'is-late' : '')}>{t.due < today ? 'Overdue' : t.due === today ? 'Today' : fmt(t.due)}</span>
          <span aria-hidden="true">›</span>
        </button>)}</div>
    </section>
  </div>
}

function Search({ groups, edit, open, vehicle }) {
  const [text,setText] = useState('')
  const q = text.trim().toLowerCase()
  const matches = groups.flatMap(a => [
    [a.name,'Group',() => open(a.name)],
    ...a.devices.map(({device:d}) => [d.name,a.name,() => edit('appliance',d)]),
    ...a.tasks.filter(visibleTask).map(t => [t.title,a.name,() => edit('task',t)]),
  ]).filter(([title]) => title.toLowerCase().includes(q))
  return <div className="hd-search hd-card">
    <input autoFocus type="search" aria-label={vehicle ? 'Search this vehicle' : 'Search this home'}
      placeholder={vehicle ? 'Search groups and tasks' : 'Search groups, appliances and tasks'}
      value={text} onChange={e=>setText(e.target.value)} />
    {q && <div className="hd-scroll">{matches.length ? matches.map(([label,meta,action],i) =>
      <button key={i} className="hd-row" onClick={action}>{label} <small>{meta}</small></button>) : <p>No matches</p>}</div>}
  </div>
}

export default function HomeDetails({data, group, go, edit, busy, rename, openTask}) {
  const [search,setSearch] = useState(false)
  const groups = buildGroups(data)
  const selected = groups.find(a => a.name === group)
  const {home:h} = data
  const a = h.attributes || {}
  const details = h.vehicle
    ? [a.make, a.model, a.year, a.licensePlate && 'Plate ' + a.licensePlate]
    : [h.address !== h.name && h.address, h.propertyType, h.yearBuilt && 'Built ' + h.yearBuilt,
        a.sizeSqFt && a.sizeSqFt + ' sq ft', a.bedrooms && a.bedrooms + ' bed', a.bathrooms && a.bathrooms + ' bath']
  const tiles = h.vehicle ? vehicleProperties : properties
  const open = name => { setSearch(false); go('Overview',name) }
  if (selected) return <GroupDetails group={selected} data={data} edit={edit} back={() => go('Overview')}
    busy={busy} rename={rename} groups={groups} openTask={openTask}/>
  return <div className="hd">
    <div className="hd-top">
      <div><h1>{h.name}</h1>
        <p>{details.filter(Boolean).join(' · ')}</p>
      </div>
      <div className="hd-actions">
        <button aria-expanded={search} onClick={() => setSearch(!search)}><Icon name="search" size={16}/>Search</button>
        <button onClick={() => go('Edit')}>Manage</button>
        <button className="primary" onClick={() => edit('task')}><Icon name="plus" size={16}/>Add task</button>
      </div>
    </div>
    {search && <Search groups={groups} edit={edit} open={open} vehicle={h.vehicle}/>}
    <Summary data={data} groups={groups} openTask={openTask}/>
    <h2>{h.vehicle ? 'Vehicle' : 'Home'} Properties</h2>
    <div className="hd-properties">{tiles.map(([name,desc,target,icon]) =>
      <button key={name} className="hd-row hd-card hd-property-link" onClick={() => go(target)}>
        <TileIcon index={icon}/><div className="hd-grow"><strong>{name}</strong><small>{desc}</small></div><span aria-hidden="true">›</span>
      </button>)}</div>
    <h2>Groups</h2>
    {!groups.length && <p className="hd-card hd-empty">Choose <b>Add task</b> and enter a group name to create your first group.</p>}
    <div className="hd-groups">{groups.map(g => <GroupCard key={g.name} group={g} today={data.today}
      open={() => open(g.name)} edit={edit}/>)}</div>
  </div>
}
function Job({task:t, today, edit, group, openTask}) {
  const state = status(t,today)
  return <div className="hd-card hd-job">
    <div className="hd-row">
      <TileIcon group={group}/>
      <button className="hd-grow plain hd-job-open" onClick={() => openTask(t)}>
        <strong>{t.title}</strong>
        <small>{!t.archived && 'Due ' + fmt(t.due) + ' · '}{last(t.lastDone)}</small>
      </button>
      <span className={'hd-pill task-' + state.toLowerCase()}>{state}</span>
    </div>
    <div className="hd-row hd-job-foot">
      <small>{t.approach}</small>
      {!t.archived && <button onClick={() => edit('complete',t)}>Log work</button>}
    </div>
  </div>
}

function GroupTitle({group, groups, busy, rename, edit}) {
  const [draft, setDraft] = useState(null)
  const empty = !group.tasks.length && !group.devices.length
  if (draft === null) return (
    <div className="group-title">
      <h1>{group.name}</h1>
      <button className="group-pencil" aria-label="Rename group" title="Rename group"
        onClick={() => setDraft(group.name)}>
        <Icon name="edit" size={18}/>
      </button>
      {empty && <button className="group-pencil danger" aria-label="Delete group" title="Delete group"
        disabled={busy} onClick={() => edit('deleteGroup', group)}>
        <Icon name="trash" size={18}/>
      </button>}
    </div>
  )
  const name = draft.trim()
  const duplicate = groups.some(a => a !== group && a.name.toLowerCase() === name.toLowerCase())
  const message = !name ? 'Enter a group name.' : duplicate ? 'A group with that name already exists.' : ''
  return (
    <form className="group-title" onSubmit={e => {
      e.preventDefault()
      if (busy || message) return
      if (name === group.name) setDraft(null)
      else rename(name)
    }} onKeyDown={e => {
      if (!busy && e.key === 'Escape') setDraft(null)
    }}>
      <input autoFocus aria-label="Group name" maxLength={120} value={draft}
        onFocus={e => e.target.select()} onChange={e => setDraft(e.target.value)}
        aria-invalid={!!message} disabled={busy}/>
      <button className="primary" disabled={busy || !!message}>Save</button>
      <button type="button" disabled={busy} onClick={() => setDraft(null)}>Cancel</button>
      {message && <small role="alert">{message}</small>}
    </form>
  )
}

function GroupDetails({group, data, edit, back, busy, rename, groups, openTask}) {
  const [filter,setFilter] = useState('All')
  const tasks = group.tasks.filter(visibleTask)
  const matches = (t, tab) => tab === 'Archived' ? !visibleTask(t)
    : visibleTask(t) && (tab === 'All' || status(t,data.today) === tab)
  const show = t => matches(t,filter)
  const standalone = group.standalone.filter(show)
  const devices = group.devices.filter(g => g.tasks.some(show) || (filter === 'All' && !g.device.retired))
  const job = t => <Job key={t.id} task={t} group={group} today={data.today} edit={edit} openTask={openTask}/>
  const add = id => edit('task',{groupName:group.name,applianceId:id})
  return <div className="hd">
    <div className="hd-top">
      <div className="group-header">
        <div className="group-heading">
          <button className="plain hd-back" onClick={back}><Icon name="back" size={16}/>{data.home.name}</button>
          <GroupTitle key={group.name} group={group} groups={groups} busy={busy} rename={rename} edit={edit}/>
          <p>{count(tasks.length)}</p>
        </div>
        {data.home.coverPhoto && <img className="group-cover" src={data.home.coverPhoto} alt="" />}
      </div>
      <div className="hd-actions">
        {!data.home.vehicle && <button onClick={() => edit('appliance',{groupName:group.name})}>+ Add appliance</button>}
        <button className="primary" onClick={() => add()}>+ Add task</button>
      </div>
    </div>
    <div className="hd-actions hd-filters" role="group" aria-label="Filter tasks">
      {['All','Overdue','Upcoming','Completed', ...(tasks.length < group.tasks.length ? ['Archived'] : [])].map(tab =>
        <button key={tab} aria-pressed={filter === tab} onClick={() => setFilter(tab)}>
          {tab} <span>{group.tasks.filter(t => matches(t,tab)).length}</span>
        </button>)}
    </div>
    {!data.home.vehicle && <h2>Appliances &amp; devices</h2>}
    {!data.home.vehicle && devices.length === 0 && <p className="hd-card hd-empty">{filter === 'All' ? 'No appliances in this group yet.' : 'No matching appliance tasks.'}</p>}
    {devices.map(({device:d,tasks:linked}) => {
      const jobs = linked.filter(show)
      return <section className="hd-device-tasks" key={d.id}>
        <div className="hd-card hd-device">
          <div className="hd-row"><TileIcon group={group}/>
            <button className="plain hd-grow" onClick={() => edit('appliance',d)}>
              <strong>{d.name}</strong><small>{[d.model, count(jobs.length), d.retired && 'Retired'].filter(Boolean).join(' · ')}</small>
            </button>
          </div>
          {!d.retired && <button onClick={() => add(d.id)} aria-label={'Add task for ' + d.name}>+ Add task</button>}
        </div>
        <div className="hd-linked">{jobs.length ? jobs.map(job) : <p className="hd-empty">No tasks linked yet.</p>}</div>
      </section>
    })}
    <h2>{data.home.vehicle ? 'Tasks' : 'Standalone tasks'}</h2>
    {standalone.length ? <div className="hd-standalone">{standalone.map(job)}</div>
      : <p className="hd-card hd-empty">{data.home.vehicle ? 'No matching tasks.' :
        filter === 'All' ? 'No standalone tasks in this group yet.' : 'No matching standalone tasks.'}</p>}
  </div>
}
