import Icon from './Icon'
import { fmt, addDays, overview, totalStats } from './calendar'

function Metric({ label, value, icon, tint = '' }) {
  return (
    <div className="metric">
      <span className={'symbol ' + tint}>
        <Icon name={icon} size={21} />
      </span>
      <div>
        <b>{value}</b>
        <small>{label}</small>
      </div>
    </div>
  )
}

function DashboardCard({ data, open }) {
  const { home } = data
  const { vehicle, attributes } = home
  const summary = vehicle
    ? [attributes.color, attributes.licensePlate && 'Plate ' + attributes.licensePlate]
    : [home.propertyType, home.name === home.address ? '' : home.address]
  const { care, late, soon } = overview(data)
  return (
    <button className="house-tile" onClick={() => open(home.id)}>
      <span className="line">
        <span className={'symbol ' + (home.coverPhoto ? 'has-cover' : '')}>
          {home.coverPhoto ? <img alt="" src={home.coverPhoto} /> : <Icon name={vehicle ? 'vehicle' : 'home'} size={29} />}
        </span>
        <span className="badge">{care == null ? 'No active tasks' : care + '% care'}</span>
      </span>
      <b>{home.name}</b>
      <small>{summary.filter(Boolean).join(' · ') || (vehicle ? 'Vehicle' : home.zone)}</small>
      <span className="stats">
        <span>
          {late} overdue · {soon} due soon
        </span>
        <span className="statline">Open {vehicle ? 'vehicle' : 'home'} ›</span>
      </span>
    </button>
  )
}

function DashboardSection({ items, open, add, type }) {
  return (
    <section className="dashboard-section">
      <h2>Your {type}s</h2>
      <div className="cards-homes">
        {items.map(item => <DashboardCard key={item.home.id} data={item} open={open} />)}
        {!items.length && (
          <button className="first-home" onClick={add}>
            <span className="symbol">
              <Icon name={type === 'vehicle' ? 'vehicle' : 'add'} size={34} />
            </span>
            <b>Add your first {type}</b>
            <small>Add your {type} details, then create maintenance tasks.</small>
          </button>
        )}
      </div>
    </section>
  )
}

export default function Dashboard({ homes: items, notifications, open, add, addVehicle, profile }) {
  const actions = (
    <div className="dashboard-actions">
      <button className="add" onClick={addVehicle}><Icon name="plus" size={16} />Add vehicle</button>
      <button className="add" onClick={add}><Icon name="plus" size={16} />Add home</button>
    </div>
  )
  if (notifications) {
    const list = items
      .flatMap((h) =>
        h.tasks.filter((t) => !t.archived && t.due <= addDays(h.today, 7)).map((t) => ({ h, t }))
      )
      .sort((a, b) => a.t.due.localeCompare(b.t.due))
    return (
      <>
        <div className="section-top">
          <h1>Notifications</h1>
          {!items.length && actions}
        </div>
        <p>Overdue and upcoming work across your homes and vehicles for the next seven days.</p>
        <div className="box space">
          {list.map(({ h, t }) => (
            <div className="row" key={t.id}>
              <div className="grow">
                <small>
                  {h.home.name} · {fmt(t.due)}
                </small>
                <h3>{t.title}</h3>
                <small>{t.groupName}</small>
              </div>
              <span className={'badge ' + (t.due < h.today ? 'late' : '')}>
                {t.due < h.today ? 'Overdue' : t.due === h.today ? 'Today' : 'Due soon'}
              </span>
              <button onClick={() => open(h.home.id, t)}>View</button>
            </div>
          ))}
          {!list.length && (
            <p className="empty">
              {items.length ? 'No tasks need attention this week.' : 'Add a home or vehicle to get started.'}
            </p>
          )}
        </div>
      </>
    )
  }
  const hr = new Date().getHours()
  const date = new Date()
    .toLocaleDateString('en-GB', { weekday: 'long', day: 'numeric', month: 'long' })
    .replace(',', '')
  const homes = items.filter(item => !item.home.vehicle)
  const vehicles = items.filter(item => item.home.vehicle)
  const { late, soon, care } = totalStats(items)
  return (
    <>
      <div className="welcome">
        <div>
          <h1>Good {hr < 12 ? 'morning' : hr < 18 ? 'afternoon' : 'evening'}</h1>
          <p>
            {profile} · {date}
          </p>
        </div>
        {actions}
      </div>
      <div className="metrics">
        <Metric label="OVERDUE" value={late} icon="late" tint="red" />
        <Metric label="DUE SOON" value={soon} icon="clock" />
        <Metric label="HOMES" value={homes.length} icon="houses" tint="gray" />
        <Metric label="VEHICLES" value={vehicles.length} icon="vehicle" tint="gray" />
        <Metric label="AVG CARE" value={care == null ? '–' : care + '%'} icon="care" tint="red" />
      </div>
      <DashboardSection type="home" items={homes} open={open} add={add} />
      <DashboardSection type="vehicle" items={vehicles} open={open} add={addVehicle} />
    </>
  )
}
