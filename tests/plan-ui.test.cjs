'use strict';
const test = require('node:test');
const assert = require('node:assert/strict');
const vm = require('node:vm');
const fs = require('node:fs');
const source = fs.readFileSync('js/main.js', 'utf8');
function element() {
  return {textContent: '', hidden: false, dataset: {}, events: {}, attrs: {},
    addEventListener(type, fn) { this.events[type] = fn; }, setAttribute(key, value) {this.attrs[key] = value;},
    getAttribute(key) {return this.attrs[key];}, removeAttribute(key) {delete this.attrs[key];}};
}
test('体験取得失敗時は予約導線を無効化し、再取得成功時にDBの情報を表示する', async () => {
  const status = element(), retry = element(), links = [element(), element()], price = element();
  price.dataset.plan = 'price';
  const nodes = {'#plan-status': status, '#plan-retry': retry};
  let fail = true;
  const context = {document: {querySelector: key => nodes[key] || null,
    querySelectorAll: key => key === 'a[href="reserve.html"]' ? links : key === '[data-plan]' ? [price] : []},
    fetch: async () => { if (fail) throw new Error('offline'); return {ok: true, status: 200, json: async () => [{name:'体験', price:7300, durationMinutes:60, fragranceChoices:12, selectedFragrances:4, takeHome:'香水', location:'浅草'}]}; }};
  vm.runInNewContext(source, context);
  await new Promise(resolve => setImmediate(resolve));
  assert.equal(links[0].getAttribute('aria-disabled'), 'true');
  assert.equal(retry.hidden, false);
  let prevented = false; links[0].events.click({preventDefault() {prevented = true;}}); assert.equal(prevented, true);
  fail = false; await retry.events.click();
  assert.equal(links[0].getAttribute('aria-disabled'), 'false');
  assert.equal(links[1].getAttribute('aria-disabled'), 'false');
  assert.equal(price.textContent, '1人 7,300円');
});
test('有効な体験がない場合は予約導線を無効化する', async () => {
  const status = element(), retry = element(), link = element();
  const context = {document: {querySelector: key => ({'#plan-status':status, '#plan-retry':retry})[key] || null,
    querySelectorAll: key => key === 'a[href="reserve.html"]' ? [link] : []},
    fetch: async () => ({ok: true, status: 200, json: async () => []})};
  vm.runInNewContext(source, context);
  await new Promise(resolve => setImmediate(resolve));
  assert.equal(link.getAttribute('aria-disabled'), 'true');
  assert.match(status.textContent, /予約できる体験はありません/);
});
