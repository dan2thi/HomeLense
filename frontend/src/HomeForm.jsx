import { useRef, useState } from 'react'
import Icon from './Icon'
import { Dialog } from './Editor'
import DatePicker from './DatePicker'
import {
  propertyTypes,
  uncertain,
  yesNo,
  attributes,
  initialSettings,
  vehicleSettings,
  showRules,
} from './property'

function Card({ title, children }) {
  return (
    <fieldset aria-label={title} className="hcard">
      <h2>{title}</h2>
      {children}
    </fieldset>
  )
}

// Keep hidden choices while editing, but exclude them from saved attributes.
function visible(values) {
  const rules = showRules(values)
  const result = { ...values }
  for (const [rule, keys] of Object.entries({
    exterior: ['pool', 'crawl', 'humidifier', 'gutters', 'basement'],
    hasPoolSection: ['pool', 'poolBy', 'poolCompany'],
    hasCrawlSection: ['crawl', 'crawlType', 'dehumidifier'],
    pool: ['poolBy'],
    poolCompany: ['poolCompany'],
    yard: ['lawn', 'mulch', 'irrigation'],
    lawn: ['lawnBy'],
    lawnDIY: ['grass', 'watering', 'lastCut'],
    lawnCompany: ['lawnCompany', 'lawnWeeks', 'lawnCost', 'lastService'],
    mulch: ['bags', 'lastMulch'],
    crawl: ['crawlType', 'dehumidifier'],
    pestCompany: ['pestCompany'],
  }))
    if (!rules[rule]) for (const key of keys) delete result[key]
  return result
}

async function preparePhoto(file) {
  if (
    !['image/jpeg', 'image/png', 'image/webp'].includes(file.type) ||
    file.size > 15 * 1024 * 1024
  )
    throw Error('Choose a JPEG, PNG or WebP up to 15 MB.')
  const image = await createImageBitmap(file)
  try {
    const canvas = document.createElement('canvas')
    canvas.width = 800
    canvas.height = 500
    const ctx = canvas.getContext('2d'),
      scale = Math.max(800 / image.width, 500 / image.height)
    ctx.fillStyle = '#fff'
    ctx.fillRect(0, 0, 800, 500)
    ctx.drawImage(
      image,
      (800 - image.width * scale) / 2,
      (500 - image.height * scale) / 2,
      image.width * scale,
      image.height * scale
    )
    return canvas.toDataURL('image/jpeg', 0.82)
  } finally {
    image.close()
  }
}

function HomeFields({ v, field, today, update, change }) {
  const rules = showRules(v)
  const number = (name, label, step = 1, min = 0, max = 99999) =>
    field(name, label, { type: 'number', min, max, step })
  const when = (name, label) => (
    <DatePicker name={name} label={label} value={v[name]} today={today} max={today}
      onChange={date => update(name, date)} />
  )
  const toggle = (name, label) => (
    <label className="htoggle">
      <span>{label}</span>
      <input
        type="checkbox"
        role="switch"
        name={name}
        checked={!!v[name]}
        onChange={(e) => update(name, e.target.checked ? 'on' : undefined)}
      />
    </label>
  )
  const choice = (name, label, items = yesNo, style = 'pills') => (
    <fieldset className={'hradio ' + style}>
      <legend>{label}</legend>
      <div>
        {items.map((x) => (
          <label key={x}>
            <input type="radio" name={name} value={x} checked={v[name] === x} onChange={change} />
            <span>{x}</span>
          </label>
        ))}
      </div>
    </fieldset>
  )
  return (
    <>
      <Card title="The basics">
        {field('address', 'Address *', {
          required: true,
          pattern: '.*\\S.*',
          autoComplete: 'street-address',
          placeholder: '123 Main St, City, Province',
        })}
        <div className="hgrid">
          {field('nickname', 'Home nickname (optional)', {
            maxLength: 120,
            placeholder: 'Defaults to the address',
          })}
          {field('zone', 'Time zone', { required: true, maxLength: 100 })}
        </div>
        <div className="hgrid four">
          {field('yearBuilt', 'Year built *', {
            required: true,
            type: 'number',
            min: 1000,
            max: 2500,
          })}
          {number('sizeSqFt', 'Size (sq ft)', 0.01, 0, 10000000)}
          {number('bedrooms', 'Bedrooms')}
          {number('bathrooms', 'Bathrooms', 0.5)}
        </div>
        {choice('propertyType', 'Property type', propertyTypes, 'segmented')}
      </Card>
      <Card title="Systems">
        <div className="hgrid">
          {number('windows', 'Windows')}
          {number('hvac', 'HVAC systems')}
        </div>
      </Card>
      {rules.hasPoolSection && (
        <Card title="Pool">
          {toggle('pool', 'Does it have a pool?')}
          {rules.pool && choice('poolBy', 'Serviced by', ['DIY', 'Company'], 'segmented')}
          {rules.poolCompany && field('poolCompany', 'Pool company')}
        </Card>
      )}
      {rules.yard && (
        <>
          <Card title="Lawn">
            {toggle('lawn', 'Does it have a lawn?')}
            {rules.lawn && choice('lawnBy', 'Maintained by', ['DIY', 'Company'], 'segmented')}
            {rules.lawnDIY && (
              <div className="hgrid three">
                <label className="hfield">
                  Grass type
                  <select name="grass" value={v.grass || ''} onChange={change}>
                    <option value="">Select</option>
                    {[
                      'Bermuda',
                      'Zoysia',
                      'St. Augustine',
                      'Centipede',
                      'Kentucky Bluegrass',
                      'Tall Fescue',
                      'Perennial Ryegrass',
                      'Fine Fescue',
                    ].map((x) => (
                      <option key={x}>{x}</option>
                    ))}
                  </select>
                </label>
                {field('watering', 'Watering schedule')}
                {when('lastCut', 'Last cut')}
              </div>
            )}
            {rules.lawnCompany && (
              <div className="hgrid four">
                {field('lawnCompany', 'Company')}
                {number('lawnWeeks', 'Every (weeks)', 1, 1, 520)}
                {number('lawnCost', 'Last cost ($)', 0.01, 0, 99999999)}
                {when('lastService', 'Last service')}
              </div>
            )}
          </Card>
          <Card title="Mulch">
            {toggle('mulch', 'Does it have a mulch area?')}
            {rules.mulch && (
              <div className="hgrid">
                {number('bags', 'Last bags applied')}
                {when('lastMulch', 'Last date')}
              </div>
            )}
          </Card>
        </>
      )}
      {rules.hasCrawlSection && (
        <Card title="Crawl space">
          {toggle('crawl', 'Does it have a crawl space?')}
          {rules.crawl && (
            <>
              {choice(
                'crawlType',
                'Type',
                ['Encapsulated', 'Plastic barrier', 'Bare dirt'],
                'segmented'
              )}
              {toggle('dehumidifier', 'Has a dehumidifier')}
            </>
          )}
        </Card>
      )}
      <Card title="Other">
        {rules.exterior && toggle('humidifier', 'Whole-house humidifier?')}
        {toggle('pets', 'Do you have pets?')}
        {choice('pest', 'Pest control', ['None', 'DIY', 'Company'], 'segmented')}
        {rules.pestCompany && field('pestCompany', 'Pest control company')}
      </Card>
      <Card title="What the home has">
        {rules.exterior && choice('gutters', 'Does the home have gutters?')}
        {choice('fireplace', 'Is there a fireplace?', [
          'No fireplace',
          'Gas',
          'Wood-burning',
          uncertain,
        ])}
        {choice('cooling', 'How is the home cooled?', [
          'Central AC',
          'Heat pump',
          'Mini-split',
          'Evaporative (swamp) cooler',
          'None',
          uncertain,
        ])}
        {choice('heating', 'How is the home heated?', [
          'Gas furnace',
          'Heat pump',
          'Electric',
          'Boiler',
          'Oil',
          'None',
          uncertain,
        ])}
        {choice('softener', 'Is there a water softener?')}
        {rules.yard && choice('irrigation', 'Sprinklers or irrigation?')}
        {rules.exterior && choice('basement', 'Is there a basement?')}
      </Card>
    </>
  )
}

function VehicleBasics({ field }) {
  return (
    <Card title="The basics">
      <div className="hgrid">
        {field('make', 'Make *', { required: true, pattern: '.*\\S.*', maxLength: 50 })}
        {field('model', 'Model *', { required: true, pattern: '.*\\S.*', maxLength: 60 })}
      </div>
      <div className="hgrid three">
        {field('year', 'Year *', { type: 'number', required: true, min: 1886, max: 2500 })}
        {field('color', 'Color', { maxLength: 60 })}
        {field('licensePlate', 'License plate number', { maxLength: 32 })}
      </div>
      <div className="hgrid">
        {field('nickname', 'Vehicle nickname (optional)', {
          maxLength: 120, placeholder: 'Defaults to year, make and model',
        })}
        {field('zone', 'Time zone', { required: true, maxLength: 100 })}
      </div>
    </Card>
  )
}

export default function HomeForm({ data, vehicle, cancel, submit, busy, error }) {
  const { home, today } = data
  const type = vehicle ? 'vehicle' : 'home'
  const [values, setValues] = useState(() => vehicle ? vehicleSettings(home) : initialSettings(home))
  const [photo, setPhoto] = useState(home.coverPhoto || '')
  const [processing, setProcessing] = useState(false)
  const [photoError, setPhotoError] = useState('')
  const [deleting, setDeleting] = useState(false)
  const picker = useRef(null)
  const v = vehicle ? values : visible(values)
  const update = (key, value) => setValues((old) => ({ ...old, [key]: value }))
  const change = (e) => update(e.target.name, e.target.value)
  const field = (name, label, props = {}) => (
    <label className="hfield">
      {label}
      <input name={name} value={v[name] ?? ''} onChange={change} maxLength={200} {...props} />
    </label>
  )
  async function upload(e) {
    const file = e.target.files?.[0]
    if (!file) return
    e.target.value = ''
    setProcessing(true)
    setPhotoError('')
    try {
      setPhoto(await preparePhoto(file))
    } catch (err) {
      setPhotoError(err.message)
    } finally {
      setProcessing(false)
    }
  }
  function save(e) {
    e.preventDefault()
    if (busy || processing) return
    if (vehicle) {
      submit(home.id ? 'vehicle' : 'vehicles', {
        ...v, year: Number(v.year), zone: v.zone.trim(), coverPhoto: photo,
      })
      return
    }
    const address = v.address.trim()
    submit(home.id ? 'home' : 'homes', {
      name: v.nickname?.trim() || address.slice(0, 120),
      address,
      zone: v.zone.trim(),
      yearBuilt: Number(v.yearBuilt),
      propertyType: v.propertyType,
      details: v.details,
      attributes: Object.fromEntries(attributes.filter((k) => v[k] != null).map((k) => [k, v[k]])),
      coverPhoto: photo,
    })
  }
  return (
    <>
      <button className="hback" onClick={cancel}>
        <Icon name="back" size={17} />
        Back
      </button>
      <div className="hintro">
        <h1>{home.id ? 'Edit' : 'Add'} a {type}</h1>
      </div>
      <form id="first" className="house-form" onSubmit={save}>
        <Card title="Cover photo">
          <div className="photo-row">
            <div id="coverBox">
              {photo ? <img alt={vehicle ? 'Vehicle cover' : 'Home cover'} src={photo} /> : <Icon name={type} size={29} />}
            </div>
            <input
              ref={picker}
              type="file"
              accept="image/jpeg,image/png,image/webp"
              hidden
              onChange={upload}
            />
            <button
              type="button"
              className="houtline"
              disabled={processing}
              onClick={() => picker.current.click()}
            >
              <Icon name="image" size={17} />
              {photo ? 'Change photo' : 'Add photo'}
            </button>
            {photo && (
              <button
                type="button"
                className="plain danger"
                disabled={processing}
                onClick={() => setPhoto('')}
              >
                Remove
              </button>
            )}
          </div>
          <p id="photoMsg" role="status">
            {processing ? 'Preparing photo…' : photoError}
          </p>
        </Card>
        {vehicle ? <VehicleBasics field={field} /> :
          <HomeFields v={v} field={field} today={today} update={update} change={change} />}
        <Card title="Notes">
          <textarea
            name="details"
            maxLength={1500}
            aria-label="Notes"
            value={v.details || ''}
            onChange={change}
          />
        </Card>
        {home.id && (
          <div className="delete-home">
            <button type="button" disabled={busy} onClick={() => setDeleting(true)}>Delete {type}</button>
          </div>
        )}
        <div className="hfoot">
          <div>
            <div className="error" role="alert">
              {error}
            </div>
            <button type="button" className="houtline" onClick={cancel}>
              Cancel
            </button>
            <button className="primary" disabled={busy || processing}>
              {home.id ? 'Save changes' : 'Save ' + type}
            </button>
          </div>
        </div>
      </form>
      {deleting && (
        <Dialog title={'Delete this ' + type + '?'} close={() => setDeleting(false)} busy={busy}
          error={error} submitText="Delete permanently" destructive onSave={() => submit('deleteHome')}>
          <p className="delete-warning">This permanently deletes <strong>{home.name}</strong>
            {home.address && home.address !== home.name ? ' (' + home.address + ')' : ''}
            {vehicle && home.attributes.licensePlate ? ' (' + home.attributes.licensePlate + ')' : ''} and all its
            {vehicle ? ' tasks' : ' appliances, tasks'}, service history, records, photos and attachments. This cannot be undone.</p>
        </Dialog>
      )}
    </>
  )
}
