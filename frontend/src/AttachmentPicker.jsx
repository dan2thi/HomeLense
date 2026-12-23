import { useEffect, useRef, useState } from 'react'
import Icon from './Icon'

export const MAX_ATTACHMENTS = 10
export const MAX_ATTACHMENT_BYTES = 5 * 1024 * 1024
const types = ['application/pdf', 'image/jpeg', 'image/png']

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
  const [error, setError] = useState('')
  function add(event) {
    const selected = Array.from(event.target.files || [])
    event.target.value = ''
    if (!selected.length) return
    const errors = []
    const next = [...items]
    for (const file of selected) {
      if (!(photosOnly ? types.slice(1) : types).includes(file.type) || file.size === 0 || file.size > MAX_ATTACHMENT_BYTES) {
        errors.push(file.name + ': choose a non-empty ' + (photosOnly ? 'JPG or PNG' : 'PDF, JPG or PNG') + ' up to 5 MB.')
      } else if (next.length >= limit) {
        errors.push(photosOnly ? 'Up to 10 photos per paint.' : 'Up to 10 attachments per maintenance log.')
        break
      } else next.push({ id: ++sequence.current, file })
    }
    setItems(next)
    setError(errors.join(' '))
  }
  return (
    <fieldset className="wide attachment-picker" disabled={busy}>
      <legend>{groupIcon ? 'Group icon' : photosOnly ? 'Photos' : 'Attachments'}</legend>
      <input ref={input} type="file" hidden multiple={!groupIcon} accept={photosOnly ? "image/jpeg,image/png" : "application/pdf,image/jpeg,image/png"}
        onChange={add} aria-label={groupIcon ? 'Choose icon' : photosOnly ? 'Choose photos' : 'Choose attachments'} />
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
      <small className="attachment-limits">{photosOnly ? 'JPG or PNG' : 'PDF, JPG or PNG'} · up to 5 MB{!groupIcon && ` each · ${items.length}/${limit}`}</small>
      {error && <p className="error" role="alert">{error}</p>}
    </fieldset>
  )
}
