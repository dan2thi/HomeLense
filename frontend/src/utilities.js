export const utilityKinds = {
  ELECTRICITY: { label: 'Electricity', provider: 'SaskPower', unit: 'kWh', chartUnit: 'kWh' },
  GAS: { label: 'Gas', provider: 'SaskEnergy', unit: 'm3', chartUnit: 'm³' },
  WATER: { label: 'Water', provider: 'City of Saskatoon', unit: 'ft3', chartUnit: 'm³' },
}
export const displayUnit = unit => unit === 'ft3' ? 'ft³' : unit === 'm3' ? 'm³' : 'kWh'
export const chartUsage = bill => bill.kind === 'WATER' && bill.unit === 'ft3'
  ? Number(bill.usage) * 0.028316846592 : Number(bill.usage)
export function dailyUsage(bill) {
  // ISO date-only strings parse at UTC midnight, so daylight saving never changes the count.
  const days = (Date.parse(bill.periodEnd) - Date.parse(bill.periodStart)) / 86_400_000
  return days > 0 ? { days, average: chartUsage(bill) / days } : null
}
export function billsForYear(bills, kind, year) {
  return bills.filter(b => b.kind === kind && b.periodEnd.slice(0,4) === String(year))
    .sort((a,b) => a.periodEnd.localeCompare(b.periodEnd) || a.periodStart.localeCompare(b.periodStart))
}
export function availableYears(bills, current) {
  return [...new Set([current, ...bills.map(b => Number(b.periodEnd.slice(0,4)))])].sort((a,b) => b-a)
}
