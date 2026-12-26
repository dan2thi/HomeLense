import { useEffect, useRef, useState } from 'react'
import Icon from './Icon'
import { AttachmentLink } from './AttachmentPreview'

export const MAX_ATTACHMENTS = 10
export const MAX_ATTACHMENT_BYTES = 5 * 1024 * 1024
const types = ['application/pdf', 'image/jpeg', 'image/png']

export function RecordAttachmentLinks({ record, houseId }) {
  if (!record.fileName && !record.attachments?.length) return null
  const base = 'api/record/' + record.id + '/file'
  const query = '?' + new URLSearchParams({ houseId })
  return (
    <div className="history-attachments">
      {record.fileName && <AttachmentLink href={base + query} name={record.fileName} />}
      {record.attachments?.map(file => (
        <AttachmentLink key={file.id} href={base + '/' + file.id + query} name={file.fileName} />
      ))}
    </div>
  )
}

function Preview({ file }) {
  const [src, setSrc] = useState('')
  useEffect(() => {
    if (!file.type.startsWith('image/')) return
    const reader = new FileReader()
    reader.onload = () => setSrc(reader.result)
    reader.readAsDataURL(file)
    return () => { if (reader.readyState === FileReader.LOADING) reader.abort() }
  }, [file])
  if (src) return <img src={src} alt="" />
  return <span className="attachment-placeholder">
    {file.type === 'application/pdf' ? 'PDF' : <Icon name="image" size={28}/>}
  </span>
}

export default function AttachmentPicker({
  items, setItems, busy, groupIcon = false, photosOnly = groupIcon, limit = groupIcon ? 1 : MAX_ATTACHMENTS,
}) {
  const input = useRef(null)
  const sequence = useRef(0)
  const dragDepth = useRef(0)
  const [error, setError] = useState('')
  const [dragging, setDragging] = useState(false)
  const accepted = photosOnly ? types.slice(1) : types
  const fileLabel = photosOnly ? 'JPG or PNG' : 'PDF, JPG or PNG'
  function add(selected) {
    if (busy || !selected.length) return
    const errors = []
    const next = [...items]
    for (const file of selected) {
      if (!accepted.includes(file.type) || file.size === 0 || file.size > MAX_ATTACHMENT_BYTES) {
        errors.push(file.name + ': choose a non-empty ' + fileLabel + ' up to 5 MB.')
      } else if (next.length >= limit) {
        errors.push(groupIcon ? 'Choose one group icon.' : `You can add up to ${limit} ${limit === 1 ? 'file' : 'files'} here.`)
        break
      } else next.push({ id: ++sequence.current, file })
    }
    setItems(next)
    setError(errors.join(' '))
  }
  return (
    <fieldset className="wide attachment-picker" disabled={busy} data-dragging={dragging && !busy}
      onDragEnter={event => {
        if (!event.dataTransfer.types.includes('Files')) return
        event.preventDefault()
        dragDepth.current++
        setDragging(true)
      }}
      onDragOver={event => {
        if (!event.dataTransfer.types.includes('Files')) return
        event.preventDefault()
        event.dataTransfer.dropEffect = busy || items.length >= limit ? 'none' : 'copy'
      }}
      onDragLeave={() => {
        dragDepth.current = Math.max(0, dragDepth.current - 1)
        if (!dragDepth.current) setDragging(false)
      }}
      onDrop={event => {
        dragDepth.current = 0
        setDragging(false)
        if (!event.dataTransfer.files.length) return
        event.preventDefault()
        add(Array.from(event.dataTransfer.files))
      }}>
      <legend>{groupIcon ? 'Group icon' : photosOnly ? 'Photos' : 'Attachments'}</legend>
      <input ref={input} type="file" hidden multiple={!groupIcon} accept={accepted.join(',')}
        onChange={event => {
          add(Array.from(event.target.files || []))
          event.target.value = ''
        }} aria-label={groupIcon ? 'Choose icon' : photosOnly ? 'Choose photos' : 'Choose attachments'} />
      <div className="attachment-tiles">
        {items.map(({ id, file }) => (
          <div className="attachment-tile" key={id} title={file.name}>
            <div className="attachment-preview"><Preview file={file}/></div>
            <button type="button" className="attachment-remove" aria-label={'Remove ' + file.name}
              onClick={() => {
                setItems(items.filter(item => item.id !== id))
                setError('')
              }}>×</button>
            <small>{file.name}</small>
          </div>
        ))}
        {items.length < limit && (
          <button type="button" className="attachment-add" onClick={() => input.current.click()}>
            <Icon name={groupIcon ? 'image' : 'plus'} size={22}/><span>{groupIcon ? 'Choose icon' : 'Add'}</span>
          </button>
        )}
      </div>
      <small className="attachment-limits">{fileLabel} · up to 5 MB{!groupIcon && ` each · ${items.length}/${limit}`}
        {items.length < limit && (groupIcon ? ' · or drop an image here' : ' · or drop files here')}</small>
      {error && <p className="error" role="alert">{error}</p>}
    </fieldset>
  )
}
