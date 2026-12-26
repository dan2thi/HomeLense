import { useRef, useState } from 'react'
import Icon from './Icon'
import AttachmentPicker, {MAX_ATTACHMENTS, MAX_ATTACHMENT_BYTES} from './AttachmentPicker'
import { AttachmentDownload, AttachmentPreviewButton } from './AttachmentPreview'
import { Dialog } from './Editor'
import './paint.css'

const finishes = ['', 'Flat', 'Matte', 'Eggshell', 'Satin', 'Semi-gloss', 'Gloss', 'High-gloss', 'Other']
const surfaces = ['Walls', 'Ceiling', 'Baseboards', 'Trim', 'Doors', 'Door frames', 'Window frames', 'Cabinets', 'Other']

function Field({name, label, value, wide, ...props}) {
  return <label className={wide ? 'wide' : ''}>{label}
    <input name={name} defaultValue={value ?? ''} maxLength={120} {...props}/>
  </label>
}

function Actions({busy, close, text}) {
  return <div className="hd-actions space">
    <button type="button" disabled={busy} onClick={close}>Cancel</button>
    <button className="primary" disabled={busy}>{text}</button>
  </div>
}

function RoomEditor({item, submit, busy, close}) {
  return <form className="hd-card paint-editor" onSubmit={e => {
    e.preventDefault()
    const values = Object.fromEntries(new FormData(e.currentTarget))
    submit('paint-room', {...values, id:item.id ?? null,
      areaSqFt:values.areaSqFt === '' ? null : Number(values.areaSqFt),
      ceilingFt:values.ceilingFt === '' ? null : Number(values.ceilingFt)})
  }}>
    <h3>{item.id ? 'Edit room' : 'New room'}</h3>
    <fieldset className="grid" disabled={busy}>
      <Field name="name" label="Room name" value={item.name} placeholder="Master bedroom" required wide/>
      <Field name="floorLabel" label="Floor" value={item.floorLabel} placeholder="Ground floor"/>
      <Field name="areaSqFt" label="Area (sq ft)" value={item.areaSqFt} type="number" min="0.01" max="9999999999.99" step="0.01"/>
      <Field name="ceilingFt" label="Ceiling height (ft)" value={item.ceilingFt} type="number" min="0.01" max="999999.99" step="0.01"/>
    </fieldset>
    <Actions busy={busy} close={close} text={item.id ? 'Save room' : 'Add room'}/>
  </form>
}

function PaintEditor({item, submit, busy, close}) {
  const [files, setFiles] = useState([])
  const remaining = MAX_ATTACHMENTS - (item.photos?.length || 0)
  return <form className="hd-card paint-editor" onSubmit={e => {
    e.preventDefault()
    const data = new FormData(e.currentTarget)
    if (item.id) data.set('id', item.id)
    files.forEach(({file}) => data.append('photos', file))
    submit('paint', data)
  }}>
    <h3>{item.id ? 'Edit paint' : 'New paint'}</h3>
    <fieldset className="grid" disabled={busy}>
      <Field name="nickname" label="Nickname" value={item.nickname} required wide placeholder="Living room blue"/>
      <Field name="brand" label="Brand" value={item.brand} placeholder="Behr, Dulux…"/>
      <Field name="colorName" label="Color name" value={item.colorName} placeholder="Off white"/>
      <Field name="colorCode" label="Color code" value={item.colorCode} placeholder="R-1234"/>
      <label>Finish<select name="finish" defaultValue={item.finish || ''}>
        {finishes.map(f => <option key={f} value={f}>{f || '—'}</option>)}
      </select></label>
      <label className="wide">Notes<textarea name="notes" maxLength={1500} defaultValue={item.notes || ''} placeholder="Where bought, coats, room…"/></label>
      {remaining > 0 && <AttachmentPicker items={files} setItems={setFiles} busy={busy} photosOnly limit={remaining}/>}
      {item.photos?.length > 0 && <small className="wide">{item.photos.length} existing {item.photos.length === 1 ? 'photo' : 'photos'} retained.</small>}
    </fieldset>
    <Actions busy={busy} close={close} text={item.id ? 'Save paint' : 'Add paint'}/>
  </form>
}

function MapEditor({room, paints, submit, busy, close, addPaint}) {
  const nextId = useRef(0)
  const newRow = () => ({key: ++nextId.current, surface:'Walls', paintId:'', surfaceLabel:''})
  const [rows, setRows] = useState(() => room.colors?.length ?
    room.colors.map(c => ({...c, key:++nextId.current})) : [newRow()])
  const update = (key, field, value) => setRows(rows.map(r => r.key === key ? {...r, [field]:value} : r))
  return <form className="hd-card paint-editor" onSubmit={e => {
    e.preventDefault()
    submit('paint-room/' + room.id + '/colors', rows.map(r => ({
      surface:r.surface, paintId:Number(r.paintId), surfaceLabel:r.surfaceLabel
    })))
  }}>
    <h3>Map colors — {room.name}</h3>
    <p>Assign a paint to each surface. Add the same surface more than once for accent walls or two-tone finishes.</p>
    {!paints.length && <p className="paint-no-catalog">Add a paint to your catalog first. <button type="button" onClick={addPaint}>Add a paint</button></p>}
    <fieldset disabled={busy} className="paint-map">
      {rows.map((r,i) => <div className="paint-map-row" key={r.key}>
        <select aria-label={'Surface ' + (i+1)} value={r.surface} onChange={e => update(r.key,'surface',e.target.value)}>
          {[...new Set([...surfaces,r.surface])].map(s => <option key={s}>{s}</option>)}
        </select>
        <select required aria-label={'Paint ' + (i+1)} value={r.paintId} onChange={e => update(r.key,'paintId',e.target.value)}>
          <option value="">Choose a paint</option>
          {paints.map(p => <option key={p.id} value={p.id}>{p.nickname}{p.colorCode ? ' ('+p.colorCode+')' : ''}</option>)}
        </select>
        <input aria-label={'Surface label ' + (i+1)} maxLength={120} placeholder="Label (optional)" value={r.surfaceLabel} onChange={e => update(r.key,'surfaceLabel',e.target.value)}/>
        <button type="button" className="paint-danger paint-icon" aria-label={'Remove mapping ' + (i+1)}
          onClick={() => setRows(rows.filter(row => row.key !== r.key))}><Icon name="trash" size={18}/></button>
      </div>)}
      {rows.length < 100 && <button type="button" className="plain paint-link" onClick={() => setRows([...rows,newRow()])}><Icon name="plus" size={16}/> Add another color</button>}
    </fieldset>
    <Actions busy={busy} close={close} text="Save colors"/>
  </form>
}

function CardActions({name, edit, remove, busy}) {
  return <div className="paint-card-actions">
    <button type="button" className="paint-icon" aria-label={'Edit ' + name} disabled={busy} onClick={edit}><Icon name="edit" size={18}/></button>
    <button type="button" className="paint-icon paint-danger" aria-label={'Delete ' + name} disabled={busy} onClick={remove}><Icon name="trash" size={18}/></button>
  </div>
}

function RoomCard({room, paints, start, confirm, busy}) {
  const meta = [room.floorLabel, room.areaSqFt != null && room.areaSqFt + ' sq ft', room.ceilingFt != null && room.ceilingFt + ' ft ceiling'].filter(Boolean)
  return <article className="hd-card paint-card">
    <div className="paint-card-head">
      <div><h3>{room.name}</h3>{!!meta.length && <p>{meta.join(' · ')}</p>}</div>
      <CardActions name={room.name} edit={() => start('room',room)} remove={() => confirm('room',room)} busy={busy}/>
    </div>
    {room.colors?.length ? <div className="paint-surface-list">{room.colors.map(c => {
      const p = paints.find(p => p.id === c.paintId)
      return <div key={c.id}>
        <span>{c.surface}{c.surfaceLabel ? ' · '+c.surfaceLabel : ''}</span>
        <span>{p?.nickname || 'Unavailable paint'}</span>
      </div>
    })}</div> : <p className="paint-empty-maps">No colors mapped yet.</p>}
    <button className="paint-map-button" disabled={busy} onClick={() => start('map',room)}>
      <Icon name="palette" size={16}/> Map colors
    </button>
  </article>
}

function Gallery({paint, houseId, submit, confirm, busy}) {
  const input = useRef(null)
  const [localError,setLocalError] = useState('')
  const photos = paint.photos || []
  async function add(e) {
    const files = [...e.target.files]
    e.target.value = ''
    if (!files.length) return
    setLocalError('')
    if (photos.length + files.length > MAX_ATTACHMENTS) {setLocalError('Choose up to 10 photos per paint.'); return}
    if (files.some(f => !['image/jpeg','image/png'].includes(f.type) || f.size === 0 || f.size > MAX_ATTACHMENT_BYTES)) {
      setLocalError('Choose non-empty JPG or PNG photos up to 5 MB each.'); return
    }
    const data = new FormData()
    files.forEach(f => data.append('photos', f))
    await submit('paint/'+paint.id+'/photos', data, false)
  }
  return <div className="paint-gallery">
    <input type="file" ref={input} hidden multiple accept="image/jpeg,image/png" aria-label={'Add photos for '+paint.nickname} onChange={add}/>
    <div className="attachment-tiles">
      {photos.map(photo => {
        const url = 'api/paint/'+paint.id+'/photos/'+photo.id+'?houseId='+houseId
        return <div className="attachment-tile" key={photo.id} title={photo.fileName}>
          <AttachmentPreviewButton className="attachment-preview" href={url} name={photo.fileName} image>
            <img src={url} alt={photo.fileName} loading="lazy"/>
          </AttachmentPreviewButton>
          <button className="attachment-remove" type="button" disabled={busy} aria-label={'Remove '+photo.fileName}
            onClick={() => confirm('photo',paint,photo)}>×</button>
          <div className="paint-attachment-caption">
            <small>{photo.fileName}</small>
            <AttachmentDownload href={url} name={photo.fileName} />
          </div>
        </div>
      })}
      {photos.length < MAX_ATTACHMENTS && <button type="button" className="attachment-add" disabled={busy} onClick={() => input.current.click()}>
        <Icon name="image" size={22}/><span>Add</span>
      </button>}
    </div>
    <small>Photos · JPG or PNG · up to 5 MB each · {photos.length}/{MAX_ATTACHMENTS}</small>
    {localError && <p className="error" role="alert">{localError}</p>}
  </div>
}

function PaintCard({paint, houseId, start, confirm, submit, busy}) {
  const spec = [paint.brand, paint.colorName].filter(Boolean).join(' ')
  return <article className="hd-card paint-card">
    <div className="paint-card-head">
      <div><h3>{paint.nickname}</h3>
        {(spec || paint.colorCode) && <p>{[spec, paint.colorCode && '('+paint.colorCode+')'].filter(Boolean).join(' ')}</p>}
        {paint.finish && <p>{paint.finish}</p>}
      </div>
      <CardActions name={paint.nickname} edit={() => start('paint',paint)} remove={() => confirm('paint',paint)} busy={busy}/>
    </div>
    {paint.notes && <p className="note paint-notes">{paint.notes}</p>}
    <Gallery paint={paint} houseId={houseId} submit={submit} confirm={confirm} busy={busy}/>
  </article>
}

export default function PaintPage({data, go, submit, busy, error, clearError}) {
  const [tab,setTab] = useState('Rooms')
  const [editor,setEditor] = useState(null)
  const [deletion,setDeletion] = useState(null)
  const rooms = data.rooms || [], paints = data.paints || []
  const start = (type,item={}) => {clearError(); setEditor({type,item})}
  const close = () => {clearError(); setEditor(null)}
  const confirm = (type,item,photo) => {clearError(); setDeletion({type,item,photo})}
  const closeDelete = () => {clearError(); setDeletion(null)}
  function changeTab(next) {close(); setTab(next)}
  async function perform(path,body,closeForm=true) {
    const ok = await submit(path,body)
    if (ok && closeForm) setEditor(null)
    return ok
  }
  const addPaint = () => {changeTab('Paints'); start('paint')}
  function renderEditor() {
    if (!editor) return null
    const props = {item:editor.item, submit:perform, busy, close}
    if (editor.type === 'room') return <RoomEditor key={'room/'+editor.item.id} {...props}/>
    if (editor.type === 'paint') return <PaintEditor key={'paint/'+editor.item.id} {...props}/>
    return <MapEditor key={'map/'+editor.item.id} room={editor.item} paints={paints} submit={perform} busy={busy} close={close} addPaint={addPaint}/>
  }
  return <div className="hd paint-page">
    <button className="plain hd-back" onClick={() => go('Overview')}><Icon name="back" size={16}/>{data.home.name}</button>
    <div className="hd-top">
      <div><h1>Colors &amp; paint</h1><p>{data.home.address || data.home.name}</p></div>
      <div className="hd-actions"><button className="primary" disabled={busy} onClick={() => start(tab === 'Rooms' ? 'room' : 'paint')}>
        <Icon name="plus" size={16}/> Add a {tab === 'Rooms' ? 'room' : 'paint'}
      </button></div>
    </div>
    <div className="paint-tabs" role="group" aria-label="Colors and paint sections">
      <button aria-pressed={tab==='Rooms'} disabled={busy} onClick={() => changeTab('Rooms')}>Rooms ({rooms.length})</button>
      <button aria-pressed={tab==='Paints'} disabled={busy} onClick={() => changeTab('Paints')}>Paints ({paints.length})</button>
    </div>
    {error && !deletion && <p className="error" role="alert">{error}</p>}
    <div className="paint-list">
      {editor && !editor.item.id && renderEditor()}
      {tab === 'Rooms' ? <>
        {rooms.map(room => editor?.item.id === room.id && ['room','map'].includes(editor.type) ?
          <div key={room.id}>{renderEditor()}</div> :
          <RoomCard key={room.id} room={room} paints={paints} start={start} confirm={confirm} busy={busy}/>)}
        {!rooms.length && !editor && <p className="hd-card hd-empty">No rooms yet. Add a room to map its colors.</p>}
      </> : <>
        {paints.map(paint => editor?.item.id === paint.id && editor.type === 'paint' ?
          <div key={paint.id}>{renderEditor()}</div> :
          <PaintCard key={paint.id} paint={paint} houseId={data.home.id} start={start} confirm={confirm} submit={perform} busy={busy}/>)}
        {!paints.length && !editor && <p className="hd-card hd-empty">No paints yet. Add a paint to build your color catalog.</p>}
      </>}
    </div>
    {deletion && <Dialog title={'Delete '+deletion.type} close={closeDelete} busy={busy} error={error} submitText="Delete" destructive
      onSave={async () => {
        const {type,item,photo} = deletion
        const path = type==='room' ? 'paint-room/'+item.id+'/delete' : 'paint/'+item.id+(type==='photo' ? '/photos/'+photo.id+'/delete' : '/delete')
        if (await perform(path,{},false)) setDeletion(null)
      }}>
      <p>{deletion.type==='room' ? 'Delete '+deletion.item.name+' and all its color mappings? Your paints will remain.' :
        deletion.type==='paint' ? 'Delete '+deletion.item.nickname+' and its photos? Paints mapped to rooms must be unmapped first.' :
        'Remove '+deletion.photo.fileName+' from this paint?'}</p>
    </Dialog>}
  </div>
}
