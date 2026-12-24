import test from 'node:test'
import assert from 'node:assert/strict'
import { noteDocument, serializeNotes, schema, webUrl } from '../src/noteFormatting.js'
import { EditorState, TextSelection } from 'prosemirror-state'
import { wrapInList, liftListItem } from 'prosemirror-schema-list'

test('legacy task notes stay literal, including markup, blanks and indentation', () => {
  const text = '<b>before</b>\r\n\r\n  inspect\n'
  const doc = noteDocument(text, null)
  assert.equal(doc.firstChild.firstChild.marks.length, 0)
  assert.deepEqual(serializeNotes(doc), { notes: '<b>before</b>\n\n  inspect\n', notesFormat: null })
  assert.deepEqual(serializeNotes(noteDocument('', null)), { notes: '', notesFormat: null })
})

test('all three marks can overlap across multiline task notes and survive a round trip', () => {
  const notes = 'Check 🔧\n\nFinish'
  const notesFormat = '1122407700444433'
  const doc = noteDocument(notes, notesFormat)
  assert.deepEqual(doc.firstChild.lastChild.marks.map(mark => mark.type.name), ['bold', 'italic', 'underline'])
  assert.deepEqual(serializeNotes(doc), { notes, notesFormat })
})

test('list type, item boundaries, and link ranges survive overlapping marks and blank lines', () => {
  const notes = 'Steps\nA\nB\n\nManual\nParts'
  const notesFormat = JSON.stringify({
    marks: '0'.repeat(11) + '112447' + '0'.repeat(6),
    lists: '-bb-nn',
    links: [{ from: 11, to: 17, href: 'https://example.org/manual' }],
  })
  const doc = noteDocument(notes, notesFormat)
  doc.check()
  assert.equal(doc.child(1).type, schema.nodes.bulletList)
  assert.equal(doc.child(1).childCount, 2)
  assert.equal(doc.lastChild.type, schema.nodes.orderedList)
  assert.equal(doc.lastChild.firstChild.textContent, 'Manual')
  assert.deepEqual(serializeNotes(doc), { notes, notesFormat })
})

test('explicitly null link data leaves the list intact', () => {
  const doc = noteDocument('Check', JSON.stringify({ lists: 'b', links: null }))
  assert.deepEqual(serializeNotes(doc), { notes: 'Check', notesFormat: '{"lists":"b"}' })
})

test('multiple selected paragraphs can become one list and be unwrapped', () => {
  const doc = noteDocument('First\nSecond')
  let state = EditorState.create({ doc, selection: TextSelection.create(doc, 1, doc.content.size - 1) })
  const dispatch = tr => { state = state.apply(tr) }
  assert.ok(wrapInList(schema.nodes.orderedList)(state, dispatch))
  assert.equal(state.doc.firstChild.childCount, 2)
  assert.ok(liftListItem(schema.nodes.listItem)(state, dispatch))
  assert.ok(state.doc.eq(doc))
})

test('only web links can be inserted or restored', () => {
  assert.equal(webUrl('https://example.org/a b'), 'https://example.org/a%20b')
  for (const href of ['javascript:alert(1)', 'data:text/html,x', '/local', 'invalid']) {
    assert.equal(webUrl(href), null)
    const doc = noteDocument('Open', JSON.stringify({ links: [{ from: 0, to: 4, href }] }))
    assert.equal(serializeNotes(doc).notesFormat, null)
  }
})
