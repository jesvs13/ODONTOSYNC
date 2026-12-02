(() => {
  'use strict';
  const token = document.getElementById('patientSurveyToken');
  if (token) {
    const value = window.location.hash.slice(1) || token.value;
    if (/^[A-Za-z0-9_-]{43}$/.test(value)) {
      token.value = value;
      document.getElementById('sendSurvey').disabled = false;
      document.getElementById('surveyLinkStatus').textContent = '';
    }
  }
  const copy = document.getElementById('copySurvey');
  if (copy) copy.addEventListener('click', async () => {
    const input = document.getElementById('surveyLink');
    try { await navigator.clipboard.writeText(input.value); document.getElementById('copySurveyStatus').textContent = 'Enlace copiado.'; }
    catch { input.focus(); input.select(); document.getElementById('copySurveyStatus').textContent = 'Selecciona y copia el enlace.'; }
  });
})();
