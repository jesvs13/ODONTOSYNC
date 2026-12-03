(() => {
  'use strict';
  const userForm = document.querySelector('[data-institutional-form]');
  const openButtons = document.querySelectorAll('[data-open-user-dialog], [data-open-dentist-dialog]');
  const firstSurname = userForm?.querySelector('[name="primer_apellido"]');
  if (firstSurname) {
    const names = userForm.querySelector('[name="nombres"]');
    const secondSurname = userForm.querySelector('[name="segundo_apellido"]');
    const email = userForm.querySelector('[data-institutional-email]');
    const status = userForm.querySelector('[data-email-status]');
    const submit = userForm.querySelector('button[type="submit"]');
    const quota = userForm.querySelector('[data-creation-capacity]');
    let blocked = false;
    function syncButton() {
      if (!userForm.inert) submit.disabled = blocked || !email.value;
    }
    function refreshQuota() {
      if (!quota) return;
      const key = quota.dataset.dentistForm === 'true' ? 'dentist' :
        userForm.elements.rol.value === 'ADMINISTRADOR' ? 'admin' : 'reception';
      const labels = {admin:'administradores', reception:'recepcionistas', dentist:'odontólogos'};
      const used = Number(quota.dataset[key+'Used']);
      const limit = Number(quota.dataset[key+'Limit']);
      const full = used >= limit;
      blocked = full && userForm.elements.estado.value === 'ACTIVO';
      quota.classList.toggle('quota-full', full);
      quota.querySelector('[data-quota-title]').textContent = 'Cupos de '+labels[key];
      quota.querySelector('[data-quota-count]').textContent = used+' de '+limit;
      const progress = quota.querySelector('[data-quota-progress]');
      progress.max = Math.max(1,limit);
      progress.value = limit===0?1:Math.min(used,limit);
      quota.querySelector('[data-quota-message]').textContent = blocked
        ? 'Límite alcanzado para cuentas activas. Libera un cupo o solicita una ampliación.'
        : full ? 'Sin cupos activos. Este registro no ocupará un cupo mientras la cuenta o ficha permanezca sin activar.'
        : (limit-used)+' cupos disponibles. La disponibilidad se confirma al guardar.';
      syncButton();
    }
    userForm.elements.rol?.addEventListener('change', refreshQuota);
    userForm.elements.estado?.addEventListener('change', refreshQuota);
    refreshQuota();
    let timer;
    let revision = 0;
    let request;

    function refreshEmail() {
      const current = ++revision;
      clearTimeout(timer);
      request?.abort();
      email.value = '';
      submit.disabled = true;
      if (!names.value.trim() || !firstSurname.value.trim()) {
        status.textContent = 'Completa los nombres y el primer apellido.';
        return;
      }
      status.textContent = 'Consultando disponibilidad…';
      timer = setTimeout(async () => {
        request = new AbortController();
        const body = new URLSearchParams({
          accion: 'sugerir-correo',
          csrf: userForm.elements.csrf.value,
          nombres: names.value,
          primer_apellido: firstSurname.value,
          segundo_apellido: secondSurname.value
        });
        try {
          const response = await fetch(userForm.action, {
            method: 'POST', body, credentials: 'same-origin',
            signal: request.signal, cache: 'no-store'
          });
          const result = (await response.text()).trim();
          if (current !== revision) return;
          // El servidor devuelve usuario_acceso, no una dirección de correo.
          if (response.redirected || response.status === 401 || response.status === 403) {
            status.textContent = 'La sesión no permite consultar el usuario. Vuelve a iniciar sesión.';
            return;
          }
          if (!response.ok) {
            status.textContent = response.status === 400 ? result : 'No se pudo consultar la disponibilidad del usuario. Intenta nuevamente.';
            return;
          }
          if (!/^[a-z0-9][a-z0-9._+-]{0,149}$/.test(result)) {
            status.textContent = 'No se recibió un nombre de usuario válido. Actualiza la página e intenta nuevamente.';
            return;
          }
          email.value = result;
          status.textContent = 'Usuario propuesto. Se confirmará al registrar la cuenta.';
          syncButton();
        } catch (error) {
          if (current === revision && error.name !== 'AbortError') {
            status.textContent = 'No se pudo consultar el usuario. Intenta nuevamente.';
          }
        }
      }, 300);
    }
    [names, firstSurname, secondSurname].forEach(field => field.addEventListener('input', refreshEmail));
    userForm.addEventListener('submit', event => { if (!email.value || blocked) event.preventDefault(); });
    openButtons.forEach(button => button.addEventListener('click', () => { refreshQuota(); refreshEmail(); }));
    refreshEmail();
  }

})();
