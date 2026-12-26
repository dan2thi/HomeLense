import { useEffect, useLayoutEffect, useState } from 'react'
import { loadHomes, loadSampleTasks, save } from './api'
import { newHouse } from './calendar'
import { groupNames } from './groups'
import Icon from './Icon'
import logo from './assets/logo.png'
import wordmark from './assets/name.png'
import Dashboard from './Dashboard'
import HomeForm from './HomeForm'
import Workspace from './Workspace'
import HomeDetails from './HomeDetails'
import TaskPage from './TaskPage'
import PaintPage from './PaintPage'
import UtilityPage from './UtilityPage'
import SampleTasks, { SampleTaskDialog } from './SampleTasks'
import RentalReference from './RentalReference'
import { Editor, Dialog } from './Editor'

function profileLabel() {
  try {
    return localStorage.getItem('homelense.display') || 'Local profile'
  } catch {
    return 'Local profile'
  }
}

const tabs = ['Overview', 'Plan', 'Appliances']
const overviewPages = ['Task', 'Paint', 'Utilities', 'Records']

function savedTheme() {
  try {
    return localStorage.getItem('homelense.theme') === 'dark' ? 'dark' : 'light'
  } catch {
    return 'light'
  }
}

export default function App() {
  const [homes, setHomes] = useState(null)
  const [homeLoadError, setHomeLoadError] = useState('')
  const [sampleTasks, setSampleTasks] = useState(null)
  const [sampleLoadError, setSampleLoadError] = useState('')
  const [rentalList, setRentalList] = useState('LANDLORD')
  const [page, setPage] = useState('Home')
  const [group, setGroup] = useState(null)
  const [taskId, setTaskId] = useState(null)
  const [houseId, setHouseId] = useState(null)
  const [editor, setEditor] = useState(null)
  const [profile, setProfile] = useState(profileLabel)
  const [theme, setTheme] = useState(savedTheme)
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState('')
  const [notice, setNotice] = useState('')
  const [draft] = useState(newHouse)
  const data = homes?.find((h) => h.home.id === houseId)
  const overviewChild = overviewPages.includes(page)
  const inside = tabs.includes(page) || overviewChild
  const creating = page === 'Add' || page === 'Add vehicle'
  const setup = creating || page === 'Edit'
  const vehicle = creating ? page === 'Add vehicle' : data?.home.vehicle
  const samples = page === 'Sample Tasks'
  const rental = page === 'Rental Reference'
  const taskList = samples ? 'SAMPLE' : rental ? rentalList : null
  const referenceLabel = samples ? 'sample task' : rentalList === 'LANDLORD' ? 'landlord task' : 'tenant task'
  const pageError = error || (taskList ? sampleLoadError : homeLoadError)
  useLayoutEffect(() => {
    document.documentElement.dataset.theme = theme
    try {
      localStorage.setItem('homelense.theme', theme)
    } catch {
      // The controls still work for this session when storage is blocked.
    }
  }, [theme])
  useEffect(() => {
    loadHomes()
      .then(setHomes)
      .catch((err) => setHomeLoadError(err.message))
  }, [])
  useEffect(() => {
    if (!taskList) return
    const controller = new AbortController()
    loadSampleTasks(taskList, controller.signal)
      .then(tasks => {
        if (!controller.signal.aborted) setSampleTasks(tasks)
      })
      .catch(err => {
        if (!controller.signal.aborted) setSampleLoadError(err.message)
      })
    return () => controller.abort()
  }, [taskList])
  useEffect(() => {
    if (notice) {
      const timer = setTimeout(() => setNotice(''), 4000)
      return () => clearTimeout(timer)
    }
  }, [notice])

  function go(target, selectedGroup = null) {
    setError('')
    if (target !== page && (target === 'Sample Tasks' || target === 'Rental Reference')) {
      setSampleTasks(null)
      setSampleLoadError('')
      if (target === 'Rental Reference') setRentalList('LANDLORD')
    }
    setGroup(selectedGroup)
    setPage(target)
    window.scrollTo(0, 0)
  }
  function selectRentalList(list) {
    if (list === rentalList) return
    setSampleTasks(null)
    setSampleLoadError('')
    setError('')
    setRentalList(list)
  }
  function open(id, task) {
    setHouseId(id)
    if (task) {
      setTaskId(task.id)
      go('Task', task.groupName)
    } else go('Overview')
  }
  function openTask(task) {
    setTaskId(task.id)
    go('Task', group)
  }
  function edit(type, item = {}, kind) {
    setError('')
    setEditor({ type, item, kind })
  }
  function close() {
    setEditor(null)
    setError('')
  }
  async function submit(path, body) {
    if (busy) return false
    setBusy(true)
    setError('')
    try {
      const sampleWrite = path === 'sample-tasks' || path.startsWith('sample-tasks/')
      if (sampleWrite) {
        await save(path + '?' + new URLSearchParams({ list: taskList }), body, null)
        const updated = await loadSampleTasks(taskList).catch(() => null)
        close()
        setSampleTasks(updated)
        if (updated) {
          const label = samples ? 'Sample task' : 'Rental task'
          setNotice(label + (path.endsWith('/delete') ? ' deleted' : ' saved'))
        } else {
          setSampleLoadError('Change saved. Refresh to see the updated task list.')
        }
        return true
      }
      await save(path, body, creating ? null : data?.home)
      const updated = await loadHomes().catch(() => null)
      close()
      if (path === 'deleteHome') {
        setHomes(updated ?? homes.filter(h => h.home.id !== houseId))
        setHouseId(null)
        go('Home')
        setNotice(vehicle ? 'Vehicle deleted' : 'Home deleted')
        return
      }
      if (creating) go('Home')
      if (page === 'Edit' || path === 'home/group/delete') go('Overview')
      const deletedTask = editor?.type === 'deleteTask'
      if (deletedTask) {
        const home = updated?.find(h => h.home.id === houseId)
        const target = home && group && groupNames(home).find(name =>
          name.toLowerCase() === editor.item.groupName.toLowerCase())
        setTaskId(null)
        go('Overview', target)
      }
      if (updated) {
        setHomes(updated)
        if (path === 'home/group/rename') setGroup(body.newName)
        setNotice(deletedTask ? 'Task deleted' : path === 'home/group/delete' ? 'Group deleted' : 'Saved')
        return true
      } else {
        setError('Saved. Refresh to see the latest data.')
        return true
      }
    } catch (e) {
      setError(e.message)
      return false
    } finally {
      setBusy(false)
    }
  }

  const dialogProps = { close, error, busy, submit }
  const referenceProps = { tasks: sampleTasks, edit, busy, loading: !sampleTasks && !pageError }
  return (
    <>
      <aside id="rail" aria-label="Navigation">
        <button className="logo" onClick={() => go('Home')}>
          <img src={logo} alt="" width="42" />
          <img src={wordmark} alt="HomeLense" width="148" />
        </button>
        <div className="rail-nav">
          {[
            ['Home', 'home'],
            ['Notifications', 'bell'],
            ['Profile', 'user'],
            ['Sample Tasks', 'checklist'],
            ['Rental Reference', 'checklist'],
          ].map(([text, icon]) => {
            const active = (page === 'Notifications' || taskList ? page : 'Home') === text
            return (
              <button
                key={text}
                aria-current={active ? 'page' : undefined}
                className={active ? 'selected' : ''}
                onClick={() => (text === 'Profile' ? edit('profile') : go(text))}
              >
                <Icon name={icon} />
                {text}
              </button>
            )
          })}
        </div>
        <div className="rail-theme" role="group" aria-label="Color theme">
          <button type="button" aria-label="Light mode" title="Light mode"
            aria-pressed={theme === 'light'} onClick={() => setTheme('light')}>
            <Icon name="sun" />
          </button>
          <button type="button" aria-label="Dark mode" title="Dark mode"
            aria-pressed={theme === 'dark'} onClick={() => setTheme('dark')}>
            <Icon name="moon" />
          </button>
        </div>
      </aside>
      <div className="workspace">
        {inside && (
          <header id="inside">
            <div className="wrap bar">
              <button className="back" onClick={() => go('Home')}>
                ‹ All {vehicle ? 'vehicles' : 'homes'}
              </button>
              <nav>
                {tabs.filter(tab => !vehicle || tab !== 'Appliances').map((tab) => (
                  <button
                    className={page === tab || (overviewChild && tab === 'Overview') ? 'active' : ''}
                    key={tab}
                    onClick={() => go(tab)}
                  >
                    {tab}
                  </button>
                ))}
              </nav>
            </div>
          </header>
        )}
        <main
          id="main"
          className={'wrap ' + (inside ? '' : 'front ') + (setup ? 'property-page' : '')}
        >
          {!editor && !setup && page !== 'Task' && page !== 'Paint' && page !== 'Utilities' && (
            <div role="alert" className="error">
              {pageError}
            </div>
          )}
          {samples ? (
            <SampleTasks {...referenceProps} />
          ) : rental ? (
            <RentalReference {...referenceProps} label={referenceLabel} list={rentalList} selectList={selectRentalList} />
          ) : !homes ? (
            !pageError && 'Loading homes and vehicles…'
          ) : setup ? (
            <HomeForm
              key={page}
              data={creating ? draft : data}
              vehicle={vehicle}
              cancel={() => go(creating ? 'Home' : 'Overview')}
              {...dialogProps}
            />
          ) : page === 'Overview' && data ? (
            <HomeDetails key={houseId} data={data} group={group} go={go} edit={edit}
              busy={busy} openTask={openTask} rename={newName => submit('home/group/rename', {currentName: group, newName})} />
          ) : page === 'Task' && data ? (
            <TaskPage key={houseId + '/' + taskId} data={data} taskId={taskId} group={group}
              go={go} edit={edit} busy={busy} error={editor ? '' : error} submit={submit} />
          ) : page === 'Paint' && data ? (
            <PaintPage key={houseId} data={data} go={go} submit={submit}
              busy={busy} error={error} clearError={() => setError('')} />
          ) : page === 'Utilities' && data ? (
            <UtilityPage key={houseId} data={data} go={go} submit={submit}
              busy={busy} error={error} clearError={() => setError('')} />
          ) : inside && data ? (
            <Workspace key={houseId} data={data} page={page} edit={edit} go={go} />
          ) : (
            <Dashboard
              homes={homes}
              profile={profile}
              notifications={page === 'Notifications'}
              open={open}
              add={() => go('Add')}
              addVehicle={() => go('Add vehicle')}
            />
          )}
        </main>
      </div>
      {editor?.type === 'profile' ? (
        <Dialog
          title="Profile"
          submitText="Save"
          {...dialogProps}
          onSave={(fd) => {
            const label = fd.get('label').trim() || 'Local profile'
            try {
              localStorage.setItem('homelense.display', label)
              setProfile(label)
              close()
            } catch {
              setError('This browser blocks local storage.')
            }
          }}
        >
          <label>
            Display name
            <input name="label" required maxLength={120} defaultValue={profile} />
          </label>
          <p className="space">This name is saved in this browser.</p>
        </Dialog>
      ) : editor?.type === 'sampleTask' || editor?.type === 'deleteSampleTask' ? (
        <SampleTaskDialog {...editor} {...dialogProps} label={referenceLabel} />
      ) : (
        editor && <Editor {...editor} {...dialogProps} data={data} clearError={() => setError('')} />
      )}
      <div id="notice" role="status">
        {notice}
      </div>
    </>
  )
}

