export function vehicleSettings(home) {
  const { make, model, year, color, licensePlate } = home.attributes || {}
  return {
    make, model, year, color, licensePlate,
    nickname: home.name === [year, make, model].join(' ') ? '' : home.name,
    zone: home.zone,
    details: home.details,
  }
}

const propertyTypes = ['House', 'Townhouse', 'Condo', 'Apartment', 'Basement']
const uncertain = 'Don’t know',
  yesNo = ['Yes', 'No', uncertain]
const attributes = [
  'sizeSqFt',
  'bedrooms',
  'bathrooms',
  'windows',
  'hvac',
  'pool',
  'poolBy',
  'poolCompany',
  'lawn',
  'lawnBy',
  'grass',
  'watering',
  'lastCut',
  'lawnCompany',
  'lawnWeeks',
  'lawnCost',
  'lastService',
  'mulch',
  'bags',
  'lastMulch',
  'crawl',
  'crawlType',
  'dehumidifier',
  'humidifier',
  'pets',
  'pest',
  'pestCompany',
  'gutters',
  'fireplace',
  'cooling',
  'heating',
  'softener',
  'irrigation',
  'basement',
]
const isBlock = (type) => type === 'Condo' || type === 'Apartment'
function initialSettings(h) {
  const defaults = {
    hvac: '1',
    poolBy: 'DIY',
    lawnBy: 'DIY',
    crawlType: 'Encapsulated',
    pest: 'None',
    gutters: uncertain,
    fireplace: uncertain,
    cooling: uncertain,
    heating: uncertain,
    softener: uncertain,
    irrigation: uncertain,
    basement: uncertain,
  }
  const type = propertyTypes.includes(h.propertyType)
    ? h.propertyType
    : h.propertyType === 'Apartment or condo'
    ? 'Condo'
    : 'House'
  return {
    ...defaults,
    ...h.attributes,
    propertyType: type,
    address: h.address,
    yearBuilt: h.yearBuilt,
    nickname: h.name === h.address?.slice(0, 120) ? '' : h.name,
    zone: h.zone || 'America/Regina',
    details: h.details,
  }
}
function showRules(values) {
  const exterior = !isBlock(values.propertyType),
    yard = values.propertyType === 'House',
    hasPoolSection = yard,
    hasCrawlSection = yard || values.propertyType === 'Townhouse'
  return {
    exterior,
    yard,
    hasPoolSection,
    hasCrawlSection,
    pool: hasPoolSection && !!values.pool,
    poolCompany: hasPoolSection && !!values.pool && values.poolBy === 'Company',
    lawn: yard && !!values.lawn,
    lawnDIY: yard && !!values.lawn && values.lawnBy === 'DIY',
    lawnCompany: yard && !!values.lawn && values.lawnBy === 'Company',
    mulch: yard && !!values.mulch,
    crawl: hasCrawlSection && !!values.crawl,
    pestCompany: values.pest === 'Company',
  }
}
export { propertyTypes, uncertain, yesNo, attributes, initialSettings, showRules }
