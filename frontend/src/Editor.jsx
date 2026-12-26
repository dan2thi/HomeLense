import { useLayoutEffect, useRef, useState } from 'react'
import DatePicker from './DatePicker'
import AttachmentPicker, { MAX_ATTACHMENTS, RecordAttachmentLinks } from './AttachmentPicker'
import { RichNotes, NotesPreview } from './RichNotes'
import { groupNames } from './groups'
import { addDays, fmt, repeat, inSeason, monthLabels, rollForward, snoozeDate } from './calendar'

export function Dialog({ title, children, close, busy, error, onSave, submitText, destructive, canSave = true }) {
  const modal = useRef(null)
  const header = <div className="line">
    <h2>{title}</h2>
    <button type="button" className="plain" disabled={busy} onClick={close}>Close</button>
  </div>
  useLayoutEffect(() => {
    const dialog = modal.current
    dialog.showModal()
    // Close before unmount so the browser can restore keyboard focus to the opener.
    return () => dialog.close()
  }, [])
  return (
    <dialog
      ref={modal}
      id="modal"
      aria-label={title}
      onCancel={(event) => {
        event.preventDefault()
        if (!busy) close()
      }}
    >
      {onSave ? <form
        id="form"
        onSubmit={(event) => {
          event.preventDefault()
          if (canSave && !busy) onSave(new FormData(event.currentTarget))
        }}
      >
        {header}
        {children}
        <div role="alert" className="error">
          {error}
        </div>
        <div className="actions space">
          <button disabled={busy || !canSave} className={destructive ? "delete-confirm" : "primary"}>
            {submitText}
          </button>
          <button type="button" disabled={busy} onClick={close}>
            Cancel
          </button>
        </div>
      </form> : <div className="dialog-body">{header}{children}</div>}
    </dialog>
  )
}

function Field({ name, label, value, type = 'text', wide = false, ...props }) {
  return (
    <label className={wide ? 'wide' : ''}>
      {label}
      <input
        name={name}
        defaultValue={value ?? ''}
        type={type}
        maxLength={type === 'text' ? 120 : undefined}
        {...props}
      />
    </label>
  )
}
function Select({ name, label, value, options, wide, onChange }) {
  return (
    <label className={wide ? 'wide' : ''}>
      {label}
      <select name={name} defaultValue={value || ''} onChange={onChange}>
        {options.map((opt) => {
          const [key, text] = Array.isArray(opt) ? opt : [opt, opt]
          return (
            <option key={key} value={key}>
              {text}
            </option>
          )
        })}
      </select>
    </label>
  )
}
function Notes({ item }) {
  return (
    <label className="wide">
      Notes
      <textarea name="notes" maxLength={1500} defaultValue={item.notes || ''} />
    </label>
  )
}
function Flag({ item, name, label }) {
  return item.id ? (
    <label className="wide">
      <input name={name} type="checkbox" defaultChecked={item[name]} />
      {label}
    </label>
  ) : null
}
function Cost(props) {
  return <Field type="number" min={0} step={0.01} max={99999999} {...props} />
}

function GroupField({ group, data, linked }) {
  return (
    <>
      <Field key={linked?.id ?? 'manual'} name="groupName" label="Group" list="group-options"
        value={linked?.groupName ?? group} readOnly={!!linked} required placeholder="Select or type a group" />
      <datalist id="group-options">
        {groupNames(data).map(name => <option key={name} value={name} />)}
      </datalist>
    </>
  )
}

function SeasonWindow({ mask, change, due }) {
  const adjusted = rollForward(due, mask)
  return (
    <fieldset className="wide season-window">
      <legend>Seasonal window (months)</legend>
      <p>Choose when this task can be done. Leave all months unselected for year-round work.</p>
      <input type="hidden" name="seasonMask" value={mask} />
      <div>
        {monthLabels.map((label, i) => (
          <button type="button" key={label} aria-pressed={!!(mask & (1 << i))}
            onClick={() => change(mask ^ (1 << i))}>{label}</button>
        ))}
      </div>
      <small aria-live="polite">
        {adjusted !== due ? 'Next due moves to ' + fmt(adjusted) + '.' :
          mask !== 0 && mask !== 4095 ? 'Off-season dates move to the next selected month.' : ''}
      </small>
    </fieldset>
  )
}

export function RepeatFields({ item, optional = false }) {
  const units = ['days', 'weeks', 'months', 'years', 'once']
  const [unit, setUnit] = useState(item.unitName ?? (optional && item.id ? '' : 'months'))
  return (
    <>
      <Field key={unit ? 'set' : 'unset'} name="intervalCount" label="Repeat every" type="number"
        min={1} max={3650} value={unit ? item.intervalCount ?? 1 : ''}
        disabled={!unit} required={!!unit} />
      <Select name="unitName" label="Unit" value={unit}
        options={optional ? [['', 'Not set'], ...units] : units}
        onChange={e => setUnit(e.target.value)} />
    </>
  )
}

const snoozeOptions = [
  ['days', 'd', [1, 3, 5]],
  ['weeks', 'wk', [1, 2, 3]],
  ['months', 'mo', [1, 3, 6]],
]

function Snooze({ due, today, mask, change }) {
  return (
    <div className="wide task-snooze" role="group" aria-label="Snooze">
      <span>Snooze</span>
      {snoozeOptions.map(([unit, suffix, amounts]) => (
        <div key={unit}>
          {amounts.map(amount => {
            const next = snoozeDate(due, today, unit, amount, mask)
            const label = amount + ' ' + (amount === 1 ? unit.slice(0, -1) : unit)
            return <button type="button" key={amount} disabled={!next}
              aria-label={'Snooze by ' + label} title={next ? fmt(next) : 'Date beyond 2500'}
              onClick={() => change(next)}>+{amount}{suffix}</button>
          })}
        </div>
      ))}
    </div>
  )
}

export function TaskFields({ item: t, data, busy, showSnooze = false }) {
  const [mask, setMask] = useState(t.seasonMask ?? 0)
  const [due, setDue] = useState(t.due || data.today)
  const [deviceId, setDeviceId] = useState(t.applianceId)
  const linked = data.appliances.find(a => a.id === deviceId)
  return (
    <>
      <div className="grid">
        <Field name="title" label="Task" value={t.title} wide required />
        <GroupField data={data} group={t.groupName} linked={linked} />
        <DatePicker today={data.today} name="due" label="Next due" value={due} onChange={setDue} required />
        {showSnooze && <Snooze due={due} today={data.today} mask={mask} change={setDue} />}
        {!data.home.vehicle && <Select
          name="applianceId"
          label="Appliance"
          wide
          options={[['', 'None'], ...data.appliances.filter(a => !a.retired || a.id === t.applianceId)
            .map(a => [a.id, a.name + ' (' + a.groupName + ')'])]}
          onChange={e => setDeviceId(Number(e.target.value))}
          value={t.applianceId}
        />}
        <RepeatFields item={t} />
        <SeasonWindow mask={mask} change={setMask} due={due} />
        <Select
          name="timing"
          label="Calculate next date"
          wide
          options={[
            ['floating', 'From completion date'],
            ['fixed', 'From scheduled date'],
          ]}
          value={t.timing}
        />
        <Select
          name="approach"
          label="Who will do it?"
          wide
          options={['Undecided', 'DIY', 'Professional']}
          value={t.approach}
        />
        <RichNotes item={t} busy={busy} />
        <Flag name="archived" item={t} label="Archive task and keep its history" />
      </div>
      <p className="space">Choose “once” for a single job. Last done · {fmt(t.lastDone)}</p>
    </>
  )
}
function ApplianceFields({ item, data, busy }) {
  return (
    <div className="grid">
      <Field name="name" label="Appliance" value={item.name} required />
      <GroupField data={data} group={item.groupName} />
      <Field name="model" label="Model" value={item.model} />
      <Field name="serial" label="Serial number" value={item.serial} />
      <DatePicker today={data.today} name="purchased" label="Purchased" value={item.purchased} />
      <DatePicker today={data.today} name="warranty" label="Warranty ends" value={item.warranty} />
      <RichNotes item={item} busy={busy} />
      <Flag name="retired" item={item} label="Retired (review linked tasks separately)" />
    </div>
  )
}
function LogFields({ item: t, data, files, setFiles, busy }) {
  return (
    <>
      <h3>{t.title}</h3>
      <NotesPreview item={t} />
      <p className="hint">
        Due {fmt(t.due)} · {repeat(t)} · Last done {fmt(t.lastDone)}
      </p>
      <div className="grid">
        <DatePicker today={data.today} name="done" label="Completed" seasonMask={t.seasonMask}
          value={inSeason(data.today, t.seasonMask) ? data.today : ''}
          required
          max={data.today}
          min={t.lastDone ? addDays(t.lastDone, 1) : '1900-01-01'}
        />
        <Cost name="cost" label="Cost (CAD)" />
        <Field name="minutes" label="Time spent (minutes)" type="number" min={0} max={525600} />
        <Field name="who" label="Completed by" />
        <Notes item={{}} />
        <AttachmentPicker items={files} setItems={setFiles} busy={busy}/>
      </div>
    </>
  )
}

export const recordTypes = {
  Documents: ['Document name', 'Category', 'Issuer'],
  Utilities: ['Bill description', 'Utility', 'Provider'],
  Paint: ['Room and surface', 'Colour, code and finish', 'Brand'],
}
function RecordFields({ item: r, data, kind, files, setFiles, busy }) {
  const [title, category, provider] = recordTypes[kind]
  const remaining = MAX_ATTACHMENTS - (r.attachments?.length ?? 0) - (r.fileName ? 1 : 0)
  return (
    <div className="grid">
      <Field name="title" label={title} value={r.title} wide required />
      {kind === 'Utilities' ? (
        <Select
          name="category"
          label={category}
          value={r.category}
          options={['Electricity', 'Water', 'Gas', 'Waste', 'Other']}
        />
      ) : (
        <Field name="category" label={category} value={r.category} />
      )}
      <Field name="provider" label={provider} value={r.provider} />
      <DatePicker today={data.today} name="recorded" label="Date" value={r.recorded || data.today} required />
      {kind === 'Utilities' && (
        <>
          <Cost name="amount" label="Amount (CAD)" value={r.amount} />
          <Field
            name="usageValue"
            type="number"
            min={0}
            step={0.0001}
            label="Consumption"
            value={r.usageValue}
          />
          <Field name="unit" label="Unit (kWh, m³ or GJ)" value={r.unit} maxLength={32} />
        </>
      )}
      <Notes item={r} />
      {remaining < MAX_ATTACHMENTS && <div className="wide">
        <small>Saved attachments</small>
        <RecordAttachmentLinks record={r} houseId={data.home.id} />
      </div>}
      {remaining > 0 && <AttachmentPicker items={files} setItems={setFiles} busy={busy} limit={remaining} />}
      <Flag name="archived" item={r} label="Archive record" />
    </div>
  )
}

function Undo() {
  return (
    <p>
      This removes the latest service entry and its attachments, restores the previous due date and
      reactivates the task.
    </p>
  )
}
const editors = {
  task: [TaskFields, 'task', 'Save task'],
  appliance: [ApplianceFields, 'appliance', 'Save appliance'],
  complete: [LogFields, 'Log work', 'Save completion'],
  undo: [Undo, 'Undo completion?', 'Undo completion'],
  record: [RecordFields, 'record', 'Save record'],
}
export function taskPayload(fd, item) {
  const payload = { ...Object.fromEntries(fd), id: item.id }
  for (const key of ['intervalCount', 'applianceId', 'seasonMask'])
    payload[key] = payload[key] == null || payload[key] === '' ? null : Number(payload[key])
  payload.due = rollForward(payload.due, payload.seasonMask)
  payload.archived = fd.has('archived')
  return payload
}

export function Editor({ type, item, kind, data, submit, clearError, ...dialog }) {
  const [dateError, setDateError] = useState('')
  const [files, setFiles] = useState([])
  if (type === 'deleteTask') {
    return <Dialog {...dialog} title="Delete task?" submitText="Delete task" destructive
      onSave={() => submit('task/' + item.id + '/delete', {})}>
      <p className="note">Permanently delete “{item.title}” from {data.home.name}? This cannot be undone.</p>
    </Dialog>
  }
  if (type === 'deleteGroup') {
    return <Dialog {...dialog} title="Delete group?" submitText="Delete group" destructive
      onSave={() => submit('home/group/delete', { groupName: item.name })}>
      <p className="note">Delete “{item.name}” from {data.home.name}? You can reuse the name when adding a task or appliance.</p>
    </Dialog>
  }
  if (type === 'groupIcon') {
    return <Dialog {...dialog} title="Change group icon" submitText="Save icon" canSave={files.length === 1}
      onSave={fd => {
        fd.set('groupName', item.name)
        fd.set('file', files[0].file)
        return submit('home/group/icon', fd)
      }}>
      <div className="group-icon-picker">
        <h3 className="hd-row">{item.iconUrl && <img className="hd-icon" src={item.iconUrl} alt="Current icon"/>}{item.name}</h3>
        <AttachmentPicker items={files} busy={dialog.busy} groupIcon setItems={next => {
          clearError()
          setFiles(next)
        }}/>
      </div>
    </Dialog>
  }
  const [Fields, label, submitText] = editors[type]
  const title = ['complete', 'undo'].includes(type) ? label : (item.id ? 'Edit ' : 'Add ') + label
  function onSave(fd) {
    if (type === 'complete') {
      if (!fd.get('done')) return setDateError('Select a completion date in an active month.')
      setDateError('')
      for (const { file } of files) fd.append('attachments', file, file.name)
      return submit('complete/' + item.id, fd)
    }
    if (type === 'undo') return submit('undo/' + item.id, {})
    if (type === 'record') {
      fd.set('kind', kind)
      fd.set('archived', String(fd.has('archived')))
      if (item.id) fd.set('id', item.id)
      for (const { file } of files) fd.append('attachments', file, file.name)
      return submit('record', fd)
    }
    if (type === 'task') return submit(type, taskPayload(fd, item))
    const payload = { ...Object.fromEntries(fd), id: item.id }
    payload.purchased ||= null
    payload.warranty ||= null
    payload.retired = fd.has('retired')
    return submit(type, payload)
  }
  return (
    <Dialog {...dialog} error={dateError || dialog.error} title={title} submitText={submitText} onSave={onSave}>
      <Fields item={item} kind={kind} data={data} files={files} setFiles={setFiles} busy={dialog.busy} />
    </Dialog>
  )
}
