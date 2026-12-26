import { AddReferenceTask, ReferenceTaskList } from './SampleTasks'

const tabs = [
  { id: 'LANDLORD', title: 'Landlord Tasks' },
  { id: 'TENANT', title: 'Tenant’s Tasks' },
]

export default function RentalReference({ list, selectList, ...taskProps }) {
  function handleTabKey(event, index) {
    let nextIndex
    switch (event.key) {
      case 'ArrowLeft':
      case 'ArrowRight':
        nextIndex = (index + 1) % tabs.length
        break
      case 'Home':
        nextIndex = 0
        break
      case 'End':
        nextIndex = tabs.length - 1
        break
      default:
        return
    }
    event.preventDefault()
    const next = tabs[nextIndex]
    event.currentTarget.parentElement.querySelectorAll('[role="tab"]')[nextIndex].focus()
    selectList(next.id)
  }

  return (
    <>
      <div className="section-top sample-tasks-heading">
        <h1>Rental Reference</h1>
        <AddReferenceTask {...taskProps} />
      </div>
      <div className="actions" role="tablist" aria-label="Rental tasks">
        {tabs.map(({ id, title }, index) => (
          <button key={id} type="button" role="tab" id={`rental-tab-${id}`}
            className={list === id ? 'active' : ''}
            aria-selected={list === id} aria-controls={`rental-panel-${id}`}
            tabIndex={list === id ? 0 : -1}
            onClick={() => selectList(id)} onKeyDown={event => handleTabKey(event, index)}>
            {title}
          </button>
        ))}
      </div>
      {tabs.map(({ id }) => (
        <section key={id} role="tabpanel" id={`rental-panel-${id}`}
          aria-labelledby={`rental-tab-${id}`} hidden={list !== id} tabIndex={0}>
          {list === id && <ReferenceTaskList {...taskProps} />}
        </section>
      ))}
    </>
  )
}
