'use strict';
const test = require('node:test');
const assert = require('node:assert/strict');
const vm = require('node:vm');
const fs = require('node:fs');
const source = fs.readFileSync('js/admin.js', 'utf8');
function element() {
  return {value: '', hidden: false, disabled: false, textContent: '', children: [], events: {}, dataset: {},
    addEventListener(name, fn) { this.events[name] = fn; }, focus() {}, setAttribute() {},
    appendChild(child) { this.children.push(child); }, replaceChildren() { this.children = []; }};
}
function response(status, body = null) { return {status, ok: status >= 200 && status < 300, json: async () => body}; }
function environment(page, path, request) {
  const nodes = {}, document = {body: {dataset: {adminPage: page}},
    querySelector(key) { return nodes[key] || null; }, createElement: () => element()};
  const location = {pathname: path, href: ''}, calls = [];
  const context = {document, location, URLSearchParams, TextEncoder, Intl, Date, window: {confirm: () => false},
    fetch: async (url, options) => { calls.push({url, options}); return request(url, options); }};
  return {nodes, context, calls, location};
}
test('ログインはCSRF付きフォームで送信し、成功後にCSRFを再取得する', async () => {
  const env = environment('login', '/admin/login', (url) => url === '/api/csrf' ? response(200, {token: 'test', headerName: 'X-CSRF-TOKEN'}) : response(204));
  const form = element(), button = element(); form.elements = {username: {value: 'test-user'}, password: {value: 'test-password'}}; form.querySelector = () => button;
  env.nodes['#error'] = element(); env.nodes['#login-form'] = form;
  vm.runInNewContext(source, env.context);
  await form.events.submit({preventDefault() {}});
  assert.deepEqual(env.calls.map(call => call.url), ['/api/csrf', '/api/admin/login', '/api/csrf']);
  assert.equal(env.calls[1].options.headers['X-CSRF-TOKEN'], 'test');
  assert.match(env.calls[1].options.body, /username=test-user/);
  assert.equal(env.location.href, '/admin/reservations');
});
test('一覧の削除確認を取り消すとAPI通信を行わない', async () => {
  const env = environment('reservations', '/admin/reservations', () => response(200, [{id: 4, date: '2030-01-02', time: '12:00', people: 2, name: '<sample>', createdAt: '2030-01-01T12:00:00+09:00', version: 0}]));
  for (const id of ['error','list-view','detail-view','edit-view','retry','back-list','logout','search-form','clear-search','list-status','rows']) env.nodes['#'+id] = element();
  const form = env.nodes['#search-form']; form.elements = {id: {value: ''}, date: {value: ''}, sort: {value: 'createdAt'}, direction: {value: 'desc'}};
  vm.runInNewContext(source, env.context);
  await new Promise(resolve => setImmediate(resolve));
  const row = env.nodes['#rows'].children[0];
  assert.equal(row.children[4].textContent, '<sample>');
  const button = row.children[6].children[1];
  const before = env.calls.length;
  await button.events.click();
  assert.equal(env.calls.length, before);
});
test('更新競合時は入力を維持し、再取得まで古いversionで再送しない', async () => {
  let version = 2;
  const reservation = () => ({id: 4, workshopName: '体験', date: '2099-01-02', time: '12:00', people: 2, name: 'sample', email: 'sample@example.com', version});
  const env = environment('reservations', '/admin/reservations/4/edit', (url, options) => {
    if (url === '/api/csrf') return response(200, {token: 'csrf', headerName: 'X-CSRF-TOKEN'});
    if (options.method === 'PUT') return response(409, {message: 'conflict'});
    return response(200, reservation());
  });
  for (const id of ['error','list-view','detail-view','edit-view','retry','back-list','logout','edit-form','edit-id','edit-workshop','cancel-edit','date-error','time-error','people-error','name-error','email-error']) env.nodes['#'+id] = element();
  const form = env.nodes['#edit-form'], button = element();
  form.elements = Object.fromEntries(['date','time','people','name','email'].map(name => [name, element()]));
  form.elements.email.validity = {valid: true}; form.querySelector = () => button;
  vm.runInNewContext(source, env.context);
  await new Promise(resolve => setImmediate(resolve));
  form.elements.name.value = 'edited';
  await form.events.submit({preventDefault() {}});
  const put = env.calls.find(call => call.options.method === 'PUT');
  assert.equal(JSON.parse(put.options.body).version, 2);
  assert.equal(form.elements.name.value, 'edited');
  assert.equal(button.disabled, true);
  assert.equal(env.nodes['#retry'].hidden, false);
  version = 3; await env.nodes['#retry'].events.click();
  await new Promise(resolve => setImmediate(resolve));
  assert.equal(button.disabled, false);
  assert.equal(form.elements.name.value, 'sample');
});
