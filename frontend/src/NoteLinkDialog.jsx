import { useLayoutEffect, useRef, useState } from 'react'
import { createPortal } from 'react-dom'
import { webUrl } from './noteFormatting'

export default function NoteLinkDialog({ link, apply, close }) {
  const modal = useRef(null)
  const [error, setError] = useState('')
  useLayoutEffect(() => {
    const dialog = modal.current
    dialog.showModal()
    return () => dialog.close()
  }, [])

  function submit(event) {
    event.preventDefault()
    event.stopPropagation()
    const data = new FormData(event.currentTarget)
    const href = webUrl(data.get('url').trim())
    if (!href) return setError('Enter an HTTP or HTTPS address up to 2,048 characters.')
    apply(href, data.get('label')?.trim() || href)
  }

  const title = link.href ? 'Edit link' : 'Add link'
  // Keep the link form outside the enclosing task or appliance form.
  return createPortal(
    <dialog ref={modal} aria-label={title} onCancel={event => {
      event.preventDefault()
      event.stopPropagation()
      close()
    }}>
      <form onSubmit={submit}>
        <div className="line"><h2>{title}</h2></div>
        <div className="grid">
          <label className="wide">URL
            <input name="url" inputMode="url" placeholder="https://example.com" required
              maxLength={2048} defaultValue={link.href} />
          </label>
          {link.from === link.to && <label className="wide">Link text (optional)
            <input name="label" maxLength={10000} />
          </label>}
          {link.href && <a className="wide" href={link.href} target="_blank" rel="noopener noreferrer">Open link ↗</a>}
        </div>
        <div role="alert" className="error">{error}</div>
        <div className="actions space">
          <button className="primary">{link.href ? 'Update link' : 'Add link'}</button>
          {link.href && <button type="button" onClick={() => apply(null)}>Remove link</button>}
          <button type="button" onClick={close}>Cancel</button>
        </div>
      </form>
    </dialog>,
    document.body
  )
}
