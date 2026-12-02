'use strict';
const test = require('node:test');
const assert = require('node:assert/strict');
const vm = require('node:vm');
const fs = require('node:fs');
const {generate, jstDate} = require('../js/sample-generator.js');

test('サンプル生成は通信せず、一括設定し、編集後も直前生成値と比較する', async () => {
  function element() { return {value: '', hidden: false, disabled: false, validity: {valid: true}, events: {}, addEventListener(name, fn) { this.events[name] = fn; }, focus() {}}; }
  const names = ['date', 'time', 'people', 'name', 'email'];
  const inputs = Object.fromEntries(names.map(name => [name, element()]));
  const submit = element(), sample = element(), error = element(), retry = element(), plan = element();
  const errors = Object.fromEntries(names.map(name => [`#${name}-error`, element()]));
  const form = {elements: inputs, events: {}, querySelector: () => submit, querySelectorAll: () => Object.values(inputs), addEventListener(name, fn) { this.events[name] = fn; }};
  const nodes = {'#booking': form, '#booking-retry': retry, '#sample': sample, '#error': error, '#booking-plan': plan, ...errors};
  const calls = [];
  let fail = false;
  const sampleApi = {jstDate, generate(previous) { if (fail) throw new Error('test'); return generate(previous, () => 0, new Date('2030-01-01T00:00:00Z')); }};
  const context = {document: {querySelector: key => nodes[key] || null, querySelectorAll: () => []},
    fetch: async (path, options) => {
      calls.push({path, options});
      if (path.endsWith('draft')) return {status: 404, ok: false, json: async () => ({})};
      if (path === '/api/csrf') return {status: 200, ok: true, json: async () => ({headerName: 'X-CSRF-TOKEN', token: 'test'})};
      if (path.endsWith('/confirm')) return {status: 200, ok: true, json: async () => ({})};
      return {status: 200, ok: true, json: async () => [{id: 1, name: '体験', durationMinutes: 60}]};
    },
    InimuSample: sampleApi, location: {href: ''}, console};
  vm.runInNewContext(fs.readFileSync('js/main.js', 'utf8'), context);
  await new Promise(resolve => setImmediate(resolve));
  assert.equal(sample.disabled, false);
  const beforeCalls = calls.length;
  sample.events.click();
  const first = Object.fromEntries(names.map(name => [name, inputs[name].value]));
  assert.deepEqual(Object.values(first), ['2030-01-02', '10:30', '1', 'サンプル花子', 'demo-00000000@example.com']);
  inputs.name.value = '手動編集';
  sample.events.click();
  assert.equal(inputs.email.value, 'demo-00000001@example.com');
  inputs.name.value = '保持する入力';
  const old = Object.fromEntries(names.map(name => [name, inputs[name].value]));
  fail = true; sample.events.click();
  assert.deepEqual(Object.fromEntries(names.map(name => [name, inputs[name].value])), old);
  assert.equal(error.hidden, false);
  assert.equal(calls.length, beforeCalls);
  assert.equal(context.location.href, '');
  // 反映中の例外でも先に設定した欄を含めて復元する。
  fail = false;
  let peopleValue = inputs.people.value, throwOnce = true;
  Object.defineProperty(inputs.people, 'value', {get() { return peopleValue; }, set(value) {
    if (throwOnce && value === '1') { throwOnce = false; throw new Error('assignment failed'); }
    peopleValue = value;
  }});
  sample.events.click();
  assert.deepEqual(Object.fromEntries(names.map(name => [name, inputs[name].value])), old);
  assert.equal(error.hidden, false);
  assert.equal(calls.length, beforeCalls);
  // 生成後の各入力欄は編集可能で、生成条件外の正しい手入力も送信できる。
  inputs.date.value = '2031-02-01'; inputs.time.value = '23:17'; inputs.people.value = '10';
  inputs.name.value = '別の架空名'; inputs.email.value = 'other@example.com';
  await form.events.submit({preventDefault() {}});
  const sent = calls.find(call => call.path === '/api/reservations/confirm');
  const payload = JSON.parse(sent.options.body);
  assert.equal(payload.workshopId, 1);
  assert.deepEqual([payload.date, payload.time, payload.people, payload.name, payload.email], ['2031-02-01', '23:17', 10, '別の架空名', 'other@example.com']);
  assert.equal(context.location.href, 'confirm.html');
});
