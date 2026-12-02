'use strict';
(() => {
  const $ = selector => document.querySelector(selector);
  const errorBox = $('#error');
  const loginPage = document.body.dataset.adminPage === 'login';
  const editFields = ['date', 'time', 'people', 'name', 'email'];

  function showError(message) { errorBox.textContent = message; errorBox.hidden = false; errorBox.focus(); }
  function clearError() { errorBox.hidden = true; errorBox.textContent = ''; }
  function message(error) {
    switch (error.status) {
      case 400: return error.body?.message || '入力内容を確認してください。';
      case 401: return loginPage ? 'ログインIDまたはパスワードを確認してください。' : 'ログインの有効期限が切れました。再ログインしてください。';
      case 403: return '操作できません。ページを再読み込みし、解決しない場合は再ログインしてください。';
      case 404: return '対象の予約が見つかりません。一覧に戻って確認してください。';
      case 409: return '他の操作により内容が変更されています。最新情報を再取得してください。';
      case 429: return 'ログインの試行回数が上限に達しました。15分後に再試行してください。';
      default: return '処理できませんでした。接続を確認し、時間をおいて再試行してください。';
    }
  }
  async function request(path, options = {}) {
    const response = await fetch(path, {credentials: 'same-origin', cache: 'no-store', ...options});
    let body = null;
    if (response.status !== 204) { try { body = await response.json(); } catch { /* エラーを共通の案内に変換する。 */ } }
    if (!response.ok) {
      const error = new Error('request failed'); error.status = response.status; error.body = body;
      if (response.status === 401 && !loginPage) location.href = '/admin/login';
      throw error;
    }
    return body;
  }
  async function mutate(path, method, body, formEncoded = false) {
    // セッション変更後やトークン期限切れの再操作でも最新のCSRF値を使う。
    const csrf = await request('/api/csrf');
    const headers = {[csrf.headerName]: csrf.token};
    if (body != null) headers['Content-Type'] = formEncoded ? 'application/x-www-form-urlencoded;charset=UTF-8' : 'application/json';
    return request(path, {method, headers, ...(body != null ? {body: formEncoded ? new URLSearchParams(body).toString() : JSON.stringify(body)} : {})});
  }
  if (loginPage) {
    const form = $('#login-form'), button = form.querySelector('button[type="submit"]');
    form.addEventListener('submit', async event => {
      event.preventDefault(); clearError();
      const username = form.elements.username.value, password = form.elements.password.value;
      if (!username || username.length > 64 || !password || new TextEncoder().encode(password).length > 72) {
        showError('IDは1〜64文字、パスワードは1〜72バイトで入力してください。'); return;
      }
      button.disabled = true;
      try {
        await mutate('/api/admin/login', 'POST', {username, password}, true);
        // ログインによるセッションID変更後はCSRFを取り直す。
        await request('/api/csrf');
        location.href = '/admin/reservations';
      } catch (error) { form.elements.password.value = ''; showError(message(error)); button.disabled = false; }
    });
    return;
  }

  const list = $('#list-view'), detail = $('#detail-view'), edit = $('#edit-view'), retry = $('#retry');
  const path = location.pathname.match(/^\/admin\/reservations(?:\/([^/]+)(\/edit)?)?\/?$/);
  const id = path?.[1];
  const view = !id ? list : path?.[2] ? edit : detail;
  let current = null;
  let loading = false;
  function setRetry(enabled) { retry.hidden = !enabled; }
  function formatTime(value) { return value ? String(value).replace('T', ' ').replace('+09:00', ' JST') : ''; }
  function jstTomorrow() {
    const parts = Object.fromEntries(new Intl.DateTimeFormat('en-CA', {timeZone: 'Asia/Tokyo', year: 'numeric', month: '2-digit', day: '2-digit'}).formatToParts(new Date()).map(part => [part.type, part.value]));
    return new Date(Date.UTC(+parts.year, +parts.month - 1, +parts.day + 1)).toISOString().slice(0, 10);
  }
  function displayFailure(error) {
    showError(message(error));
    setRetry(error.status !== 401);
    if (id) $('#back-list').hidden = false;
  }
  async function remove(reservation, button) {
    if (!window.confirm(`予約ID ${reservation.id} を削除しますか？`)) return;
    button.disabled = true; clearError();
    try {
      await mutate(`/api/admin/reservations/${encodeURIComponent(reservation.id)}?version=${encodeURIComponent(reservation.version)}`, 'DELETE');
      if (view === list) await loadList(); else location.href = '/admin/reservations';
    } catch (error) { displayFailure(error); button.disabled = false; }
  }
  function cell(row, value) { const td = document.createElement('td'); td.textContent = value == null ? '' : String(value); row.appendChild(td); return td; }
  function displayRows(data) {
    const rows = $('#rows'); rows.replaceChildren();
    $('#list-status').textContent = data.length ? `${data.length}件の予約があります。` : '該当する予約がありません。';
    data.forEach(reservation => {
      const row = document.createElement('tr');
      [reservation.id, reservation.date, reservation.time, `${reservation.people}名`, reservation.name, formatTime(reservation.createdAt)].forEach(value => cell(row, value));
      const actions = cell(row, '');
      const link = document.createElement('a'); link.className = 'table-action'; link.href = `/admin/reservations/${encodeURIComponent(reservation.id)}`; link.textContent = '詳細'; actions.appendChild(link);
      const button = document.createElement('button'); button.type = 'button'; button.className = 'secondary danger table-action'; button.textContent = '削除';
      button.setAttribute('aria-label', `予約ID ${reservation.id} を削除`); button.addEventListener('click', () => remove(reservation, button)); actions.appendChild(button);
      rows.appendChild(row);
    });
  }
  async function loadList() {
    if (loading) return;
    const form = $('#search-form'), params = new URLSearchParams();
    const searchId = form.elements.id.value.trim();
    if (searchId && (!/^[0-9]+$/.test(searchId) || /^0+$/.test(searchId))) { showError('予約IDは正の整数で入力してください。'); return; }
    if (searchId) params.set('id', searchId);
    if (form.elements.date.value) params.set('date', form.elements.date.value);
    params.set('sort', form.elements.sort.value); params.set('direction', form.elements.direction.value);
    loading = true; clearError(); setRetry(false); $('#list-status').textContent = '読み込み中です。';
    try {
      const data = await request(`/api/admin/reservations?${params}`);
      if (!Array.isArray(data)) throw new Error('invalid response');
      displayRows(data);
    } catch (error) { $('#rows').replaceChildren(); $('#list-status').textContent = ''; displayFailure(error); }
    finally { loading = false; }
  }
  function setFieldError(name, value) { const el = $(`#${name}-error`); el.textContent = value || ''; el.hidden = !value; }
  function populate(reservation) {
    current = reservation; $('#back-list').hidden = true;
    if (view === detail) {
      detail.querySelectorAll('[data-field]').forEach(el => { const field = el.dataset.field; el.textContent = field.endsWith('At') ? formatTime(reservation[field]) : String(reservation[field]); });
      $('#edit-link').href = `/admin/reservations/${encodeURIComponent(id)}/edit`;
    } else {
      const form = $('#edit-form');
      $('#edit-id').textContent = String(reservation.id); $('#edit-workshop').textContent = reservation.workshopName;
      editFields.forEach(name => { form.elements[name].value = reservation[name]; setFieldError(name, ''); });
      form.elements.date.min = jstTomorrow();
      $('#cancel-edit').href = `/admin/reservations/${encodeURIComponent(id)}`;
      form.querySelector('button[type="submit"]').disabled = false;
    }
    view.hidden = false;
  }
  async function loadOne() {
    clearError(); setRetry(false); current = null; view.hidden = true;
    try { populate(await request(`/api/admin/reservations/${encodeURIComponent(id)}`)); }
    catch (error) { displayFailure(error); }
  }
  $('#logout').addEventListener('click', async event => {
    const button = event.currentTarget; button.disabled = true; clearError();
    try { await mutate('/api/admin/logout', 'POST'); location.href = '/admin/login'; }
    catch (error) { showError(message(error)); button.disabled = false; }
  });
  retry.addEventListener('click', () => { if (id) loadOne(); else loadList(); });
  if (!path) { showError('画面のURLを確認してください。'); $('#back-list').hidden = false; return; }
  if (view === list) {
    list.hidden = false;
    $('#search-form').addEventListener('submit', event => { event.preventDefault(); loadList(); });
    $('#clear-search').addEventListener('click', () => { $('#search-form').reset(); loadList(); });
    loadList();
  } else if (view === detail) {
    $('#delete-detail').addEventListener('click', event => { if (current) remove(current, event.currentTarget); });
    loadOne();
  } else {
    const form = $('#edit-form');
    editFields.forEach(name => form.elements[name].addEventListener('input', () => setFieldError(name, '')));
    form.addEventListener('submit', async event => {
      event.preventDefault(); if (!current) return;
      clearError(); editFields.forEach(name => setFieldError(name, ''));
      const data = Object.fromEntries(editFields.map(name => [name, form.elements[name].value]));
      data.name = data.name.trim(); data.email = data.email.trim();
      const errors = {};
      if (!data.date || data.date < jstTomorrow()) errors.date = '希望日は翌日以降を選択してください。';
      if (!/^(?:[01]\d|2[0-3]):[0-5]\d$/.test(data.time)) errors.time = '希望時刻を正しく入力してください。';
      if (!/^(?:[1-9]|10)$/.test(data.people)) errors.people = '人数は1〜10の整数で入力してください。';
      if (!data.name || data.name.length > 80) errors.name = '氏名は1〜80文字で入力してください。';
      if (data.email.length > 254 || !/^[^@\s]+@example\.com$/i.test(data.email) || !form.elements.email.validity.valid) errors.email = 'example.comのメールアドレスを入力してください。';
      if (Object.keys(errors).length) { Object.entries(errors).forEach(([key, value]) => setFieldError(key, value)); showError('入力内容を確認してください。'); return; }
      const button = form.querySelector('button[type="submit"]'); button.disabled = true;
      try {
        await mutate(`/api/admin/reservations/${encodeURIComponent(id)}`, 'PUT', {...data, people: Number(data.people), version: current.version});
        location.href = `/admin/reservations/${encodeURIComponent(id)}`;
      } catch (error) {
        if (error.body?.fieldErrors) Object.entries(error.body.fieldErrors).forEach(([key, value]) => { if (editFields.includes(key)) setFieldError(key, value); });
        displayFailure(error);
        // 競合時には古いversionでの再送を防ぎ、再取得を必須にする。
        if (error.status !== 409) button.disabled = false;
      }
    });
    loadOne();
  }
})();
