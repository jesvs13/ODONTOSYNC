'use strict';
(()=>{
  const script=document.currentScript, endpoint=script&&script.dataset.endpoint;
  if(!endpoint||!window.crypto||!crypto.getRandomValues)return;
  const attempts=new WeakMap();
  function task(form){
    if(!(form instanceof HTMLFormElement)||form.method.toLowerCase()!=='post')return null;
    const path=new URL(form.action,location.href).pathname, action=form.elements.namedItem('accion')?.value;
    if(path.endsWith('/pacientes')&&action==='crear')return 'paciente';
    if(path.endsWith('/agenda'))return action==='crear'?'cita':action==='crear_paciente'?'paciente':null;
    if(path.endsWith('/atencion')&&form.hasAttribute('data-attention-form'))return 'atencion';
    if(path.endsWith('/modulo/pagos')&&action==='registrar')return 'pago';
    if(path.endsWith('/usuarios')&&action==='crear')return 'usuario';
    return null;
  }
  function uuid(){const b=crypto.getRandomValues(new Uint8Array(16));b[6]=(b[6]&15)|64;b[8]=(b[8]&63)|128;const h=[...b].map(n=>n.toString(16).padStart(2,'0')).join('');return h.slice(0,8)+'-'+h.slice(8,12)+'-'+h.slice(12,16)+'-'+h.slice(16,20)+'-'+h.slice(20);}
  function begin(form){
    const kind=task(form), csrf=form?.elements.namedItem('csrf')?.value;
    if(!kind||!csrf)return;
    const old=attempts.get(form);if(old&&!old.submitted)return old;
    const id=uuid();let hidden=form.querySelector('input[name="heart_attempt"]');
    if(!hidden){hidden=document.createElement('input');hidden.type='hidden';hidden.name='heart_attempt';form.append(hidden);}
    hidden.value=id;const state={id,submitted:false};attempts.set(form,state);
    // Send only technical identifiers. Never send form data, query strings or patient values.
    fetch(endpoint,{method:'POST',credentials:'same-origin',body:new URLSearchParams({csrf,task:kind,attempt:id}),keepalive:true}).catch(()=>{});
    return state;
  }
  for(const event of ['input','change'])document.addEventListener(event,e=>{if(e.isTrusted&&e.target.form)begin(e.target.form);},true);
  document.addEventListener('submit',e=>{const state=begin(e.target);if(state)state.submitted=true;},true);
  document.addEventListener('reset',e=>{attempts.delete(e.target);e.target.querySelector('input[name="heart_attempt"]')?.remove();},true);
})();
