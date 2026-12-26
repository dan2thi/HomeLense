import { createContext, useContext, useEffect, useLayoutEffect, useRef, useState } from 'react'
import { createPortal } from 'react-dom'
import Icon from './Icon'
import './attachmentPreview.css'

const PreviewContext = createContext(null)

export function AttachmentPreviewProvider({ children }) {
  const [file, setFile] = useState(null)
  return (
    <PreviewContext.Provider value={setFile}>
      {children}
      {file && createPortal(
        <PreviewDrawer key={file.href} file={file} close={() => setFile(null)} />, document.body
      )}
    </PreviewContext.Provider>
  )
}

export function AttachmentPreviewButton({ href, name, image = false, className = 'attachment-name', children }) {
  const open = useContext(PreviewContext)
  return (
    <button className={className} type="button" aria-haspopup="dialog" aria-label={'Preview ' + name}
      onClick={() => open({ href, name, image })}>
      {children ?? name}
    </button>
  )
}

export function AttachmentDownload({ href, name }) {
  return (
    <a className="attachment-download" href={href} download={name}
      aria-label={'Download ' + name} title={'Download ' + name}>
      <Icon name="download" size={16} />
    </a>
  )
}

export function AttachmentLink({ href, name }) {
  return (
    <span className="attachment-link">
      <AttachmentPreviewButton href={href} name={name} />
      <AttachmentDownload href={href} name={name} />
    </span>
  )
}

function PreviewDrawer({ file, close }) {
  const dialog = useRef(null)
  const pressedBackdrop = useRef(false)
  const [page, setPage] = useState(1)
  const [result, setResult] = useState(null)
  const [pages, setPages] = useState(1)
  const [imageError, setImageError] = useState(false)
  const current = result?.page === page ? result : null
  const src = file.image ? file.href : current?.src
  const error = imageError ? 'This image could not be previewed.' : current?.error

  useLayoutEffect(() => {
    const drawer = dialog.current
    drawer.showModal()
    return () => drawer.close()
  }, [])

  useEffect(() => {
    if (file.image) return
    const controller = new AbortController()
    let objectUrl
    async function load() {
      try {
        const url = new URL(file.href, document.baseURI)
        url.searchParams.set('previewPage', page)
        const response = await fetch(url, { signal: controller.signal, cache: 'no-store' })
        if (!response.ok) {
          const details = await response.json().catch(() => ({}))
          throw new Error(details.message || 'Unable to load this preview.')
        }
        const image = await response.blob()
        if (controller.signal.aborted) return
        objectUrl = URL.createObjectURL(image)
        setPages(Number(response.headers.get('X-Preview-Pages')) || 1)
        setResult({ page, src: objectUrl })
      } catch (err) {
        if (!controller.signal.aborted) setResult({ page, error: err.message })
      }
    }
    load()
    return () => {
      controller.abort()
      if (objectUrl) URL.revokeObjectURL(objectUrl)
    }
  }, [file, page])

  function changePage(nextPage) {
    setImageError(false)
    setResult(null)
    setPage(nextPage)
  }

  function isBackdrop(event) {
    if (event.target !== event.currentTarget) return false
    const bounds = event.currentTarget.getBoundingClientRect()
    return event.clientX < bounds.left || event.clientX > bounds.right ||
      event.clientY < bounds.top || event.clientY > bounds.bottom
  }

  return (
    <dialog ref={dialog} className="attachment-drawer" aria-label={'Preview ' + file.name}
      onPointerDown={event => { pressedBackdrop.current = isBackdrop(event) }}
      onPointerCancel={() => { pressedBackdrop.current = false }}
      onClick={event => {
        const dismiss = pressedBackdrop.current && isBackdrop(event)
        pressedBackdrop.current = false
        if (dismiss) close()
      }}
      onCancel={event => { event.preventDefault(); close() }}>
      <div className="attachment-drawer-heading">
        <h2>{file.name}</h2>
        <AttachmentDownload href={file.href} name={file.name} />
        <button type="button" onClick={close} autoFocus>Close</button>
      </div>
      {pages > 1 && (
        <div className="attachment-page-controls" aria-label="PDF pages" role="group">
          <button type="button" disabled={page <= 1} onClick={() => changePage(page - 1)}>Previous</button>
          <span aria-live="polite">Page {page} of {pages}</span>
          <button type="button" disabled={page >= pages} onClick={() => changePage(page + 1)}>Next</button>
        </div>
      )}
      <div className="attachment-drawer-content" aria-busy={!src && !error}>
        {error ? <p className="error" role="alert">{error}</p> :
          src ? <img src={src} alt={pages > 1 ? `${file.name}, page ${page}` : file.name}
            onError={() => setImageError(true)} /> : <p role="status">Loading preview…</p>}
      </div>
    </dialog>
  )
}
