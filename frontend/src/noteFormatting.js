import { Schema } from 'prosemirror-model'
import { bulletList, orderedList, listItem } from 'prosemirror-schema-list'

export const formats = [
  { name: 'bold', label: 'Bold', key: 'b', bit: 1 },
  { name: 'italic', label: 'Italic', key: 'i', bit: 2 },
  { name: 'underline', label: 'Underline', key: 'u', bit: 4 },
]

export function webUrl(value) {
  try {
    const url = new URL(value)
    if (['https:', 'http:'].includes(url.protocol) && url.href.length <= 2048) return url.href
  } catch {
    // A partial address is expected while typing.
  }
  return null
}

export const schema = new Schema({
  nodes: {
    doc: { content: 'block+' },
    paragraph: {
      group: 'block',
      content: 'text*',
      parseDOM: [{ tag: 'p' }, { tag: 'div' }],
      toDOM: () => ['p', 0],
    },
    bulletList: { ...bulletList, group: 'block', content: 'listItem+' },
    orderedList: { ...orderedList, group: 'block', content: 'listItem+' },
    listItem: { ...listItem, content: 'paragraph+' },
    text: {},
  },
  marks: {
    link: {
      attrs: { href: {} },
      inclusive: false,
      parseDOM: [{ tag: 'a[href]', getAttrs: el => {
        const href = webUrl(el.getAttribute('href'))
        return href ? { href } : false
      } }],
      toDOM: mark => ['a', { href: webUrl(mark.attrs.href), target: '_blank', rel: 'noopener noreferrer' }, 0],
    },
    bold: { parseDOM: [{ tag: 'b' }, { tag: 'strong' }], toDOM: () => ['b', 0] },
    italic: { parseDOM: [{ tag: 'i' }, { tag: 'em' }], toDOM: () => ['i', 0] },
    underline: { parseDOM: [{ tag: 'u' }], toDOM: () => ['u', 0] },
  },
})

// Plain notes have no metadata. V10 notes carry only the original mark digits.
function readStyles(format) {
  if (!format?.startsWith('{')) return { marks: format }
  try {
    return JSON.parse(format)
  } catch {
    return {}
  }
}

export function noteDocument(text, format) {
  const { marks, lists, links } = readStyles(format)
  const blocks = []
  let offset = 0
  let linkIndex = 0
  let list = null
  for (const [index, line] of text.split(/\r\n?|\n/).entries()) {
    const content = []
    const limit = offset + line.length
    while (offset < limit) {
      while (links?.[linkIndex]?.to <= offset) linkIndex++
      const link = links?.[linkIndex]
      const insideLink = link && link.from <= offset
      const boundary = insideLink ? link.to : link?.from ?? limit
      const mask = Number(marks?.[offset] || 0)
      const styles = formats.filter(f => mask & f.bit).map(f => schema.mark(f.name))
      if (insideLink && webUrl(link.href)) styles.push(schema.mark('link', { href: link.href }))
      let end = offset + 1
      while (end < limit && end < boundary && marks?.[end] === marks?.[offset]) end++
      content.push(schema.text(text.slice(offset, end), styles))
      offset = end
    }
    offset += text.startsWith('\r\n', limit) ? 2 : 1
    const paragraph = schema.node('paragraph', null, content)
    const kind = lists?.[index]
    if (kind === '+' && list) {
      list.items.at(-1).push(paragraph)
    } else if (kind === 'b' || kind === 'n') {
      if (list?.kind !== kind) {
        list = { kind, items: [] }
        blocks.push(list)
      }
      list.items.push([paragraph])
    } else {
      list = null
      blocks.push(paragraph)
    }
  }
  return schema.node('doc', null, blocks.map(block => block.items
    ? schema.node(block.kind === 'b' ? 'bulletList' : 'orderedList', null,
        block.items.map(lines => schema.node('listItem', null, lines)))
    : block))
}

export function serializeNotes(doc) {
  let notes = ''
  let marks = ''
  let lists = ''
  const links = []
  function appendLine(paragraph, kind) {
    if (lists.length) {
      notes += '\n'
      marks += '0'
    }
    lists += kind
    paragraph.forEach(node => {
      let mask = 0
      for (const { name, bit } of formats) {
        if (schema.marks[name].isInSet(node.marks)) mask |= bit
      }
      const href = schema.marks.link.isInSet(node.marks)?.attrs.href
      if (href) {
        const last = links.at(-1)
        const to = notes.length + node.text.length
        if (last?.href === href && last.to === notes.length) last.to = to
        else links.push({ from: notes.length, to, href })
      }
      notes += node.text
      marks += String(mask).repeat(node.text.length)
    })
  }
  doc.forEach(block => {
    if (block.isTextblock) appendLine(block, '-')
    else {
      const kind = block.type === schema.nodes.bulletList ? 'b' : 'n'
      block.forEach(item => item.forEach((line, offset) => appendLine(line, offset ? '+' : kind)))
    }
  })
  const styles = {}
  if (/[1-7]/.test(marks)) styles.marks = marks
  if (/[bn]/.test(lists)) styles.lists = lists
  if (links.length) styles.links = links
  return { notes, notesFormat: styles.lists || styles.links ? JSON.stringify(styles) : styles.marks ?? null }
}
