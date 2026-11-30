(() => {
  'use strict';
  const confirmation = document.querySelector('[data-attention-saved]');
  const recipe = document.querySelector('[data-clinical-dialog="recipe"]');
  if (confirmation && !recipe?.hasAttribute('data-reopen-recipe')) {
    confirmation.showModal();
    confirmation.querySelector('[data-attention-next="recipe"]')?.addEventListener('click', () => {
      confirmation.close();
      if (recipe && !recipe.open) recipe.showModal();
    });
  }
  // The form never gets replaced or submitted when reading clinical history.
  const form = document.querySelector('[data-attention-form]');
  if (!form) return;
  let submitting = false;
  form.addEventListener('submit', event => {
    if (submitting) { event.preventDefault(); return; }
    submitting = true;
    const button = form.querySelector('button[type="submit"]');
    if (button) { button.disabled = true; button.textContent = 'Guardando atención…'; }
  });
  window.addEventListener('pageshow', () => {
    if (!submitting) return;
    submitting = false;
    const button = form.querySelector('button[type="submit"]');
    if (button) { button.disabled = false; button.textContent = button.dataset.originalLabel; }
  });
  const button = form.querySelector('button[type="submit"]');
  if (button) button.dataset.originalLabel = button.textContent;
})();
