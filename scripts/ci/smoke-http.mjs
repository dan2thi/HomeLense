import assert from 'node:assert/strict'
import { setTimeout } from 'node:timers/promises'

const [address, phase] = process.argv.slice(2)
const endpoint = new URL(address)
assert.equal(endpoint.hostname, '127.0.0.1', 'Use the disposable loopback test instance')
assert.ok(phase === 'create' || phase === 'verify', 'Choose create or verify')

const fetchApp = (path, options) => fetch(new URL(path, endpoint), {
  ...options,
  signal: AbortSignal.timeout(3000),
})
let homes
for (let attempt = 0; attempt < 90; attempt++) {
  const response = await fetchApp('/api/homes').catch(() => null)
  if (response?.ok) {
    homes = await response.json()
    break
  }
  await setTimeout(2000)
}
assert.ok(Array.isArray(homes), 'HomeLense never served a home snapshot')

const name = 'Container smoke test'
if (phase === 'create') {
  assert.deepEqual(homes, [], 'The smoke test requires a fresh database')
  const page = await fetchApp('/')
  assert.equal(page.status, 200, 'The container should serve the UI')
  const bundle = (await page.text()).match(/<script[^>]+src="(\.\/assets\/[^"]+)"/)?.[1]
  assert.ok(bundle, 'Expected a relative URL for the frontend bundle')
  assert.equal((await fetchApp(bundle)).status, 200, 'The packaged frontend bundle should load')

  const options = {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ name, address: '123 Example Street', yearBuilt: 2000, zone: 'America/Regina' }),
  }
  assert.equal((await fetchApp('/api/homes', options)).status, 403, 'Expected write header enforcement')
  options.headers['X-HomeLense'] = '1'
  const saved = await fetchApp('/api/homes', options)
  assert.ok(saved.ok, `Expected the test home to save: ${await saved.text()}`)
  console.log('Fresh database, packaged frontend, and test write verified.')
} else {
  assert.deepEqual(homes.map(({ home }) => home.name), [name])
  console.log('Test home persisted after restart.')
}
