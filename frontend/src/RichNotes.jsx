import { lazy, Suspense, useLayoutEffect, useRef, useState } from 'react'
import { DOMSerializer } from 'prosemirror-model'
import { noteDocument, schema } from './noteFormatting'
import './richNotes.css'

const NotesEditor = lazy(() => import('./NotesEditor'))
const serializer = DOMSerializer.fromSchema(schema)

export function RichNotes({ item, busy }) {
  const [value, setValue] = useState({ notes: item.notes || '', notesFormat: item.notesFormat })
  return (
    <div className="wide rich-notes">
      <Suspense fallback={<p role="status">Loading notes…</p>}>
        <NotesEditor item={item} busy={busy} onChange={setValue} />
      </Suspense>
      <input type="hidden" name="notes" value={value.notes} />
      <input type="hidden" name="notesFormat" value={value.notesFormat || ''} />
      {value.notes.length > 10000 && <p className="error" role="alert">Keep notes within 10,000 characters.</p>}
    </div>
  )
}

export function NotesPreview({ item, className = '' }) {
  const host = useRef(null)
  useLayoutEffect(() => {
    if (!host.current) return
    const doc = noteDocument(item.notes, item.notesFormat)
    host.current.replaceChildren(serializer.serializeFragment(doc.content))
  }, [item.notes, item.notesFormat])
  return item.notes ? <div className={'note notes-preview ' + className} ref={host} /> : null
}
