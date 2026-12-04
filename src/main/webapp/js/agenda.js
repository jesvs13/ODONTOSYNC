(() => {
  'use strict';

  const dialog = document.querySelector('[data-agenda-dialog]');
  const openButtons = document.querySelectorAll('[data-open-agenda-editor]');

  function openDialog() {
    if (dialog && !dialog.open) dialog.showModal();
  }

  openButtons.forEach((button) => {
    button.addEventListener('click', openDialog);
  });

  if (dialog?.dataset?.autoOpen === 'true') {
    openDialog();
  }

  if (dialog) {
    dialog.addEventListener('click', (event) => {
      const box = dialog.getBoundingClientRect();
      const inside = event.clientX >= box.left
        && event.clientX <= box.right
        && event.clientY >= box.top
        && event.clientY <= box.bottom;

      if (!inside) dialog.close();
    });
  }

  const dentist = document.getElementById('agenda-dentist');
  const patient = document.getElementById('agenda-patient');
  const specialty = document.getElementById('agenda-specialty');
  const help = document.getElementById('agenda-specialty-help');
  if (!dentist || !specialty) return;

  // Conservamos el catálogo completo recibido del servidor y mostramos
  // únicamente las especialidades asociadas al odontólogo seleccionado.
  const catalog = Array.from(specialty.options)
    .filter((option) => option.value && option.dataset.retained !== 'true')
    .map((option) => ({ value: option.value, label: option.textContent }));

  function syncSpecialties() {
    const previousValue = specialty.value;
    const selectedDentist = dentist.options[dentist.selectedIndex];
    const rawIds = selectedDentist?.dataset?.specialties || '';
    const allowed = new Set(
      rawIds.split(',').map((id) => id.trim()).filter((id) => catalog.some((item) => item.value === id))
    );

    const original = specialty.dataset;
    const canRetain = Boolean(original.originalSpecialty)
      && dentist.value === original.originalDentist && patient?.value === original.originalPatient;
    const retained = canRetain && !allowed.has(original.originalSpecialty);

    specialty.replaceChildren();

    const emptyOption = document.createElement('option');
    emptyOption.value = '';
    emptyOption.textContent = 'Sin especificar';
    specialty.appendChild(emptyOption);

    for (const item of catalog) {
      if (!allowed.has(item.value)) continue;

      const option = document.createElement('option');
      option.value = item.value;
      option.textContent = item.label;
      specialty.appendChild(option);
    }

    if (retained) {
      const option = document.createElement('option');
      option.value = original.originalSpecialty;
      option.textContent = `${original.originalLabel} · Asignación anterior (no disponible para nuevas citas)`;
      specialty.appendChild(option);
    }

    if (previousValue && (allowed.has(previousValue) || (retained && previousValue === original.originalSpecialty))) {
      specialty.value = previousValue;
    } else {
      specialty.value = '';
    }

    const hasDentist = Boolean(dentist.value);
    specialty.disabled = !hasDentist || (allowed.size === 0 && !retained);

    if (!help) return;

    if (!hasDentist) {
      help.textContent =
        'Primero selecciona un odontólogo. Solo se mostrarán sus especialidades activas en esta clínica.';
    } else if (retained) {
      help.textContent = 'Puedes conservar la especialidad de esta cita. Las nuevas asignaciones deben estar activas en tu clínica.';
    } else if (allowed.size === 0) {
      help.textContent =
        'Este odontólogo no tiene especialidades activas disponibles. La cita se registrará sin especificar especialidad.';
    } else {
      help.textContent =
        `Especialidades disponibles para este odontólogo: ${allowed.size}.`;
    }
  }

  dentist.addEventListener('change', syncSpecialties);
  patient?.addEventListener('change', syncSpecialties);
  syncSpecialties();
})();

(() => {
  'use strict';
  const dialog=document.querySelector('[data-agenda-dialog]'); if(!dialog)return;
  const form=dialog.querySelector('form'), patient=form.elements.id_paciente, dentist=form.elements.id_odontologo;
  const date=form.elements.fecha, from=form.elements.hora_inicio, to=form.elements.hora_fin;
  const scheduleLink=dialog.querySelector('[data-editor-schedules]');
  if(scheduleLink) {
    const scheduleUrl=new URL(scheduleLink.href);
    const syncScheduleLink=()=>{const url=new URL(scheduleUrl);if(dentist.value)url.searchParams.set('odontologo',dentist.value);if(date.value)url.searchParams.set('semana',date.value);scheduleLink.href=url.toString();};
    dentist.addEventListener('change',syncScheduleLink);date.addEventListener('change',syncScheduleLink);syncScheduleLink();
  }
  const duration=form.querySelector('[data-slot-duration]'), slots=form.querySelector('[data-slots]'), status=form.querySelector('[data-slots-status]');
  const search=form.querySelector('#agenda-patient-search'), selection=form.querySelector('[data-slot-selection]');
  const mins=s=>{if(!s)return NaN;const [h,m]=s.split(':').map(Number);return h*60+m;};
  const clock=n=>`${String(Math.floor(n/60)).padStart(2,'0')}:${String(n%60).padStart(2,'0')}`;
  function markSelection(){
    let chosen=false;
    slots.querySelectorAll('button').forEach(b=>{const selected=!b.disabled&&b.dataset.start===from.value&&b.dataset.end===to.value;b.classList.toggle('selected',selected);if(!b.disabled)b.setAttribute('aria-pressed',String(selected));if(selected)chosen=true;});
    selection.textContent=chosen?`Horario seleccionado: ${from.value} – ${to.value}`:from.value&&to.value?'Horario manual: '+from.value+' – '+to.value+'. Se verificará al guardar.':'Selecciona un horario o introduce las horas.';
    selection.classList.toggle('slot-selection-active',chosen);
  }
  const normalize=s=>s.normalize('NFD').replace(/[\u0300-\u036f]/g,'').toLowerCase().trim();
  search.addEventListener('input',()=>{const q=normalize(search.value); [...patient.options].forEach(o=>{o.hidden=Boolean(o.value&&o.value!==patient.value&&!normalize(o.textContent).includes(q));});});
  let request=0, controller;
  async function refresh(){
    const token=++request; controller?.abort(); slots.replaceChildren(); markSelection();
    if(!dentist.value||!date.value||!duration.checkValidity()||!duration.value){status.textContent='Selecciona odontólogo, fecha y duración válida (15 a 240 minutos).';return;}
    controller=new AbortController(); status.textContent='Consultando disponibilidad…';
    const url=new URL(form.action); for(const [k,v] of Object.entries({accion:'disponibilidad',id_odontologo:dentist.value,id_paciente:patient.value,fecha:date.value,duracion:duration.value,id_cita:form.elements.id_cita?.value||''}))url.searchParams.set(k,v);
    try{const r=await fetch(url,{signal:controller.signal,cache:'no-store'});const body=await r.text();if(token!==request)return;
      if(!r.ok||r.redirected||!r.headers.get('content-type')?.startsWith('text/plain'))throw Error('No se pudo consultar. Verifica la sesión y los datos.');
      const items=body.trim()?body.trim().split(/\r?\n/):[]; let free=0;
      for(const line of items){const [a,b,state]=line.split(',');if(!/^\d{2}:\d{2}(:\d{2})?$/.test(a)||!/^\d{2}:\d{2}(:\d{2})?$/.test(b)||!['DISPONIBLE','OCUPADO','BLOQUEADO','PACIENTE_OCUPADO'].includes(state))throw Error('Respuesta inválida.');
        const button=document.createElement('button');button.type='button';button.className=`slot slot-${state.toLowerCase()}`;button.disabled=state!=='DISPONIBLE';button.title=state.replaceAll('_',' ');button.dataset.start=a.slice(0,5);button.dataset.end=b.slice(0,5);button.textContent=`${button.dataset.start} – ${button.dataset.end}`;button.setAttribute('aria-label',`${button.textContent}: ${button.title.toLowerCase()}`);
        if(!button.disabled){free++;button.addEventListener('click',()=>{from.value=a.slice(0,5);to.value=b.slice(0,5);markSelection();});}slots.append(button);
      }status.textContent=items.length?`${free} opciones disponibles para ${duration.value} minutos.`:'No existe un horario activo que cubra esa duración.';markSelection();
    }catch(e){if(e.name!=='AbortError'&&token===request){slots.replaceChildren();markSelection();status.textContent=e.message||'Error consultando disponibilidad.';}}
  }
  [dentist,patient,date].forEach(x=>x.addEventListener('change',refresh));
  duration.addEventListener('change',()=>{const end=mins(from.value)+Number(duration.value);if(duration.value&&duration.checkValidity()&&Number.isFinite(end))to.value=end<1440?clock(end):'';refresh();});
  document.querySelectorAll('[data-open-agenda-editor]').forEach(b=>b.addEventListener('click',refresh));
  form.querySelector('[data-slots-refresh]').addEventListener('click',refresh);
  [from,to].forEach(x=>x.addEventListener('change',()=>{const n=mins(to.value)-mins(from.value);if(n>=15&&n<=240){if(Number(duration.value)!==n){duration.value=n;refresh();}else markSelection();}else markSelection();}));
  if(dialog.open)refresh();
  const pd=document.querySelector('[data-new-patient-dialog]');if(!pd)return;
  const pf=pd.querySelector('form'), msg=pd.querySelector('[data-new-patient-status]'), feedback=form.querySelector('[data-patient-feedback]');
  form.querySelector('[data-open-new-patient]').addEventListener('click',()=>{msg.textContent='';pd.showModal();});
  pd.querySelector('[data-close-new-patient]').addEventListener('click',()=>{if(!pf.querySelector('[type=submit]').disabled)pd.close();});
  pd.addEventListener('cancel',e=>{if(pf.querySelector('[type=submit]').disabled)e.preventDefault();});
  pf.addEventListener('submit',async e=>{e.preventDefault();const submit=pf.querySelector('[type=submit]');if(submit.disabled)return;submit.disabled=true;msg.textContent='Registrando paciente…';
    try {const data=new URLSearchParams(new FormData(pf));const r=await fetch(pf.action,{method:'POST',body:data});const body=await r.text();
      if(r.status!==201||!/^\d+$/.test(body.trim())){msg.textContent=r.headers.get('content-type')?.startsWith('text/plain')&&!r.redirected?body:'No se pudo confirmar el registro. Verifica la sesión o consulta Pacientes antes de repetir.';window.OdontoAlerts?.show(msg.textContent,'error');return;}
      const option=new Option(`${data.get('nombres')} ${data.get('apellidos')} · ${data.get('numero_documento')}`,body.trim(),true,true);patient.add(option);search.value='';search.dispatchEvent(new Event('input'));patient.dispatchEvent(new Event('change'));feedback.textContent='Paciente registrado y seleccionado. Su ficha se conserva aunque canceles la cita.';pf.reset();pd.close();window.OdontoAlerts?.show(feedback.textContent,'success');
    }catch(e){msg.textContent='No se pudo confirmar el registro. Consulta Pacientes antes de repetir.';window.OdontoAlerts?.show(msg.textContent,'error');}finally{submit.disabled=false;}
  });
})();
