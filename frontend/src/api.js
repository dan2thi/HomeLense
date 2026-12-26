// Keep URLs relative so Home Assistant can mount the app under its ingress prefix.
export async function loadHomes() {
  const response = await fetch('api/homes', { cache: 'no-store' })
  if (!response.ok) throw Error('Cannot load your homes and vehicles. Check the server and refresh.')
  return response.json()
}

export async function loadSampleTasks(list, signal) {
  const response = await fetch('api/sample-tasks?' + new URLSearchParams({ list }), { cache: 'no-store', signal })
  if (!response.ok) throw Error('Cannot load this task list. Check the server and refresh.')
  return response.json()
}

export async function save(path, body, home) {
  const deleting = path === 'deleteHome'
  const query =
    !home ? '' : '?' + new URLSearchParams({ houseId: home.id, rev: home.revision })
  const multipart = body instanceof FormData
  if (multipart) {
    const files = [...body.getAll('file'), ...body.getAll('attachments'), ...body.getAll('photos')].filter(file => file instanceof File)
    if (files.length > 10) throw Error('Choose up to 10 attachments.')
    if (files.some(file => file.size > 5 * 1024 * 1024))
      throw Error('Choose files up to 5 MB each.')
  }
  const headers = { 'X-HomeLense': '1' }
  if (!multipart) headers['Content-Type'] = 'application/json'
  const response = await fetch('api/' + (deleting ? 'homes/' + home.id : path) + query, {
    method: deleting ? 'DELETE' : 'POST',
    headers,
    body: multipart ? body : JSON.stringify(body),
  })
  if (response.status === 409) throw Error('Another edit was saved. Refresh and try again.')
  if (response.status === 413) throw Error('Choose up to 10 files, up to 5 MB each.')
  if (!response.ok)
    throw Error(
      (await response.json().catch(() => ({}))).message || 'Unable to save. Check your entries.'
    )
}

export async function previewUtilityBill(file, home) {
  if (!file || file.size === 0 || file.size > 5 * 1024 * 1024) throw Error('Choose a PDF up to 5 MB.')
  const data = new FormData()
  data.append('file', file)
  const response = await fetch('api/utility/preview?' + new URLSearchParams({ houseId: home.id }), {
    method: 'POST', headers: { 'X-HomeLense': '1' }, body: data
  })
  if (!response.ok) throw Error((await response.json().catch(() => ({}))).message || 'Could not read this bill. Enter the details manually.')
  return response.json()
}
