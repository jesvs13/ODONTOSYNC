/* Native authentication POSTs: no fetch, no credentials logged or stored. */
(() => {
  'use strict';
  const forms = Array.from(document.querySelectorAll('form[data-auth-loading]'));
  if (!forms.length) return;
  const buttons = forms.flatMap(form => Array.from(form.querySelectorAll('button[type="submit"]')));
  const original = new Map(buttons.map(button => [button, {html:button.innerHTML, disabled:button.disabled}]));
  const status = document.querySelector('[data-auth-status]');
  let pending = false;
  function reset() {
    pending = false;
    for (const [button, state] of original) {
      button.innerHTML = state.html;
      button.disabled = state.disabled;
      button.classList.remove('lp-is-loading');
    }
    forms.forEach(form => form.removeAttribute('aria-busy'));
    if (status) status.textContent = '';
  }
  // Only fires after native constraint validation, and never bypasses a cancelled submit.
  window.addEventListener('submit', event => {
    const form = event.target;
    if (!forms.includes(form) || event.defaultPrevented) return;
    if (pending) { event.preventDefault(); return; }
    pending = true;
    form.setAttribute('aria-busy','true');
    const button = event.submitter || form.querySelector('button[type="submit"]');
    // All current submit buttons are unnamed; leave any future named submitter enabled
    // so its successful-control value is retained in the native POST payload.
    buttons.forEach(item => { if (item !== button || !item.name) item.disabled = true; });
    if (button) {
      button.classList.add('lp-is-loading');
      const spinner = document.createElement('span');
      spinner.className = 'lp-spinner';
      spinner.setAttribute('aria-hidden','true');
      button.replaceChildren(spinner, document.createTextNode(form.dataset.authLoading));
    }
    if (status) status.textContent = form.dataset.authMessage || form.dataset.authLoading;
  });
  // Restores controls when navigating back/forward from a submitted page.
  window.addEventListener('pageshow', reset);
})();
