import test from 'node:test'
import assert from 'node:assert/strict'
import { showRules } from '../src/property.js'

test('home sections follow the selected property type', () => {
  for (const type of ['Basement', 'Condo', 'Apartment']) {
    const rules = showRules({ propertyType: type, pool: 'on', crawl: 'on', lawn: 'on', mulch: 'on' })
    assert.equal(rules.hasPoolSection, false, type)
    assert.equal(rules.hasCrawlSection, false, type)
    assert.equal(rules.yard, false, type)
  }
  const townhouse = showRules({ propertyType: 'Townhouse', pool: 'on', crawl: 'on' })
  assert.equal(townhouse.hasPoolSection, false)
  assert.equal(townhouse.hasCrawlSection, true)
  assert.equal(townhouse.yard, false)
  const house = showRules({ propertyType: 'House' })
  assert.equal(house.hasPoolSection, true)
  assert.equal(house.hasCrawlSection, true)
  assert.equal(house.yard, true)
})
