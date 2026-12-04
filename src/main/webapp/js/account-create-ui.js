(() => {
  'use strict';
  const form = document.querySelector('[data-institutional-form]');
  const dialog = form?.closest('dialog');
  const template = dialog?.querySelector('[data-create-result-template]');
  if (!form || !dialog || !template || !window.fetch) return;

  let busy = false;
  let refreshRequired = false;
  const button = form.querySelector('button[type="submit"]');
  const originalLabel = button.textContent;
  // Nunca repetir una petición de alta si el resultado es incierto.
  const refresh = () => window.location.reload();
  const preventDismiss = event => {
    if (busy) { event.preventDefault(); event.stopImmediatePropagation(); }
  };
  dialog.addEventListener('click', preventDismiss, true);
  dialog.addEventListener('cancel', preventDismiss, true);
  dialog.addEventListener('close', () => { if (refreshRequired) refresh(); });

  function fail(message) {
    refreshRequired = true;
    const error = document.createElement('div');
    error.className = 'alert danger';
    error.setAttribute('role', 'alert');
    error.textContent = message + ' Actualiza el listado antes de volver a intentarlo.';
    const reload = document.createElement('button');
    reload.type = 'button';
    reload.className = 'btn secondary';
    reload.textContent = 'Actualizar listado';
    reload.addEventListener('click', refresh);
    form.before(error, reload);
    reload.focus();
    window.OdontoAlerts?.show(error.textContent, 'error');
  }

  form.addEventListener('submit', async event => {
    // El script existente de disponibilidad puede haber impedido el envío.
    if (event.defaultPrevented) return;
    event.preventDefault();
    if (busy || refreshRequired || button.disabled) return;
    const body = new URLSearchParams(new FormData(form));
    body.set('respuesta', 'modal');
    busy = true;
    dialog.setAttribute('aria-busy', 'true');
    form.inert = true;
    button.disabled = true;
    button.textContent = 'Registrando…';
    try {
      const response = await fetch(form.action, {
        method: 'POST', body, credentials: 'same-origin', cache: 'no-store', redirect: 'error'
      });
      if (response.headers.get('X-OdontoSync-Create') !== '1') throw new Error('Respuesta no reconocida');
      const result = new URLSearchParams(await response.text());
      if (!response.ok) {
        fail(result.get('error') || 'No se pudo confirmar el registro.');
        return;
      }
      const username = result.get('usuario');
      const sent = result.get('enviado');
      if (!username || !['0', '1'].includes(sent) || !result.has('mensaje')) throw new Error('Respuesta incompleta');
      const content = template.content.cloneNode(true);
      content.querySelector('[data-create-username]').value = username;
      const email = result.get('destinatario');
      if (email) content.querySelector('[data-create-destination]').value = email;
      else content.querySelector('[data-create-destination-row]').remove();
      const delivery = content.querySelector('[data-create-delivery]');
      delivery.classList.add(sent === '1' ? 'success' : 'danger');
      delivery.textContent = result.get('mensaje');
      content.querySelector('[data-create-instructions]').textContent = sent === '1'
        ? 'El titular deberá establecer su contraseña mediante el enlace e iniciar sesión con su código OTP.'
        : 'Para volver a enviar el enlace, verifica el correo y estado de la cuenta en Usuarios y selecciona Restablecer contraseña.';
      const done = content.querySelector('[data-create-done]');
      done.addEventListener('click', () => dialog.close());
      refreshRequired = true;
      dialog.replaceChildren(content);
      dialog.setAttribute('aria-labelledby', 'account-create-title');
      done.focus();
    } catch (_) {
      fail('No se pudo confirmar el resultado. La cuenta podría haberse registrado.');
    } finally {
      busy = false;
      dialog.removeAttribute('aria-busy');
      if (form.isConnected) {
        form.inert = refreshRequired;
        button.disabled = refreshRequired;
        button.textContent = originalLabel;
      }
    }
  });
})();
