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

function HomeCard({ data, open }) {
  const { home } = data
  const { care, late, soon } = overview(data)
  return (
    <button className="house-tile" onClick={() => open(home.id)}>
      <span className="line">
        <span className={'symbol ' + (home.coverPhoto ? 'has-cover' : '')}>
          {home.coverPhoto ? <img alt="" src={home.coverPhoto} /> : <Icon name="home" size={29} />}
        </span>
        <span className="badge">{care == null ? 'No active tasks' : care + '% care'}</span>
      </span>
      <b>{home.name}</b>
      <small>
        {[home.propertyType, home.name === home.address ? '' : home.address]
          .filter(Boolean)
          .join(' · ') || home.zone}
      </small>
      <span className="stats">
        <span>
          {late} overdue · {soon} due soon
        </span>
        <span className="statline">Open home ›</span>
      </span>
    </button>
  )
}

export default function Dashboard({ homes, notifications, open, add, profile }) {
  const addButton = (
    <button className="add" onClick={add}>
      <Icon name="plus" size={16} />
      Add home
    </button>
  )
  if (notifications) {
    const list = homes
      .flatMap((h) =>
        h.tasks.filter((t) => !t.archived && t.due <= addDays(h.today, 7)).map((t) => ({ h, t }))
      )
      .sort((a, b) => a.t.due.localeCompare(b.t.due))
    return (
      <>
        <div className="section-top">
          <h1>Notifications</h1>
          {!homes.length && addButton}
        </div>
        <p>Overdue and upcoming work across your homes for the next seven days.</p>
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
              {homes.length ? 'No tasks need attention this week.' : 'Add a home to get started.'}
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
  const { late, soon, care } = totalStats(homes)
  return (
    <>
      <div className="welcome">
        <div>
          <h1>Good {hr < 12 ? 'morning' : hr < 18 ? 'afternoon' : 'evening'}</h1>
          <p>
            {profile} · {date}
          </p>
        </div>
        {addButton}
      </div>
      <div className="metrics">
        <Metric label="OVERDUE" value={late} icon="late" tint="red" />
        <Metric label="DUE SOON" value={soon} icon="clock" />
        <Metric label="HOMES" value={homes.length} icon="houses" tint="gray" />
        <Metric label="AVG CARE" value={care == null ? '–' : care + '%'} icon="care" tint="red" />
      </div>
      <h2>Your homes</h2>
      <div className="cards-homes">
        {homes.map((h) => (
          <HomeCard key={h.home.id} data={h} open={open} />
        ))}
        {!homes.length && (
          <button className="first-home" onClick={add}>
            <span className="symbol">
              <Icon name="add" size={34} />
            </span>
            <b>Add your first home</b>
            <small>Add your home details, then create maintenance tasks.</small>
          </button>
        )}
      </div>
    </>
  )
}
