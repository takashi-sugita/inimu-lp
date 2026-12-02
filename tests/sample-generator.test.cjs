'use strict';
const test = require('node:test');
const assert = require('node:assert/strict');
const {generate, jstDate, names} = require('../js/sample-generator.js');
const now = new Date('2026-12-31T15:00:00Z');
const zero = () => 0;

test('JSTの年末・月末・うるう日を繰り上げる', () => {
  assert.equal(jstDate(1, now), '2027-01-02');
  assert.equal(jstDate(1, new Date('2024-02-28T15:00:00Z')), '2024-03-01');
  assert.equal(jstDate(1, new Date('2024-02-28T14:59:59Z')), '2024-02-29');
});
test('生成値の下限・上限、名前とメール形式', () => {
  const low = generate(null, zero, now);
  const high = generate(null, () => 0.999999999, now);
  assert.deepEqual([low.date, low.time, low.people, low.email], ['2027-01-02', '10:30', '1', 'demo-00000000@example.com']);
  assert.deepEqual([high.date, high.time, high.people], ['2027-01-31', '17:00', '10']);
  for (const value of [low, high]) { assert.ok(names.includes(value.name)); assert.match(value.email, /^demo-[0-9a-f]{8}@example\.com$/); }
});
test('全項目一致時は末尾を一度だけ変更し、個別の重複は許す', () => {
  const first = generate(null, zero, now);
  const second = generate(first, zero, now);
  assert.equal(second.email, 'demo-00000001@example.com');
  assert.equal(second.date, first.date);
  assert.equal(second.time, first.time);
  assert.equal(second.people, first.people);
  assert.equal(second.name, first.name);
});
test('16進数の最大値でも無限ループせず繰り上がる', () => {
  const random = () => 1 - 1 / 0x100000000;
  const first = generate(null, random, now);
  assert.equal(first.email, 'demo-ffffffff@example.com');
  assert.equal(generate(first, random, now).email, 'demo-00000000@example.com');
});
test('不正な乱数や例外は失敗として通知する', () => {
  assert.throws(() => generate(null, () => 1, now));
  assert.throws(() => generate(null, () => NaN, now));
  assert.throws(() => generate(null, () => { throw new Error('failure'); }, now));
});
test('30日・14時刻・10人数の各選択肢が境界値から生成される', () => {
  for (let i = 0; i < 30; i++) {
    const values = [(i + 0.5) / 30, 0, 0, 0, 0];
    assert.equal(generate(null, () => values.shift(), now).date, jstDate(i + 1, now));
  }
  for (let i = 0; i < 14; i++) {
    const values = [0, (i + 0.5) / 14, 0, 0, 0];
    const minutes = 630 + i * 30;
    assert.equal(generate(null, () => values.shift(), now).time, `${String(Math.floor(minutes / 60)).padStart(2, '0')}:${String(minutes % 60).padStart(2, '0')}`);
  }
  for (let i = 0; i < 10; i++) {
    const values = [0, 0, (i + 0.5) / 10, 0, 0];
    assert.equal(generate(null, () => values.shift(), now).people, String(i + 1));
  }
});
