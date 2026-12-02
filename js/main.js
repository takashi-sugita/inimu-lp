'use strict';
const menu = document.querySelector('.menu-toggle'), nav = document.querySelector('#navigation');
if (menu && nav) {
  const close = () => { nav.classList.remove('open'); menu.setAttribute('aria-expanded', 'false'); };
  menu.addEventListener('click', () => menu.setAttribute('aria-expanded', String(nav.classList.toggle('open'))));
  nav.querySelectorAll('a').forEach(a => a.addEventListener('click', close));
  document.addEventListener('keydown', e => { if (e.key === 'Escape' && nav.classList.contains('open')) { close(); menu.focus(); } });
  window.matchMedia('(min-width:761px)').addEventListener('change', close);
}
const fields = ['date', 'time', 'people', 'name', 'email'];
function showError(message) { const el = document.querySelector('#error'); if (el) { el.textContent = message; el.hidden = false; el.focus(); } }
function clearError() { const el = document.querySelector('#error'); if (el) el.hidden = true; }
async function request(path, options = {}) {
  const response = await fetch(path, {credentials: 'same-origin', cache: 'no-store', ...options});
  let body = null;
  if (response.status !== 204) { try { body = await response.json(); } catch { /* API以外の応答もエラーとして扱う。 */ } }
  if (!response.ok) { const error = new Error(body?.message || '処理できませんでした。時間をおいて再試行してください。'); error.status = response.status; error.body = body; throw error; }
  return body;
}
async function mutate(path, method, body) {
  const csrf = await request('/api/csrf');
  return request(path, {method, headers: {[csrf.headerName]: csrf.token, ...(body ? {'Content-Type': 'application/json'} : {})}, ...(body ? {body: JSON.stringify(body)} : {})});
}
const planStatus = document.querySelector('#plan-status');
if (planStatus) {
  const links = document.querySelectorAll('a[href="reserve.html"]'), retry = document.querySelector('#plan-retry');
  function enabled(value) { links.forEach(a => { a.setAttribute('aria-disabled', String(!value)); if (value) a.removeAttribute('tabindex'); else a.setAttribute('tabindex', '-1'); }); }
  links.forEach(a => a.addEventListener('click', e => { if (a.getAttribute('aria-disabled') === 'true') e.preventDefault(); }));
  async function loadPlan() {
    enabled(false); retry.hidden = true; planStatus.textContent = '体験情報を読み込んでいます。';
    try {
      const plans = await request('/api/workshops');
      if (!Array.isArray(plans)) throw new Error('invalid response');
      if (!plans.length) { planStatus.textContent = '現在、予約できる体験はありません。'; return; }
      const p = plans[0];
      const values = {name: p.name, price: `1人 ${Number(p.price).toLocaleString('ja-JP')}円`, duration: `約${p.durationMinutes}分`, fragrances: `${p.fragranceChoices}種類から${p.selectedFragrances}種類を選択`, takeHome: p.takeHome, location: p.location, hero: `約${p.durationMinutes}分 ／ 1人 ${Number(p.price).toLocaleString('ja-JP')}円`};
      document.querySelectorAll('[data-plan]').forEach(el => { el.textContent = values[el.dataset.plan]; });
      planStatus.textContent = ''; enabled(true);
    } catch { planStatus.textContent = '体験情報を取得できません。接続を確認し、再試行してください。'; retry.hidden = false; }
  }
  retry.addEventListener('click', loadPlan); loadPlan();
}
const form = document.querySelector('#booking');
if (form) {
  const retry = document.querySelector('#booking-retry'), sampleButton = document.querySelector('#sample'), submit = form.querySelector('[type="submit"]');
  let workshop = null, previous = null;
  function setReady(ready) { sampleButton.disabled = !ready; submit.disabled = !ready; form.querySelectorAll('input').forEach(input => { input.disabled = !ready; }); }
  function fieldError(name, message) { const el = document.querySelector(`#${name}-error`); if (el) { el.textContent = message || ''; el.hidden = !message; } }
  function clearFields() { fields.forEach(name => fieldError(name, '')); }
  async function initialize() {
    setReady(false); retry.hidden = true; clearError();
    try {
      const [plans, draft] = await Promise.all([request('/api/workshops'), request('/api/reservations/draft').catch(e => { if (e.status === 404) return null; throw e; })]);
      if (!Array.isArray(plans)) throw new Error('invalid response');
      if (!plans.length) { showError('現在、予約できる体験はありません。'); return; }
      workshop = plans[0]; document.querySelector('#booking-plan').textContent = `${workshop.name} / 約${workshop.durationMinutes}分`;
      form.elements.date.min = InimuSample.jstDate(1);
      if (draft && draft.workshopId === workshop.id) fields.forEach(name => { form.elements[name].value = draft[name]; });
      setReady(true);
    } catch { showError('体験情報または入力内容を取得できません。接続を確認して再試行してください。'); retry.hidden = false; }
  }
  retry.addEventListener('click', initialize);
  fields.forEach(name => form.elements[name].addEventListener('input', () => fieldError(name, '')));
  sampleButton.addEventListener('click', () => {
    // すべて生成・検証後に反映し、反映失敗時も入力を復元する。
    const old = Object.fromEntries(fields.map(name => [name, form.elements[name].value]));
    try {
      const generated = InimuSample.generate(previous);
      try { fields.forEach(name => { form.elements[name].value = generated[name]; }); }
      catch (e) { fields.forEach(name => { form.elements[name].value = old[name]; }); throw e; }
      previous = generated; clearFields(); clearError();
    } catch { showError('サンプル情報を生成できませんでした。もう一度お試しください。'); }
  });
  form.addEventListener('submit', async e => {
    e.preventDefault(); clearFields(); clearError();
    const data = Object.fromEntries(fields.map(name => [name, form.elements[name].value]));
    data.name = data.name.trim(); data.email = data.email.trim();
    const errors = {};
    if (!data.date || data.date < InimuSample.jstDate(1)) errors.date = '希望日は翌日以降を選択してください。';
    if (!/^(?:[01]\d|2[0-3]):[0-5]\d$/.test(data.time)) errors.time = '希望時間を正しく入力してください。';
    if (!/^(?:[1-9]|10)$/.test(data.people)) errors.people = '人数は1〜10の整数で入力してください。';
    if (!data.name || data.name.length > 80) errors.name = '氏名は1〜80文字で入力してください。';
    if (data.email.length > 254 || !/^[^@\s]+@example\.com$/i.test(data.email) || !form.elements.email.validity.valid) errors.email = 'example.comのメールアドレスを入力してください。';
    if (Object.keys(errors).length) { Object.entries(errors).forEach(([key, value]) => fieldError(key, value)); showError('入力内容を確認してください。'); return; }
    setReady(false);
    try { await mutate('/api/reservations/confirm', 'POST', {...data, people: Number(data.people), workshopId: workshop.id}); location.href = 'confirm.html'; }
    catch (error) { if (error.body?.fieldErrors) Object.entries(error.body.fieldErrors).forEach(([key, value]) => fieldError(key, value)); showError(error.status ? error.message : '通信できませんでした。接続を確認して再試行してください。'); setReady(true); }
  });
  initialize();
}
const view = document.querySelector('[data-booking-view]');
if (view) {
  const complete = view.dataset.bookingView === 'complete', retry = document.querySelector('#view-retry');
  let draft = null;
  async function load() {
    view.hidden = true; document.querySelector('#missing').hidden = true; retry.hidden = true; clearError();
    try {
      const data = await request(complete ? '/api/reservations/completed' : '/api/reservations/draft');
      if (!complete) draft = data;
      fields.concat(complete ? ['id', 'workshopName'] : []).forEach(name => { const el = view.querySelector(`[data-field="${name}"]`); if (el) el.textContent = String(data[name]) + (name === 'people' ? ' 名' : ''); });
      view.hidden = false;
    } catch (error) {
      if (error.status === 404) document.querySelector('#missing').hidden = false;
      else { showError('予約情報を取得できません。接続を確認して再試行してください。'); retry.hidden = false; }
    }
  }
  retry.addEventListener('click', load); load();
  const finish = document.querySelector('#finish');
  if (finish) finish.addEventListener('click', async () => {
    finish.disabled = true; clearError();
    try { await mutate('/api/reservations', 'POST', {draftToken: draft.draftToken}); location.href = 'complete.html'; }
    catch (error) { showError(error.status === 409 ? '確認内容の有効期限が切れたか変更されました。入力画面から再確認してください。' : '登録結果を確認できませんでした。同じ内容で再試行してください。'); finish.disabled = false; }
  });
}
// 戻る操作では予約状態だけを消し、管理者認証は維持する。
document.querySelectorAll('a[href="index.html"]').forEach(a => a.addEventListener('click', async e => {
  e.preventDefault(); if (a.getAttribute('aria-disabled') === 'true') return;
  a.setAttribute('aria-disabled', 'true'); clearError();
  try { await mutate('/api/reservations/draft', 'DELETE'); location.href = a.href; }
  catch { showError('予約状態を消去できませんでした。接続を確認して再試行してください。'); a.removeAttribute('aria-disabled'); }
}));
