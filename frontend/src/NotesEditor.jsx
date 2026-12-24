import { useId, useLayoutEffect, useRef, useState } from 'react'
import { baseKeymap, chainCommands, splitBlock, toggleMark } from 'prosemirror-commands'
import { liftListItem, splitListItem, wrapInList } from 'prosemirror-schema-list'
import { history, redo, undo } from 'prosemirror-history'
import { keymap } from 'prosemirror-keymap'
import { EditorState, TextSelection } from 'prosemirror-state'
import { EditorView } from 'prosemirror-view'
import { formats, noteDocument, schema, serializeNotes } from './noteFormatting'
import 'prosemirror-view/style/prosemirror.css'
import NoteLinkDialog from './NoteLinkDialog'
import Icon from './Icon'

const lists = [
  { type: schema.nodes.bulletList, icon: 'bullets', label: 'Bulleted list' },
  { type: schema.nodes.orderedList, icon: 'numbers', label: 'Numbered list' },
]

function toggleList(view, type) {
  const { state, dispatch } = view
  const { $from } = state.selection
  const block = $from.node(1)
  if (block?.type === type) {
    liftListItem(schema.nodes.listItem)(state, dispatch)
  } else if (block && !block.isTextblock) {
    dispatch(state.tr.setNodeMarkup($from.before(1), type))
  } else {
    wrapInList(type)(state, dispatch)
  }
  view.focus()
}

// A cursor anywhere inside a link edits its full range, including differently styled runs.
function selectedLink(state) {
  const { from, to, $from, empty } = state.selection
  const type = schema.marks.link
  if (!empty) {
    let href = ''
    state.doc.nodesBetween(from, to, node => {
      href ||= type.isInSet(node.marks)?.attrs.href || ''
    })
    return { from, to, href }
  }
  const parent = $from.parent
  const after = parent.childAfter($from.parentOffset)
  const found = after.node && type.isInSet(after.node.marks) ? after : parent.childBefore($from.parentOffset)
  const mark = found.node && type.isInSet(found.node.marks)
  if (!mark) return { from, to, href: '' }
  let start = $from.start() + found.offset
  let end = start + found.node.nodeSize
  for (let i = found.index - 1; i >= 0 && mark.isInSet(parent.child(i).marks); i--) start -= parent.child(i).nodeSize
  for (let i = found.index + 1; i < parent.childCount && mark.isInSet(parent.child(i).marks); i++) end += parent.child(i).nodeSize
  return { from: start, to: end, href: mark.attrs.href }
}

const shortcuts = {
  'Mod-z': undo,
  'Mod-y': redo,
  'Mod-Shift-z': redo,
  Enter: chainCommands(splitListItem(schema.nodes.listItem), baseKeymap.Enter),
  'Shift-Enter': splitBlock,
}
for (const { key, name } of formats) shortcuts['Mod-' + key] = toggleMark(schema.marks[name])

function activeFormats(state) {
  const { empty, $from, from, to } = state.selection
  let active = 0
  for (const { name, bit } of formats) {
    const mark = schema.marks[name]
    const selected = empty
      ? mark.isInSet(state.storedMarks || $from.marks())
      : state.doc.rangeHasMark(from, to, mark)
    if (selected) active |= bit
  }
  return { marks: active, list: $from.node(1)?.type, link: !!selectedLink(state).href }
}

export default function NotesEditor({ item, busy, onChange }) {
  const labelId = useId()
  const host = useRef(null)
  const editor = useRef(null)
  const [active, setActive] = useState({})
  const [link, setLink] = useState(null)

  useLayoutEffect(() => {
    const state = EditorState.create({
      doc: noteDocument(item.notes || '', item.notesFormat),
      plugins: [history(), keymap({
        ...shortcuts,
        'Mod-k': state => {
          setLink(selectedLink(state))
          return true
        },
      }), keymap(baseKeymap)],
    })
    const view = new EditorView(host.current, {
      state,
      attributes: { role: 'textbox', 'aria-multiline': 'true', 'aria-labelledby': labelId },
      dispatchTransaction(transaction) {
        const next = view.state.apply(transaction)
        view.updateState(next)
        setActive(activeFormats(next))
        if (transaction.docChanged) onChange(serializeNotes(next.doc))
      },
    })
    editor.current = view
    setActive(activeFormats(state))
    return () => view.destroy()
  }, [labelId, item.notes, item.notesFormat, onChange])

  useLayoutEffect(() => {
    editor.current.setProps({ editable: () => !busy })
  }, [busy])

  function toggle(key) {
    const view = editor.current
    shortcuts['Mod-' + key](view.state, view.dispatch)
    view.focus()
  }

  function closeLink() {
    setLink(null)
    editor.current.focus()
  }

  function applyLink(href, label) {
    const view = editor.current
    const { from, to } = link
    const tr = view.state.tr
    if (from === to) tr.insertText(label, from)
    const end = from === to ? from + label.length : to
    tr.removeMark(from, end, schema.marks.link)
    if (href) tr.addMark(from, end, schema.mark('link', { href }))
    tr.setSelection(TextSelection.near(tr.doc.resolve(end)))
    view.dispatch(tr.scrollIntoView())
    closeLink()
  }

  return (
    <>
      <span id={labelId}>Notes</span>
      <div className="notes-box">
        <div className="notes-tools" role="group" aria-label="Notes formatting">
          {formats.map(({ label, key, bit }) => (
            <button key={key} type="button" aria-label={label} title={label}
              aria-pressed={!!(active.marks & bit)} disabled={busy}
              onMouseDown={event => event.preventDefault()} onClick={() => toggle(key)}>
              {key.toUpperCase()}
            </button>
          ))}
          {lists.map(({ type, icon, label }) => (
            <button key={icon} type="button" aria-label={label} title={label} disabled={busy}
              aria-pressed={active.list === type} onMouseDown={event => event.preventDefault()}
              onClick={() => toggleList(editor.current, type)}>
              <Icon name={icon} />
            </button>
          ))}
          <button type="button" aria-label="Link" title="Link" aria-pressed={active.link} disabled={busy}
            onMouseDown={event => event.preventDefault()} onClick={() => setLink(selectedLink(editor.current.state))}>
            <Icon name="link" />
          </button>
        </div>
        <div ref={host} />
      </div>
      {link && <NoteLinkDialog link={link} close={closeLink} apply={applyLink} />}
    </>
  )
}
