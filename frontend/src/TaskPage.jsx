import { useState } from 'react'
import Icon from './Icon'
import { Dialog, TaskFields, taskPayload } from './Editor'
import { HistoryAttachments } from './Workspace'
import { fmt, money } from './calendar'
import { buildGroups } from './groups'

function HistoryDetails({ entry, houseId, appliance, close }) {
  const fields = [
    ['Completed', fmt(entry.done)],
    ['Group', entry.groupName],
    ['Appliance', appliance(entry.applianceId)],
    ['Person or contractor', entry.who],
    ['Time spent', entry.minutes == null ? null : entry.minutes + ' min'],
    ['Cost', entry.cost == null ? null : money(entry.cost)],
  ]
  return (
    <Dialog title="Maintenance details" close={close}>
      <h3>{entry.title}</h3>
      <dl className="history-details">
        {fields.filter(([, value]) => value).map(([label, value]) => (
          <div key={label}><dt>{label}</dt><dd>{value}</dd></div>
        ))}
      </dl>
      <h3>Notes</h3>
      <p className="note">{entry.notes || 'No notes.'}</p>
      <h3>Attachments</h3>
      {entry.fileName || entry.attachments?.length
        ? <HistoryAttachments entry={entry} houseId={houseId} />
        : <p>No attachments.</p>}
    </Dialog>
  )
}

export default function TaskPage({ data, taskId, group, go, edit, busy, error, submit }) {
  const [reset, setReset] = useState(0)
  const [historyId, setHistoryId] = useState(null)
  const task = data.tasks.find(t => t.id === taskId)
  const currentGroup = buildGroups(data).find(a => a.tasks.some(t => t.id === taskId))?.name || group
  const back = () => go('Overview', group ? currentGroup : null)
  const backLabel = group ? currentGroup : data.home.name
  const appliance = id => data.appliances.find(a => a.id === id)?.name
  if (!task) return <div className="hd">
    <button className="plain hd-back" onClick={back}><Icon name="back" size={16}/>{backLabel}</button>
    <p className="hd-card hd-empty">This task is no longer available.</p>
  </div>

  const history = data.entries.filter(e => e.taskId === task.id)
    .sort((a,b) => b.done.localeCompare(a.done) || b.id - a.id)
  const selectedEntry = history.find(entry => entry.id === historyId)
  const logMaintenanceButton = !task.archived && (
    <button type="button" className="primary" disabled={busy}
      onClick={() => edit('complete', task)}>+ Log maintenance</button>
  )

  return (
    <div className="hd task-page">
      <button className="plain hd-back" onClick={back}><Icon name="back" size={16}/>{backLabel}</button>
      <div className="hd-top">
        <div><h1>{task.title}</h1>
          <p>{[currentGroup, appliance(task.applianceId)].filter(Boolean).join(' · ')}</p>
        </div>
        {logMaintenanceButton && <div className="hd-actions">{logMaintenanceButton}</div>}
      </div>
      <section className="hd-card task-details" aria-label="Task details">
        <h2>Task details</h2>
        <form key={data.home.revision + '/' + reset}
          onSubmit={event => {
            event.preventDefault()
            if (!busy) submit('task', taskPayload(new FormData(event.currentTarget), task))
          }}>
          <fieldset disabled={busy} className="task-fields">
            <TaskFields item={task} data={data} busy={busy} showSnooze/>
            {error && <div className="error" role="alert">{error}</div>}
            <div className="actions space">
              <button className="primary">Save changes</button>
              <button type="button" onClick={() => setReset(n => n + 1)}>Reset changes</button>
              {history.length === 0 && <button type="button" className="danger task-delete"
                onClick={() => edit('deleteTask', task)}>Delete task</button>}
            </div>
          </fieldset>
        </form>
      </section>
      <section aria-label="Task maintenance history">
        <div className="task-history-heading">
          <h2>History ({history.length})</h2>
          {logMaintenanceButton}
        </div>
        {history.length ? <div className="task-history-list">
          {history.map((entry, index) => (
            <div className="hd-card task-history-card" key={entry.id}>
              <button type="button" className="plain task-history-open"
                aria-label={'View maintenance details for ' + fmt(entry.done)} aria-haspopup="dialog"
                onClick={() => setHistoryId(entry.id)}>
                <span className="task-history-date">
                  <span className="task-history-dot" aria-hidden="true" />
                  <strong>{fmt(entry.done)}</strong>
                  {index === 0 && <span className="hd-pill is-done">Latest</span>}
                </span>
                <small>{[entry.groupName, appliance(entry.applianceId), entry.who,
                  entry.minutes == null ? '' : entry.minutes + ' min',
                  entry.cost == null ? '' : money(entry.cost)].filter(Boolean).join(' · ')}</small>
              </button>
              {task.lastDone === entry.done && (
                <button type="button" className="plain" disabled={busy} onClick={() => edit('undo', entry)}>Undo</button>
              )}
              <HistoryAttachments entry={entry} houseId={data.home.id} />
            </div>
          ))}
        </div> : <p className="hd-card hd-empty">No maintenance has been logged for this task yet.</p>}
      </section>
      {selectedEntry && <HistoryDetails entry={selectedEntry} houseId={data.home.id}
        appliance={appliance} close={() => setHistoryId(null)} />}
    </div>
  )
}
