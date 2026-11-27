'use strict';

(() => {
  const notice = document.querySelector('.site-notice');
  const checkbox = document.querySelector('#site-notice-check');
  if (!notice || !checkbox) return;

  const showNotice = () => {
    if (notice.open) return;
    checkbox.checked = false;
    notice.showModal();
    checkbox.focus();
  };

  notice.addEventListener('cancel', (event) => event.preventDefault());
  checkbox.addEventListener('change', () => {
    if (checkbox.checked) notice.close();
  });
  document.querySelectorAll('a[href="#top"]').forEach((link) => {
    link.addEventListener('click', showNotice);
  });
  showNotice();
})();
