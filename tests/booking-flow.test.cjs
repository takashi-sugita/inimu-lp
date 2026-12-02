'use strict';
const test = require('node:test');
const assert = require('node:assert/strict');
const vm = require('node:vm');
const fs = require('node:fs');
const source = fs.readFileSync('js/main.js', 'utf8');
function element() { return {hidden: false, disabled: false, textContent: '', dataset: {}, events: {}, addEventListener(type, fn) {this.events[type] = fn;}, focus() {}}; }
const response = (status, body) => ({status, ok: status >= 200 && status < 300, json: async () => body});
function setup(draftResponse) {
  const view = element(); view.dataset.bookingView = 'draft';
  const fields = Object.fromEntries(['date','time','people','name','email'].map(name => [name, element()]));
  view.querySelector = selector => fields[selector.match(/"(.+)"/)[1]];
  const nodes = {'[data-booking-view]': view, '#missing': element(), '#error': element(), '#view-retry': element(), '#finish': element()};
  const calls = [], location = {href: ''}; let fail = true;
  const document = {querySelector: key => nodes[key] || null, querySelectorAll: () => []};
  const fetch = async (path, options) => {
    calls.push({path, options});
    if (path === '/api/reservations/draft') return draftResponse;
    if (path === '/api/csrf') return response(200, {token: 'csrf', headerName: 'X-CSRF-TOKEN'});
    if (path === '/api/reservations' && fail) { fail = false; throw new Error('connection lost'); }
    if (path === '/api/reservations') return response(200, {id: 1});
    throw new Error('unexpected request');
  };
  vm.runInNewContext(source, {document, fetch, location});
  return {nodes, calls, location, fields};
}
test('確認画面の読込はGETだけ、通信失敗後は同じtokenを再送する', async () => {
  const draft = {draftToken: 'same-token', date:'2030-01-02', time:'13:00', people:2, name:'<sample>', email:'demo@example.com'};
  const env = setup(response(200, draft));
  await new Promise(resolve => setImmediate(resolve));
  assert.deepEqual(env.calls.map(call => call.path), ['/api/reservations/draft']);
  assert.equal(env.fields.name.textContent, '<sample>');
  assert.equal(env.nodes['[data-booking-view]'].hidden, false);
  await env.nodes['#finish'].events.click();
  assert.equal(env.location.href, '');
  assert.equal(env.nodes['#error'].hidden, false);
  assert.equal(env.nodes['#finish'].disabled, false);
  await env.nodes['#finish'].events.click();
  const posts = env.calls.filter(call => call.path === '/api/reservations');
  assert.equal(posts.length, 2);
  assert.equal(posts[0].options.body, posts[1].options.body);
  assert.equal(JSON.parse(posts[0].options.body).draftToken, 'same-token');
  assert.equal(env.location.href, 'complete.html');
});
test('確認状態がないときは入力画面への案内を表示する', async () => {
  const env = setup(response(404, {}));
  await new Promise(resolve => setImmediate(resolve));
  assert.equal(env.nodes['#missing'].hidden, false);
  assert.equal(env.nodes['[data-booking-view]'].hidden, true);
  assert.deepEqual(env.calls.map(call => call.path), ['/api/reservations/draft']);
});
