import { useRef, useState } from 'react'
import { fmt, money } from './calendar'
import { previewUtilityBill } from './api'
import { utilityKinds, chartUsage, dailyUsage, displayUnit, billsForYear, availableYears } from './utilities'
import DatePicker from './DatePicker'
import Icon from './Icon'
import { AttachmentLink } from './AttachmentPreview'
import { Dialog } from './Editor'
import './utilities.css'

const number = value => Number(value).toLocaleString('en-CA', {maximumFractionDigits: 4})
const shortDate = date => fmt(date, {month:'short',day:'numeric'})
const period = b => shortDate(b.periodStart) + ' – ' + shortDate(b.periodEnd)
function dailyLabel(bill, unit) {
  const daily = dailyUsage(bill)
  if (!daily) return null
  const { days, average } = daily
  const value = average > 0 && average < 0.01 ? '<0.01' : average.toLocaleString('en-CA', {maximumFractionDigits: 2})
  const label = value + ' ' + unit + '/day'
  return { label, detail: 'Daily average: ' + label + ' (' + days + (days === 1 ? ' day)' : ' days)') }
}
const series = {
  usage: [{key:'usage', label:'Usage', color:'var(--chart-blue)', value:chartUsage}],
  electricity: [{key:'electricityCost',label:'Electricity',color:'var(--chart-orange)'}],
  water: [
    {key:'waterCost',label:'Water + service charge',color:'var(--chart-teal)'},
    {key:'sewerCost',label:'Sewer + service charge',color:'var(--chart-purple)'},
    {key:'infrastructureCost',label:'Infrastructure',color:'var(--chart-gold)'},
  ]
}

function Chart({title, bills, lines, unit, currency=false}) {
  const data = bills.map(bill => ({
    bill,
    values: lines.map(s => s.value ? s.value(bill) : Number(bill[s.key])),
    daily: currency ? null : dailyLabel(bill, unit),
  }))
  const vals = data.flatMap(d => d.values)
  const lo = Math.min(0,...vals), hi = Math.max(0,...vals)
  const span = hi-lo || 1
  const step = Math.pow(10, Math.floor(Math.log10(span/4)))
  const scale = [1,2,2.5,5,10].map(n=>n*step).find(n=>n>=span/4) || step*10
  const low = Math.floor(lo/scale)*scale, high = Math.max(low+scale,Math.ceil(hi/scale)*scale)
  const ticks = Array.from({length:Math.round((high-low)/scale)+1},(_,i)=>low+i*scale)
  const columnWidth = Math.max(lines.length === 3 ? 100 : 76, ...data.map(d => d.daily ? d.daily.label.length * 6 + 12 : 0))
  const width = Math.max(680, bills.length * columnWidth + 90)
  const left = 75, right = 15, top=16, bottom=218
  const groupWidth = (width-left-right)/Math.max(1,bills.length)
  const barWidth = Math.min(33,(groupWidth-14)/lines.length)
  const y = v => bottom-(v-low)/(high-low)*(bottom-top)
  const format = v => currency ? money(v) : v.toLocaleString('en-CA',{maximumFractionDigits:2}) + ' ' + unit
  return <section className="hd-card utility-chart">
    <div className="utility-chart-heading"><h3>{title}</h3><small>{currency?'CAD':unit}</small></div>
    {lines.length>1 && <div className="utility-legend">{lines.map(s=><span key={s.key}><i style={{background:s.color}}/>{s.label}</span>)}</div>}
    {bills.length ? <div className="utility-chart-scroll">
      <svg viewBox={'0 0 '+width+' 268'} width={width} height="268" role="img" aria-label={title+' per billing period. Exact values are in the bill history below.'}>
        {!currency && <desc>{data.map(({bill,daily}) => daily && period(bill) + ' · ' + daily.detail).join('. ')}</desc>}
        {ticks.map(t=><g key={t}>
          <line x1={left} x2={width-right} y1={y(t)} y2={y(t)} className={Math.abs(t)<1e-9?'utility-zero':'utility-gridline'}/>
          <text x={left-9} y={y(t)+4} textAnchor="end" className="utility-axis">{currency?'$':''}{t.toLocaleString('en-CA',{maximumFractionDigits:2})}</text>
        </g>)}
        {data.map(({bill,values,daily},i)=>{
          const cx = left+groupWidth*(i+0.5)
          return <g key={bill.id}>
            {values.map((v,j)=><rect key={lines[j].key} x={cx-lines.length*barWidth/2+j*barWidth+2}
              y={Math.min(y(v),y(0))} width={Math.max(1,barWidth-4)} height={Math.abs(y(v)-y(0)) || 1}
              rx="3" style={{fill:lines[j].color}}>
              <title>{period(bill)} · {lines[j].label}: {format(v)}{daily && ' · ' + daily.detail}</title>
            </rect>)}
            <text className="utility-axis" x={cx} y={bottom+19} textAnchor="middle">{shortDate(bill.periodEnd)}</text>
            {daily && <text className="utility-axis utility-daily" x={cx} y={bottom+36} textAnchor="middle">{daily.label}</text>}
          </g>
        })}
      </svg>
    </div> : <p className="hd-empty">No bills for the selected year.</p>}
  </section>
}

function BillForm({data, kind, review, busy, close, submit}) {
  const item = review.item || {}
  const k = utilityKinds[kind]
  const [message,setMessage] = useState('')
  const [unit,setUnit] = useState(item.unit || k.unit)
  const [file,setFile] = useState(review.file || null)
  const [start,setStart] = useState(item.periodStart || '')
  const [end,setEnd] = useState(item.periodEnd || '')
  const valueField = (name,label,step='0.01',min=undefined) =>
    <label>{label}<input name={name} type="number" required step={step} min={min} max={step==='0.0001'?'999999999999.9999':'99999999.99'} defaultValue={item[name] ?? ''}/></label>
  return <form className="hd-card utility-form" onSubmit={async e=>{
    e.preventDefault(); setMessage('')
    if(!start||!end||start>=end){setMessage('Choose a valid billing period.');return}
    const fd=new FormData(e.currentTarget)
    fd.set('kind',kind);fd.set('unit',unit)
    if(item.id)fd.set('id',item.id)
    if(file)fd.set('file',file);else fd.delete('file')
    await submit(fd,end)
  }}>
    <h3>{item.id?'Edit bill':review.extracted?'Review extracted bill':'Enter bill details'}</h3>
    <p>{k.provider}{file?' · '+file.name:item.fileName?' · '+item.fileName:''}</p>
    {review.warning && <p className="utility-warning" role="status">{review.warning} You can enter the details below and save the original bill.</p>}
    {review.extracted && <p>Check the values against your PDF before saving.</p>}
    <fieldset disabled={busy} className="grid">
      <DatePicker name="periodStart" today={data.today} label="Period start" value={start} required onChange={setStart} max={end||'2500-12-31'}/>
      <DatePicker name="periodEnd" today={data.today} label="Period end" value={end} required onChange={setEnd} min={start||'1900-01-01'}/>
      {valueField('usage','Usage ('+displayUnit(unit)+')','0.0001',0)}
      {kind==='WATER'&&<label>Usage unit<select value={unit} onChange={e=>setUnit(e.target.value)}><option value="ft3">Cubic feet (ft³)</option><option value="m3">Cubic metres (m³)</option></select></label>}
      {kind==='ELECTRICITY'&&valueField('electricityCost','Period cost (CAD)')}
      {kind==='WATER'&&<>
        {valueField('waterCost','Water + water service charge (CAD)')}
        {valueField('sewerCost','Sewer + sewer service charge (CAD)')}
        {valueField('infrastructureCost','Infrastructure (CAD)')}
      </>}
      {!item.fileName&&!file&&<label className="wide">Original bill (optional PDF)<input type="file" accept=".pdf,application/pdf"
        onChange={e=>{const f=e.target.files[0];if(f&&f.size>5*1024*1024){setMessage('Choose a PDF up to 5 MB.');e.target.value='';return}setFile(f||null)}}/></label>}
    </fieldset>
    {message&&<p className="error" role="alert">{message}</p>}
    <div className="hd-actions space"><button type="button" disabled={busy} onClick={close}>Cancel</button><button className="primary" disabled={busy}>Save bill</button></div>
  </form>
}

export default function UtilityPage({data,go,submit,busy,error,clearError}) {
  const [kind,setKind]=useState('ELECTRICITY')
  const currentYear=Number(data.today.slice(0,4))
  const [year,setYear]=useState(currentYear)
  const [review,setReview]=useState(null)
  const [deletion,setDeletion]=useState(null)
  const [reading,setReading]=useState(false)
  const [localError,setLocalError]=useState('')
  const picker=useRef(null)
  const all=data.utilityBills||[]
  const bills=billsForYear(all,kind,year)
  const k=utilityKinds[kind]
  const inactive=busy||reading
  const years=availableYears(all,currentYear)
  if(!years.includes(year))years.push(year)
  function close(){setReview(null);clearError();setLocalError('')}
  async function readBill(e){
    const file=e.target.files[0];e.target.value=''
    if(!file)return
    close()
    if(!file.name.toLowerCase().endsWith('.pdf') || file.size===0 || file.size>5*1024*1024){
      setLocalError('Choose a non-empty PDF bill up to 5 MB.');return
    }
    setReading(true)
    try{
      const result=await previewUtilityBill(file,data.home)
      if(!utilityKinds[result.kind])throw Error('Unknown utility.')
      setKind(result.kind)
      setReview({file,item:result,extracted:true})
    }catch(e){setReview({file,item:{},warning:e.message})}
    finally{setReading(false)}
  }
  async function saveBill(fd,end){
    if(await submit('utility',fd)){setReview(null);setYear(Number(end.slice(0,4)))}
  }
  return <div className="hd utilities-page">
    <button className="plain hd-back" onClick={()=>go('Overview')}><Icon name="back" size={16}/>{data.home.name}</button>
    <div className="hd-top">
      <div><h1>Utilities</h1><p>{data.home.address||data.home.name}</p></div>
      <div className="hd-actions">
        <input type="file" hidden ref={picker} accept=".pdf,application/pdf" onChange={readBill} aria-label="Choose utility PDF"/>
        <button disabled={inactive} onClick={()=>{close();setReview({item:{}})}}>Enter manually</button>
        <button className="primary" disabled={inactive} onClick={()=>picker.current.click()}><Icon name="plus" size={16}/>{reading?'Reading bill…':'Upload bill'}</button>
      </div>
    </div>
    <div className="utility-toolbar">
      <div className="paint-tabs utility-tabs" role="group" aria-label="Select utility">
        {Object.entries(utilityKinds).map(([id,u])=><button key={id} disabled={inactive} aria-pressed={kind===id}
          onClick={()=>{if(kind!==id){close();setKind(id)}}}>{u.label}</button>)}
      </div>
      <label className="utility-year">Year <select aria-label="Billing year" value={year} onChange={e=>setYear(Number(e.target.value))}>{years.map(y=><option key={y}>{y}</option>)}</select></label>
    </div>
    {(localError||(!deletion&&error))&&<p className="error" role="alert">{localError||error}</p>}
    {review&&<BillForm key={kind+'/'+(review.item?.id||'new')+'/'+(review.file?.name||'')} data={data} kind={kind} review={review} busy={busy} close={close} submit={saveBill}/>}
    <div className="utility-summary">
      <div className="hd-card"><small>{year} recorded usage</small><strong>{bills.length?number(bills.reduce((sum,b)=>sum+chartUsage(b),0)):'—'} {k.chartUnit}</strong></div>
      {kind!=='GAS'&&<div className="hd-card"><small>{year} recorded cost</small><strong>{bills.length?money(bills.reduce((sum,b)=>sum+(kind==='ELECTRICITY'?Number(b.electricityCost):Number(b.waterCost)+Number(b.sewerCost)+Number(b.infrastructureCost)),0)):'—'}</strong></div>}
      <div className="hd-card"><small>Recorded bills</small><strong>{bills.length}</strong></div>
    </div>
    <div className="utility-chart-list">
      <Chart title={k.label+' usage per period'} bills={bills} lines={series.usage} unit={k.chartUnit}/>
      {kind==='ELECTRICITY'&&<Chart title="Electricity cost per period" bills={bills} lines={series.electricity} currency/>}
      {kind==='WATER'&&<Chart title="Water, sewer & infrastructure cost per period" bills={bills} lines={series.water} currency/>}
    </div>
    <p className="utility-explanation">Bars are labelled by billing-period end date and assigned to that year. Only recorded periods are shown.
      {kind==='WATER'?' Water usage is displayed in cubic metres; original readings are retained. Waste and stormwater charges are excluded.':''}</p>
    <h2>Bill history</h2>
    <div className="hd-card utility-history">
      {!bills.length?<p className="hd-empty">No bills recorded for {year}.</p>:
      <div className="utility-table-scroll"><table>
        <thead><tr><th>Billing period</th><th>Usage</th>
          {kind==='ELECTRICITY'&&<th>Cost</th>}{kind==='WATER'&&<><th>Water + service</th><th>Sewer + service</th><th>Infrastructure</th></>}
          <th>PDF</th><th>Actions</th></tr></thead>
        <tbody>{[...bills].reverse().map(b=><tr key={b.id}>
          <td>{fmt(b.periodStart)} – {fmt(b.periodEnd)}</td>
          <td>{number(b.usage)} {displayUnit(b.unit)}</td>
          {kind==='ELECTRICITY'&&<td>{money(b.electricityCost)}</td>}
          {kind==='WATER'&&<><td>{money(b.waterCost)}</td><td>{money(b.sewerCost)}</td><td>{money(b.infrastructureCost)}</td></>}
          <td>{b.fileName ? <AttachmentLink href={'api/utility/'+b.id+'/file?houseId='+data.home.id} name={b.fileName} /> : '—'}</td>
          <td><div className="utility-row-actions"><button disabled={inactive} className="paint-icon" aria-label={'Edit bill '+period(b)} onClick={()=>{close();setReview({item:b})}}><Icon name="edit" size={17}/></button>
          <button disabled={inactive} className="paint-icon paint-danger" aria-label={'Delete bill '+period(b)} onClick={()=>{clearError();setDeletion(b)}}><Icon name="trash" size={17}/></button></div></td>
        </tr>)}</tbody>
      </table></div>}
    </div>
    {deletion&&<Dialog title="Delete bill" close={()=>{setDeletion(null);clearError()}} busy={busy} error={error} submitText="Delete" destructive
      onSave={async()=>{if(await submit('utility/'+deletion.id+'/delete',{})){setDeletion(null);setReview(null)}}}>
      <p>Delete the bill for {period(deletion)} and its PDF? This cannot be undone.</p>
    </Dialog>}
  </div>
}
