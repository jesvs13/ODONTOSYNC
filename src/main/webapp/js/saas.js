'use strict';
document.addEventListener('DOMContentLoaded',()=>{
  // Progressive enhancement: filter only the already rendered commercial records.
  document.querySelectorAll('.business-admin-ui [data-business-search]').forEach(panel=>{
    const input=panel.querySelector('[data-business-query]');
    const field=input.closest('label');
    const rows=[...panel.querySelectorAll('[data-business-row]')];
    const empty=panel.querySelector('[data-business-empty]');
    const count=panel.querySelector('[data-business-count]');
    const normalize=value=>value.normalize('NFD').replace(/[\u0300-\u036f]/g,'').toLocaleLowerCase('es').trim();
    const indexed=rows.map(row=>({row,text:normalize([...row.cells].map(cell=>cell.textContent).join(' '))}));
    if(!rows.length)return;
    const update=()=>{
      const tokens=normalize(input.value).split(/\s+/).filter(Boolean);
      let visible=0;
      indexed.forEach(({row,text})=>{
        const match=tokens.every(token=>text.includes(token));
        row.hidden=!match;
        if(match)visible++;
      });
      empty.hidden=visible!==0;
      count.textContent=visible+' de '+rows.length+' registros';
    };
    field.hidden=false;count.hidden=false;
    input.addEventListener('input',update);
    update();
  });
  const charts=new WeakMap();
  function renderCharts(root){
    root.querySelectorAll('.saas-chart').forEach(canvas=>{
      if(canvas.closest('[hidden]'))return;
      if(charts.has(canvas)){charts.get(canvas).resize();return;}
      if(canvas.dataset.emptyChart==='true')return;
      const wrapper=canvas.parentElement, table=wrapper.nextElementSibling;
      if(!table||!table.matches('.chart-data'))return;
      const rows=[...table.querySelectorAll('tbody tr')];
      const labels=rows.map(row=>row.cells[0].textContent.trim());
      const values=rows.map(row=>Number(row.cells[1].textContent.trim()));
      const heart=!!canvas.closest('[data-heart-workspace]');
      if(heart&&(!values.length||values.every(v=>v===0))){
        canvas.dataset.emptyChart='true';
        const empty=document.createElement('div');empty.className='heart-empty-chart';
        empty.textContent='Sin datos registrados para este gráfico en el período seleccionado.';
        empty.setAttribute('role','status');wrapper.before(empty);
        foldTable(table);return;
      }
      if(typeof Chart==='undefined'||!values.length||values.some(v=>!Number.isFinite(v)))return;
      wrapper.classList.add('chart-ready');
      try{
        const chart=new Chart(canvas,{type:canvas.dataset.kind,data:{labels,datasets:[{data:values,borderColor:'#087f87',backgroundColor:'rgba(8,127,135,.65)',borderRadius:5,tension:.25,fill:false,...(heart&&canvas.dataset.kind==='bar'?{maxBarThickness:110}:{}),...(heart&&canvas.dataset.kind==='line'?{pointRadius:labels.length>35?0:3}:{})}]},options:{responsive:true,maintainAspectRatio:false,plugins:{legend:{display:false}},scales:{...(heart?{x:{ticks:{maxRotation:0,autoSkip:true,maxTicksLimit:12}}}:{}),y:{beginAtZero:true}}}});
        charts.set(canvas,chart);foldTable(table);
      }catch(e){wrapper.classList.remove('chart-ready');}
    });
  }
  function foldTable(table){
    const details=document.createElement('details');details.className='business-chart-details';
    const summary=document.createElement('summary');summary.textContent='Ver datos del gráfico';
    const scroll=document.createElement('div');scroll.className='business-table';
    table.before(details);details.append(summary,scroll);scroll.append(table);
  }
  const workspace=document.querySelector('[data-heart-workspace]');
  if(workspace){
    const nav=workspace.querySelector('.heart-tabs');
    const tabs=[...nav.querySelectorAll('[data-heart-tab]')];
    const panels=[...workspace.querySelectorAll('[data-heart-panel]')];
    const activate=(key,focus=false)=>{
      tabs.forEach(tab=>{
        const selected=tab.dataset.heartTab===key;
        tab.setAttribute('aria-selected',String(selected));tab.tabIndex=selected?0:-1;
        if(selected&&focus)tab.focus();
      });
      panels.forEach(panel=>{panel.hidden=panel.dataset.heartPanel!==key;});
      const panel=panels.find(p=>!p.hidden);
      if(panel)renderCharts(panel);
    };
    nav.setAttribute('role','tablist');
    tabs.forEach((tab,index)=>{
      tab.setAttribute('role','tab');
      tab.addEventListener('click',()=>activate(tab.dataset.heartTab));
      tab.addEventListener('keydown',event=>{
        const targets={ArrowRight:(index+1)%tabs.length,ArrowLeft:(index+tabs.length-1)%tabs.length,Home:0,End:tabs.length-1};
        if(!Object.prototype.hasOwnProperty.call(targets,event.key))return;
        event.preventDefault();activate(tabs[targets[event.key]].dataset.heartTab,true);
      });
    });
    panels.forEach(panel=>{panel.setAttribute('role','tabpanel');panel.setAttribute('aria-labelledby','heart-tab-'+panel.dataset.heartPanel);panel.tabIndex=0;});
    nav.hidden=false;activate('h');
  }
  renderCharts(document);
});
