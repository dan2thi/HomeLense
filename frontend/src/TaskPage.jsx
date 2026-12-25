import { useState } from 'react'
import Icon from './Icon'
import { TaskFields, taskPayload } from './Editor'
import { HistoryRow } from './Workspace'
import { buildGroups } from './groups'

export default function TaskPage({ data, taskId, group, go, edit, busy, error, submit }) {
  const [reset, setReset] = useState(0)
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

  return (
    <div className="hd task-page">
      <button className="plain hd-back" onClick={back}><Icon name="back" size={16}/>{backLabel}</button>
      <div className="hd-top">
        <div><h1>{task.title}</h1>
          <p>{[currentGroup, appliance(task.applianceId)].filter(Boolean).join(' · ')}</p>
        </div>
      </div>
      <section className="hd-card task-details" aria-label="Task details">
        <h2>Task details</h2>
        <form key={data.home.revision + '/' + reset}
          onSubmit={event => {
            event.preventDefault()
            if (!busy) submit('task', taskPayload(new FormData(event.currentTarget), task))
          }}>
          <fieldset disabled={busy} className="task-fields">
            <TaskFields item={task} data={data} busy={busy}/>
            {error && <div className="error" role="alert">{error}</div>}
            <div className="actions space">
              <button className="primary">Save changes</button>
              <button type="button" onClick={() => setReset(n => n + 1)}>Reset changes</button>
            </div>
          </fieldset>
        </form>
      </section>
      <section aria-label="Task maintenance history">
        <div className="task-history-heading">
          <h2>History ({history.length})</h2>
          {!task.archived && <button className="primary" disabled={busy}
            onClick={() => edit('complete', task)}>+ Log maintenance</button>}
        </div>
        {history.length ? <div className="task-history-list">
          {history.map((entry, index) => (
            <div className="hd-card task-history-card" key={entry.id}>
              <HistoryRow entry={entry} data={data} edit={edit} appliance={appliance}
                taskOnly newest={index === 0}/>
            </div>
          ))}
        </div> : <p className="hd-card hd-empty">No maintenance has been logged for this task yet.</p>}
      </section>
    </div>
  )
}
