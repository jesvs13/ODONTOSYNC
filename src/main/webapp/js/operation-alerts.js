(() => {
  'use strict';
  const labels = {
    success: ['Operación exitosa', '✓'], error: ['No se pudo completar', '×'],
    warning: ['Atención', '!'], info: ['Información', 'i']
  };
  const queue = [];
  let active = false;
  const supported = typeof HTMLDialogElement !== 'undefined' && typeof HTMLDialogElement.prototype.showModal === 'function';
  function openNext() {
    if (active || !queue.length) return;
    const job = queue.shift();
    if (!supported) {
      // Server messages stay inline. Only explicit JS operations use native fallback.
      if (job.confirm) job.resolve(window.confirm(job.message));
      else { if (!job.source) window.alert(job.message); job.resolve(true); }
      openNext(); return;
    }
    const d = document.createElement('dialog');
    const kind = Object.hasOwn(labels, job.kind) ? job.kind : 'info';
    const previous = document.activeElement;
    d.className = 'oa-dialog'; d.dataset.kind = kind;
    d.setAttribute('role','alertdialog'); d.setAttribute('aria-modal','true');
    d.setAttribute('aria-labelledby','oa-title'); d.setAttribute('aria-describedby','oa-message');
    const icon = document.createElement('div'); icon.className='oa-icon'; icon.setAttribute('aria-hidden','true'); icon.textContent=labels[kind][1];
    const title = document.createElement('h2'); title.className='oa-title'; title.id='oa-title'; title.textContent=job.title || labels[kind][0];
    const message = document.createElement('p'); message.className='oa-message'; message.id='oa-message'; message.textContent=job.message;
    const actions = document.createElement('div'); actions.className='oa-actions';
    const button = (label, secondary, result) => {
      const b=document.createElement('button'); b.type='button'; b.className='oa-button'+(secondary?' oa-secondary':''); b.textContent=label;
      b.addEventListener('click',()=>d.close(result?'yes':'no')); actions.append(b); return b;
    };
    const cancel=job.confirm?button('Cancelar',true,false):null;
    const ok=button(job.confirm?'Confirmar':'Aceptar',false,true);
    d.append(icon,title,message,actions); document.body.append(d); active=true;
    d.addEventListener('cancel',e=>{e.preventDefault();d.close('no');});
    d.addEventListener('close',()=>{
      const result=d.returnValue==='yes'; d.remove(); active=false;
      if(previous instanceof HTMLElement && previous.isConnected && !previous.closest('[hidden]') && !previous.matches(':disabled')) previous.focus({preventScroll:true});
      job.resolve(result); openNext();
    },{once:true});
    try {
      d.showModal();
      if(job.source)job.source.dataset.operationPresented='true';
      (cancel||ok).focus({preventScroll:true});
    } catch (_) {
      d.remove();active=false;
      // Do not hide the source if presentation failed.
      if(job.confirm)job.resolve(window.confirm(job.message));
      else {if(!job.source)window.alert(job.message);job.resolve(true);}
      openNext();
    }
  }
  const enqueue = (message, kind='info', options={}) => new Promise(resolve=>{
    queue.push({...options,message:String(message),kind,resolve});openNext();
  });
  const approved = new WeakSet();
  function confirmSubmit(form, event, message) {
    if (approved.has(form)) { approved.delete(form); return; }
    if (event.defaultPrevented) return;
    event.preventDefault();
    if (form.dataset.oaConfirmPending === 'true') return;
    form.dataset.oaConfirmPending='true'; const submitter=event.submitter;
    enqueue(message,'warning',{confirm:true,title:'Confirmar operación'}).then(ok=>{
      delete form.dataset.oaConfirmPending;
      if (!ok || !form.isConnected) return;
      approved.add(form);
      try { if(submitter)form.requestSubmit(submitter);else form.requestSubmit(); }
      finally { approved.delete(form); }
    });
  }
  window.OdontoAlerts = Object.freeze({show:(message,kind='info')=>enqueue(message,kind),confirmSubmit});
  // Run after other DOMContentLoaded handlers have reopened their edit dialogs.
  document.addEventListener('DOMContentLoaded',()=>setTimeout(()=>{
    const seen = new Set();
    document.querySelectorAll('[data-operation-alert]').forEach(source=>{
      if(source.closest('dialog:not([open]),[hidden]'))return;
      if(source.hasAttribute('data-operation-skip-if-attention') && document.querySelector('[data-attention-saved][open]')) {source.dataset.operationPresented='true';return;}
      const text=source.textContent.trim(); const kind=source.dataset.operationAlert;
      if(!text)return;
      const key=kind+'\n'+text;
      if(seen.has(key))return;seen.add(key);
      enqueue(text,kind,{source});
    });
    document.querySelectorAll('form[data-operation-confirm]').forEach(form=>form.addEventListener('submit',event=>confirmSubmit(form,event,form.dataset.operationConfirm)));
  },0),{once:true});
})();
