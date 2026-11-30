(() => {
  'use strict';
  const panel = document.querySelector('[data-calendar]');
  if (!panel) return;
  const grid = panel.querySelector('[data-cal-grid]'), list = document.querySelector('[data-cal-list]');
  const detail = document.querySelector('[data-cal-detail]');
  const rows = [...list.querySelectorAll('tr[data-cita]')];
  const blocks = [...panel.querySelectorAll('[data-block-date]')].map(e=>e.dataset);
  const workKnown=panel.dataset.workKnown==='true';
  const work=[...panel.querySelectorAll('[data-work-day]')].map(e=>e.dataset);
  const free=[...panel.querySelectorAll('[data-free-date]')].map(e=>e.dataset);
  const personal = panel.dataset.personal==='true';
  const params = new URLSearchParams(location.search);
  const parse = s => new Date(`${s}T12:00:00`);
  const iso = d => `${d.getFullYear()}-${String(d.getMonth()+1).padStart(2,'0')}-${String(d.getDate()).padStart(2,'0')}`;
  const plus = (d,n) => { const x=new Date(d); x.setDate(x.getDate()+n); return x; };
  const monday = d => plus(d,-((d.getDay()+6)%7));
  const today = parse(panel.dataset.today);
  let view = ['day','week','month','list'].includes(params.get('vista')) ? params.get('vista') : 'week';
  if (!params.has('vista') && params.has('desde')) view='list';
  let anchor = parse(params.get('dia') || (params.has('desde') ? panel.dataset.from : panel.dataset.today) || panel.dataset.today);
  if (isNaN(anchor)) anchor=today;
  const fmt = (d,options) => d.toLocaleDateString('es-PE',options);
  const time = s => s.slice(0,5);
  const minutes = s => {const [h,m]=s.split(':').map(Number); return h*60+m;};
  const clock = m => `${String(Math.floor(m/60)).padStart(2,'0')}:${String(m%60).padStart(2,'0')}`;
  const stateLabel = s => ({PENDIENTE:'Pendiente',CONFIRMADA:'Confirmada',ATENDIDA:'Atendida',CANCELADA:'Cancelada',NO_ASISTIO:'No asistió',BLOCKED:'Bloqueado'}[s]||s);
  const range = (v,d) => {
    if(v==='day') return [d,d];
    if(v==='week') return [monday(d),plus(monday(d),6)];
    if(v==='month') {const first=new Date(d.getFullYear(),d.getMonth(),1,12), last=new Date(d.getFullYear(),d.getMonth()+1,0,12);return [monday(first),plus(monday(last),6)];}
    return [d,plus(d,30)];
  };
  function navigate(v,d) {
    const url=new URL(location.href), [a,b]=range(v,d);
    url.searchParams.delete('editar'); url.searchParams.delete('paciente');
    url.searchParams.set('vista',v); url.searchParams.set('dia',iso(d));
    url.searchParams.set('desde',iso(a)); url.searchParams.set('hasta',iso(b)); location.assign(url);
  }
  function element(tag,cls,txt) { const el=document.createElement(tag); if(cls) el.className=cls; if(txt!=null) el.textContent=txt; return el; }
  function button(cls,txt,fn){const b=element('button',cls,txt);b.type='button';b.addEventListener('click',fn);return b;}
  function open(row) {
    const a=row.dataset, data=detail.querySelector('[data-cal-data]'); data.replaceChildren();
    const hero=element('div','cal-detail-hero'), avatar=element('span','cal-avatar',a.patient.trim().split(/\s+/).slice(0,2).map(s=>s[0]).join('').toUpperCase());
    avatar.setAttribute('aria-hidden','true');
    const person=element('div','cal-person');person.append(element('small','','Paciente'),element('strong','',a.patient));
    hero.append(avatar,person,element('span',`appointment-status status-${a.state.toLowerCase()}`,stateLabel(a.state)));
    const fields=element('dl','calendar-detail-data');
    for(const [label,value] of [['Fecha',fmt(parse(a.date),{day:'2-digit',month:'2-digit',year:'numeric'})],['Horario',`${time(a.start)} – ${time(a.end)}`],['Odontólogo',a.dentist],['Especialidad',a.specialty||'Sin especificar'],['Motivo de consulta',a.reason||'—']]) {
      const field=element('div',label==='Motivo de consulta'?'cal-reason':'');field.append(element('dt','',label),element('dd','',value));fields.append(field);
    }
    data.append(hero,fields);
    const actions=detail.querySelector('[data-cal-actions]'); actions.replaceChildren();
    const primary=element('div','cal-primary-actions'), secondary=element('div','cal-secondary-actions');
    const original=row.querySelector('.agenda-actions');
    const historyPath=`/historias?paciente=${a.patientId}`;
    if(original) [...original.children].forEach(x=>{
      const copy=x.cloneNode(true);
      if(personal&&copy.tagName==='A'&&new URL(copy.href).pathname===panel.dataset.base+'/historias')return;
      if(copy.tagName==='A'&&new URL(copy.href).pathname===panel.dataset.base+'/atencion'){
        copy.className='btn primary';copy.textContent=a.state==='ATENDIDA'?'Ver atención':'Iniciar atención';primary.append(copy);
      } else secondary.append(copy);
    });
    if(personal) {
      for(const [path,label] of [[historyPath,'Historia clínica'],[`/pacientes?ver=${a.patientId}`,'Ficha del paciente']]) {
        const link=element('a','btn secondary',label); link.href=panel.dataset.base+path; secondary.append(link);
      }
    }
    if(primary.childElementCount)actions.append(primary);
    if(secondary.childElementCount)actions.append(secondary);
    detail.showModal();
  }
  detail.querySelector('[data-cal-close]').addEventListener('click',()=>detail.close());
  function entries(date){
    return [...rows.filter(r=>r.dataset.date===date).map(row=>{const a=row.dataset;return {start:minutes(a.start),end:minutes(a.end),name:a.patient,dentist:a.dentist,state:a.state,row};}),
      ...blocks.filter(b=>b.blockDate===date).map(b=>({start:b.blockStart?minutes(b.blockStart):null,end:b.blockEnd?minutes(b.blockEnd):null,name:'Bloqueado',dentist:b.blockDentist,state:'BLOCKED'}))]
      .sort((a,b)=>(a.start??-1)-(b.start??-1));
  }
  function event(e,compact=false){
    const label=e.start==null?'Todo el día':`${clock(e.start)} – ${clock(e.end)}`;
    const description=`${label} · ${e.name}${personal?'':' · '+e.dentist} · ${stateLabel(e.state)}`;
    const cls=`cal-event state-${e.state.toLowerCase()}${compact?' cal-event-compact':''}`;
    const node=e.row?button(cls,null,()=>open(e.row)):element('div',cls);
    node.title=description;node.setAttribute('aria-label',description);
    if(compact){node.append(element('strong','',e.start==null?'Día':clock(e.start)),element('span','',e.name));}
    else {node.append(element('strong','',label),element('span','',e.name));if(!personal&&e.dentist)node.append(element('small','',e.dentist));if(e.state!=='BLOCKED')node.append(element('small','',stateLabel(e.state)));}
    return node;
  }
  const covered = d => (!panel.dataset.from||d>=panel.dataset.from)&&(!panel.dataset.to||d<=panel.dataset.to);
  function month(start,end){
    grid.className='cal-grid cal-month';
    for(const name of ['Lun','Mar','Mié','Jue','Vie','Sáb','Dom'])grid.append(element('div','cal-weekday',name));
    for(let d=new Date(start);d<=end;d=plus(d,1)){
      const date=iso(d), target=new Date(d), cell=element('section','cal-day'+(date===panel.dataset.today?' cal-current':'')+(d.getMonth()!==anchor.getMonth()?' cal-outside':''));
      const heading=button('cal-day-heading',String(d.getDate()),()=>navigate('day',target));heading.setAttribute('aria-label',fmt(d,{dateStyle:'full'}));cell.append(heading);
      if(!covered(date))cell.append(element('small','cal-empty','Fuera del filtro'));
      else {
        const matches=entries(date);matches.slice(0,2).forEach(e=>cell.append(event(e,true)));
        if(matches.length>2)cell.append(button('cal-more',`+${matches.length-2} más`,()=>navigate('day',target)));
      }
      grid.append(cell);
    }
  }
  // Distribuye eventos simultáneos en carriles para no ocultar citas de distintos profesionales.
  function lanes(events){
    const groups=[];let group=[],until=-1;
    for(const e of events){if(group.length&&e.start>=until){groups.push(group);group=[];until=-1;}group.push(e);until=Math.max(until,e.end);}
    if(group.length)groups.push(group);
    return groups.flatMap(g=>{const ends=[];const placed=g.map(e=>{let lane=ends.findIndex(end=>end<=e.start);if(lane<0)lane=ends.length;ends[lane]=e.end;return {e,lane};});return placed.map(p=>({...p,count:ends.length}));});
  }
  function timeline(start,end){
    const dates=[];for(let d=new Date(start);d<=end;d=plus(d,1))dates.push(new Date(d));
    const items=dates.map(d=>covered(iso(d))?entries(iso(d)):[]);
    const timed=items.flat().filter(e=>e.start!=null&&e.end!=null&&e.end>e.start);
    const low=Math.max(0,Math.floor(Math.min(480,...timed.map(e=>e.start),...work.map(w=>minutes(w.workStart)))/60)*60);
    const high=Math.min(1440,Math.ceil(Math.max(1080,...timed.map(e=>e.end),...work.map(w=>minutes(w.workEnd)))/60)*60);
    const scale=1.2, height=(high-low)*scale;
    grid.className=`cal-grid cal-timeline cal-timeline-${view}`;
    const inner=element('div','cal-time-inner');inner.style.gridTemplateColumns=`56px repeat(${dates.length}, minmax(${view==='week'?145:220}px, 1fr))`;
    inner.append(element('div','cal-time-header','Hora'));
    dates.forEach(d=>{const h=button('cal-time-header'+(iso(d)===panel.dataset.today?' cal-today-head':''),fmt(d,{weekday:'short',day:'numeric',month:'short'}),()=>navigate('day',d));inner.append(h);});
    if(items.some(es=>es.some(e=>e.start==null||e.end==null))){inner.append(element('div','cal-all-day-label','Todo el día'));items.forEach(es=>{const cell=element('div','cal-all-day');es.filter(e=>e.start==null||e.end==null).forEach(e=>cell.append(event(e,true)));inner.append(cell);});}
    const axis=element('div','cal-time-axis');axis.style.height=`${height}px`;
    for(let m=low;m<high;m+=60){const tick=element('span','cal-hour',clock(m));tick.style.top=`${(m-low)*scale}px`;axis.append(tick);}
    inner.append(axis);
    dates.forEach((d,i)=>{const track=element('div','cal-track'+(iso(d)===panel.dataset.today?' cal-today-track':''));track.style.height=`${height}px`;
      if(!covered(iso(d)))track.append(element('small','cal-track-note','Fuera del filtro'));
      else {
        if(workKnown){
          track.classList.add('cal-work-known');
          const band=(start,end,cls,label)=>{const b=element('div',cls);b.style.top=`${(minutes(start)-low)*scale}px`;b.style.height=`${(minutes(end)-minutes(start))*scale}px`;b.title=`${label}: ${time(start)} – ${time(end)}`;if(cls==='cal-free-band')b.append(element('small','',`Libre ${time(start)} – ${time(end)}`));track.append(b);};
          work.filter(w=>Number(w.workDay)===(d.getDay()||7)).forEach(w=>band(w.workStart,w.workEnd,'cal-work-band','Jornada activa'));
          free.filter(f=>f.freeDate===iso(d)).forEach(f=>band(f.freeStart,f.freeEnd,'cal-free-band','Libre según agenda'));
        }
        for(const {e,lane,count} of lanes(items[i].filter(e=>e.start!=null&&e.end!=null&&e.end>e.start))){const node=event(e);node.classList.add('cal-timed-event');if(e.end-e.start<30){node.classList.add('cal-short-event');node.querySelector('strong').textContent=clock(e.start);}node.style.top=`${(e.start-low)*scale}px`;node.style.height=`${(e.end-e.start)*scale}px`;node.style.left=`${lane/count*100}%`;node.style.width=`${100/count}%`;track.append(node);}
      }
      inner.append(track);
    });grid.append(inner);
  }
  function render() {
    panel.querySelectorAll('[data-cal-view]').forEach(b=>{const active=b.dataset.calView===view;b.classList.toggle('primary',active);b.classList.toggle('secondary',!active);b.setAttribute('aria-pressed',String(active));});
    grid.hidden=view==='list'; list.hidden=view!=='list'; grid.replaceChildren();
    const [start,end]=range(view,anchor);
    panel.querySelector('[data-cal-title]').textContent=view==='list'?'Listado de citas':view==='month'?fmt(anchor,{month:'long',year:'numeric'}):`${fmt(start,{day:'numeric',month:'short',year:'numeric'})}${view==='week'?' – '+fmt(end,{day:'numeric',month:'short',year:'numeric'}):''}`;
    panel.querySelector('[data-cal-note]').textContent=view==='list'?'Se muestran los resultados de los filtros. Las consultas sin período definido o de más de seis semanas se limitan a 200 citas.':view==='month'?'Selecciona una cita para ver su detalle o un día para abrir todas sus citas.':(workKnown?'Los espacios verdes muestran intervalos libres según la agenda completa, sin filtros de estado o búsqueda. La disponibilidad se revalida al registrar una cita.':'Citas y bloqueos del período. Selecciona un odontólogo para consultar espacios libres en Día o Semana.');
    if(view==='list')return;
    if(view==='month')month(start,end);else timeline(start,end);
  }
  panel.querySelectorAll('[data-cal-view]').forEach(b=>b.addEventListener('click',()=>navigate(b.dataset.calView,anchor)));
  panel.querySelector('[data-cal-today]').addEventListener('click',()=>navigate(view,today));
  function step(n){const next=view==='month'?new Date(anchor.getFullYear(),anchor.getMonth()+n,1,12):plus(anchor,n*(view==='day'?1:view==='week'?7:31));navigate(view,next);}
  panel.querySelector('[data-cal-prev]').addEventListener('click',()=>step(-1));panel.querySelector('[data-cal-next]').addEventListener('click',()=>step(1));
  render();
})();
