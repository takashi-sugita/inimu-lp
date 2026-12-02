'use strict';
// 日時と乱数を外から渡せるようにし、日付境界や同じ乱数を再現可能にする。
(function (root) {
  const names = ['サンプル花子', 'サンプル太郎', '香り 花', '調香 未来'];
  function jstDate(offset, now = new Date()) {
    const parts = Object.fromEntries(new Intl.DateTimeFormat('en-CA', {
      timeZone: 'Asia/Tokyo', year: 'numeric', month: '2-digit', day: '2-digit'
    }).formatToParts(now).map(p => [p.type, p.value]));
    return new Date(Date.UTC(+parts.year, +parts.month - 1, +parts.day + offset)).toISOString().slice(0, 10);
  }
  function generate(previous = null, random = Math.random, now = new Date()) {
    function pick(n) {
      const value = random();
      if (!Number.isFinite(value) || value < 0 || value >= 1) throw new Error('乱数を生成できませんでした。');
      return Math.floor(value * n);
    }
    const date = jstDate(pick(30) + 1, now);
    const minutes = 630 + pick(14) * 30;
    const sample = {date, time: `${String(Math.floor(minutes / 60)).padStart(2, '0')}:${String(minutes % 60).padStart(2, '0')}`,
      people: String(pick(10) + 1), name: names[pick(names.length)],
      email: `demo-${pick(0x100000000).toString(16).padStart(8, '0')}@example.com`};
    if (previous && Object.keys(sample).every(key => sample[key] === previous[key])) {
      const suffix = (parseInt(sample.email.slice(5, 13), 16) + 1) % 0x100000000;
      sample.email = `demo-${suffix.toString(16).padStart(8, '0')}@example.com`;
    }
    if (sample.date < jstDate(1, now) || sample.date > jstDate(30, now) ||
        !/^\d{2}:\d{2}$/.test(sample.time) || !/^(?:[1-9]|10)$/.test(sample.people) ||
        !names.includes(sample.name) || !/^demo-[0-9a-f]{8}@example\.com$/.test(sample.email)) {
      throw new Error('サンプルを生成できませんでした。');
    }
    return sample;
  }
  const api = {generate, jstDate, names};
  if (typeof module !== 'undefined' && module.exports) module.exports = api;
  root.InimuSample = api;
})(globalThis);
