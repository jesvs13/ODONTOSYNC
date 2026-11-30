(() => {
  'use strict';

  const dialogs = Array.from(
    document.querySelectorAll('[data-clinical-dialog]')
  );

  const findDialog = (name) =>
    dialogs.find((dialog) => dialog.dataset.clinicalDialog === name);

  document.querySelectorAll('[data-open-clinical-dialog]').forEach((button) => {
    button.addEventListener('click', () => {
      const dialog = findDialog(button.dataset.openClinicalDialog);
      if (dialog && !dialog.open) dialog.showModal();
    });
  });

  document.querySelectorAll('[data-close-clinical-dialog]').forEach((button) => {
    button.addEventListener('click', () => {
      const dialog = button.closest('dialog');
      if (dialog?.open) dialog.close();
    });
  });

  dialogs.forEach((dialog) => {
    dialog.addEventListener('click', (event) => {
      const box = dialog.getBoundingClientRect();
      const inside = event.clientX >= box.left
        && event.clientX <= box.right
        && event.clientY >= box.top
        && event.clientY <= box.bottom;

      if (!inside && dialog.open) dialog.close();
    });
  });


  const recipeForm = document.querySelector('[data-structured-recipe-form]');
  if (recipeForm) {
    const items = recipeForm.querySelector('[data-recipe-items]');
    const add = recipeForm.querySelector('[data-add-med]');
    const count = recipeForm.querySelector('[data-recipe-count]');
    const blank = items.querySelector('[data-recipe-item]').cloneNode(true);
    const MAX_ITEMS = 30;
    blank.querySelectorAll('input, textarea').forEach((field) => {
      field.value = '';
      field.defaultValue = '';
    });
    const refreshItems = () => {
      const rows = Array.from(items.querySelectorAll('[data-recipe-item]'));
      rows.forEach((row, index) => {
        row.querySelector('[data-med-number]').textContent = String(index + 1);
        const remove = row.querySelector('[data-remove-med]');
        remove.disabled = rows.length === 1;
        remove.setAttribute('aria-label', `Retirar medicamento ${index + 1}`);
      });
      add.disabled = rows.length >= MAX_ITEMS;
      count.textContent = `${rows.length} ${rows.length === 1 ? 'medicamento' : 'medicamentos'}`;
    };
    add.addEventListener('click', () => {
      if (items.children.length >= MAX_ITEMS) return;
      const row = blank.cloneNode(true);
      items.append(row);
      refreshItems();
      row.querySelector('input').focus();
    });
    items.addEventListener('click', (event) => {
      const button = event.target.closest('[data-remove-med]');
      if (!button || items.children.length <= 1) return;
      button.closest('[data-recipe-item]').remove();
      refreshItems();
      add.focus();
    });
    recipeForm.addEventListener('submit', (event) => {
      if (recipeForm.dataset.submitting === 'true') {
        event.preventDefault();
        return;
      }
      recipeForm.dataset.submitting = 'true';
      const submit = recipeForm.querySelector('button[type="submit"]');
      submit.disabled = true;
      submit.textContent = 'Emitiendo receta…';
    });
    window.addEventListener('pageshow', () => {
      recipeForm.dataset.submitting = 'false';
      const submit = recipeForm.querySelector('button[type="submit"]');
      submit.disabled = false;
      submit.textContent = 'Emitir receta';
    });
    refreshItems();
    const dialog = recipeForm.closest('dialog');
    if (dialog.hasAttribute('data-reopen-recipe') && !dialog.open) dialog.showModal();
  }

  const recipeViewDialog = document.querySelector('[data-recipe-view-dialog]');
  const recipeViewId = recipeViewDialog?.querySelector('[data-recipe-view-id]');
  const recipeViewDate = recipeViewDialog?.querySelector('[data-recipe-view-date]');
  const recipeViewPrescription = recipeViewDialog?.querySelector('[data-recipe-view-prescription]');
  const recipeViewPdf = recipeViewDialog?.querySelector('[data-recipe-view-pdf]');
  const recipeViewWhatsapp = recipeViewDialog?.querySelector('[data-recipe-view-whatsapp]');

  document.querySelectorAll('[data-open-recipe-view]').forEach((button) => {
    button.addEventListener('click', () => {
      if (!recipeViewDialog) return;

      if (recipeViewId) recipeViewId.textContent = button.dataset.recipeId || '';
      if (recipeViewDate) recipeViewDate.textContent = button.dataset.recipeDate || '';
      const prescription = button.closest('.consultation-entry')?.querySelector('template[data-recipe-prescription]');
      if (!prescription || !recipeViewPrescription) return;
      recipeViewPrescription.replaceChildren(prescription.content.cloneNode(true));

      if (recipeViewPdf) {
        recipeViewPdf.href = button.dataset.recipePdf || '#';
      }

      if (recipeViewWhatsapp) {
        const whatsappUrl = button.dataset.recipeWhatsapp || '';
        recipeViewWhatsapp.href = whatsappUrl || '#';
        recipeViewWhatsapp.dataset.pdfUrl = button.dataset.recipePdf || '';
        recipeViewWhatsapp.hidden = !whatsappUrl;
      }

      if (!recipeViewDialog.open) recipeViewDialog.showModal();
    });
  });

  document.querySelectorAll('[data-close-recipe-view]').forEach((button) => {
    button.addEventListener('click', () => {
      if (recipeViewDialog?.open) recipeViewDialog.close();
    });
  });

  if (recipeViewDialog) {
    recipeViewDialog.addEventListener('close', () => {
      recipeViewPrescription?.replaceChildren();
    });
    recipeViewDialog.addEventListener('click', (event) => {
      const box = recipeViewDialog.getBoundingClientRect();
      const inside = event.clientX >= box.left
        && event.clientX <= box.right
        && event.clientY >= box.top
        && event.clientY <= box.bottom;

      if (!inside && recipeViewDialog.open) recipeViewDialog.close();
    });
  }

  if (recipeViewWhatsapp) {
    recipeViewWhatsapp.addEventListener('click', (event) => {
      if (!recipeViewWhatsapp.href || recipeViewWhatsapp.hidden) return;

      event.preventDefault();

      const whatsappUrl = recipeViewWhatsapp.href;
      const pdfUrl = recipeViewWhatsapp.dataset.pdfUrl;
      const whatsappWindow = window.open('about:blank', '_blank');

      if (pdfUrl) {
        const download = document.createElement('a');
        download.href = pdfUrl;
        download.hidden = true;
        document.body.appendChild(download);
        download.click();
        download.remove();
      }

      if (whatsappWindow) {
        try {
          whatsappWindow.opener = null;
        } catch (_) {
          // No afecta el flujo si el navegador restringe opener.
        }
        whatsappWindow.location.href = whatsappUrl;
      } else {
        window.location.href = whatsappUrl;
      }
    });
  }
})();
