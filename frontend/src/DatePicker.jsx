import { useId, useLayoutEffect, useRef, useState } from 'react'
import { createPortal } from 'react-dom'
import { addDays, fmt, nextMonth, inSeason, monthLabels } from './calendar'

const pad = n => String(n).padStart(2, '0')
const months = Array.from({ length: 12 }, (_, i) => fmt('2020-' + pad(i+1) + '-01', { month: 'long' }))
const lastDay = month => addDays(nextMonth(month, 1) + '-01', -1)

function Calendar({ label, value, min, max, today, required, choose, close, seasonMask }) {
  const dialog = useRef(null)
  const clamp = d => d < min ? min : d > max ? max : d
  const [cursor, setCursor] = useState(() => clamp(value || (seasonMask ? max : today)))
  const month = cursor.slice(0, 7)
  const year = Number(month.slice(0, 4))
  const start = new Date(month + '-01T12:00:00Z').getUTCDay()
  const days = Number(lastDay(month).slice(-2))
  const first = min.slice(0, 7), last = max.slice(0, 7)
  const focusDay = () => dialog.current.querySelector('[tabindex="0"]')?.focus()
  const moveFocus = useRef(true)
  useLayoutEffect(() => {
    const el = dialog.current
    el.showModal()
    return () => el.close()
  }, [])
  useLayoutEffect(() => {
    if (moveFocus.current) focusDay()
    moveFocus.current = false
  }, [cursor])
  function moveMonth(target) {
    const day = target + cursor.slice(7)
    setCursor(clamp(day > lastDay(target) ? lastDay(target) : day))
  }
  function shift(direction) {
    let target = nextMonth(month, direction)
    while (target >= first && target <= last && !inSeason(target, seasonMask))
      target = nextMonth(target, direction)
    moveMonth(target)
  }
  function navigate(e) {
    const offsets = { ArrowLeft: -1, ArrowRight: 1, ArrowUp: -7, ArrowDown: 7 }
    if (!(e.key in offsets) && !['PageUp', 'PageDown'].includes(e.key)) return
    e.preventDefault()
    moveFocus.current = true
    if (e.key in offsets) {
      const step = offsets[e.key]
      let day = clamp(addDays(cursor, step))
      while (!inSeason(day, seasonMask)) day = addDays(day, Math.sign(step))
      setCursor(day)
    } else shift(e.key === 'PageUp' ? -1 : 1)
  }
  return (
    <dialog ref={dialog} className="calendar-pop" aria-label={'Choose ' + label}
      onCancel={e => { e.preventDefault(); close() }}
      onClick={e => { if (e.target === dialog.current) close() }}>
      <div className="cal-body">
        <div className="cal-heading"><strong>{label}</strong>
          <button type="button" aria-label="Close calendar" onClick={close}>×</button>
        </div>
        <div className="cal-nav">
          <button type="button" aria-label="Previous month" disabled={month <= first}
            onClick={() => shift(-1)}>‹</button>
          <select aria-label="Month" value={month.slice(5)} onChange={e => moveMonth(year + '-' + e.target.value)}>
            {months.map((name,i) => {
              const m = year + '-' + pad(i+1)
              return <option key={name} value={pad(i+1)} disabled={m < first || m > last || !inSeason(m, seasonMask)}>{name}</option>
            })}
          </select>
          <select aria-label="Year" value={year} onChange={e => moveMonth(e.target.value + month.slice(4))}>
            {Array.from({length: Number(last.slice(0,4)) - Number(first.slice(0,4)) + 1}, (_,i) => {
              const y = Number(first.slice(0,4)) + i
              return <option key={y}>{y}</option>
            })}
          </select>
          <button type="button" aria-label="Next month" disabled={month >= last}
            onClick={() => shift(1)}>›</button>
        </div>
        <div className="cal-grid" onKeyDown={navigate}>
          {['Su','Mo','Tu','We','Th','Fr','Sa'].map(d => <span key={d}>{d}</span>)}
          {Array.from({length:start},(_,i) => <i key={'space'+i}/>)}
          {Array.from({length:days},(_,i) => {
            const date = month + '-' + pad(i+1)
            return <button key={date} type="button" tabIndex={date === cursor ? 0 : -1}
              aria-label={fmt(date)} aria-pressed={date === value}
              aria-current={date === today ? 'date' : undefined}
              disabled={date < min || date > max || !inSeason(date, seasonMask)} onClick={() => choose(date)}>{i+1}</button>
          })}
        </div>
        <div className="cal-footer">
          <button type="button" onClick={required ? close : () => choose('')}>{required ? 'Cancel' : 'Clear'}</button>
          <button type="button" disabled={today < min || today > max} onClick={() => choose(today)}>Today</button>
        </div>
      </div>
    </dialog>
  )
}

export default function DatePicker({name, label, value, today, required, onChange, seasonMask,
  min='1900-01-01', max='2500-12-31'}) {
  const [open,setOpen] = useState(false)
  const [local,setLocal] = useState(value || '')
  const date = onChange ? value || '' : local
  const id = useId()
  if (seasonMask) {
    while (min <= max && !inSeason(min, seasonMask)) min = nextMonth(min, 1) + '-01'
    while (min <= max && !inSeason(max, seasonMask)) max = addDays(max.slice(0,7) + '-01', -1)
  }
  function choose(next) {
    if (onChange) onChange(next)
    else setLocal(next)
    setOpen(false)
  }
  return <div className="date-field">
    <label htmlFor={id}>{label}</label>
    <input type="hidden" name={name} value={date}/>
    <button type="button" className="date-trigger" id={id} aria-haspopup="dialog" aria-expanded={open}
      disabled={min > max} onClick={() => setOpen(true)}>
      {min > max ? 'No eligible dates' : date ? fmt(date) : 'Select date'}
      <svg aria-hidden="true" width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.8" strokeLinecap="round">
        <rect x="3" y="5" width="18" height="16" rx="3"/><path d="M7 3v4M17 3v4M3 10h18M8 15h2m4 0h2"/>
      </svg>
    </button>
    {!!seasonMask && seasonMask !== 4095 && <small>Active months: {monthLabels.filter((_,i) => seasonMask & (1 << i)).join(', ')}</small>}
    {open && createPortal(<Calendar {...{label,value:date,min,max,today,required,choose,seasonMask}} close={() => setOpen(false)}/>,document.body)}
  </div>
}
