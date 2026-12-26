import { Dialog, RepeatFields } from './Editor'
import { repeat } from './calendar'
import Icon from './Icon'
import { RichNotes, NotesPreview } from './RichNotes'

export default function SampleTasks(props) {
  return (
    <>
      <div className="section-top sample-tasks-heading">
        <h1>Sample Tasks</h1>
        <AddReferenceTask {...props} label="sample task" />
      </div>
      <p>Keep maintenance ideas here until you’re ready to schedule them.</p>
      <ReferenceTaskList {...props} label="sample task" />
    </>
  )
}

export function AddReferenceTask({ tasks, edit, busy, label }) {
  return (
    <button className="add" disabled={busy || !tasks} onClick={() => edit('sampleTask')}>
      <Icon name="plus" size={16} />
      Add {label}
    </button>
  )
}

export function ReferenceTaskList({ tasks, edit, busy, loading, label }) {
  return (
    <>
      {loading && <p className="space" role="status">Loading {label}s…</p>}
      {tasks && (
        <div className="box space sample-tasks">
          {tasks.map(task => (
            <article className="row" key={task.id}>
              <h2>{task.title}</h2>
              <span className="badge" aria-label="Frequency">{task.unitName ? repeat(task) : 'Not set'}</span>
              <NotesPreview item={task} />
              <div className="actions">
                <button disabled={busy} onClick={() => edit('sampleTask', task)}
                  aria-label={'Edit ' + task.title}>Edit</button>
                <button className="danger" disabled={busy} onClick={() => edit('deleteSampleTask', task)}
                  aria-label={'Delete ' + task.title}>Delete</button>
              </div>
            </article>
          ))}
          {!tasks.length && <p className="empty">No {label}s yet.</p>}
        </div>
      )}
    </>
  )
}

export function SampleTaskDialog({ type, item, submit, label = 'sample task', ...dialog }) {
  if (type === 'deleteSampleTask') {
    return (
      <Dialog {...dialog} title={`Delete ${label}?`} submitText={`Delete ${label}`} destructive
        onSave={() => submit('sample-tasks/' + item.id + '/delete', { revision: item.revision })}>
        <p className="note">Delete “{item.title}”?</p>
      </Dialog>
    )
  }
  return (
    <Dialog {...dialog} title={(item.id ? 'Edit ' : 'Add ') + label} submitText={`Save ${label}`}
      onSave={fd => submit('sample-tasks', {
        id: item.id, revision: item.revision, ...Object.fromEntries(fd),
        intervalCount: fd.has('intervalCount') ? Number(fd.get('intervalCount')) : null,
        unitName: fd.get('unitName') || null,
      })}>
      <div className="grid">
        <label className="wide">
          Task
          <input name="title" maxLength={120} defaultValue={item.title} required />
        </label>
        <RepeatFields item={item} optional />
        <RichNotes item={item} busy={dialog.busy} />
      </div>
    </Dialog>
  )
}
