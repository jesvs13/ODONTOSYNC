'use strict';
document.addEventListener('DOMContentLoaded',()=>{
  if(typeof Chart==='undefined')return;
  document.querySelectorAll('.saas-chart').forEach(canvas=>{
    const table=canvas.parentElement.nextElementSibling;
    if(!table||!table.matches('.chart-data'))return;
    const rows=[...table.querySelectorAll('tbody tr')];
    const labels=rows.map(row=>row.cells[0].textContent.trim());
    const values=rows.map(row=>Number(row.cells[1].textContent.trim()));
    if(!values.length||values.some(v=>!Number.isFinite(v)))return;
    canvas.parentElement.classList.add('chart-ready');
    try{new Chart(canvas,{type:canvas.dataset.kind,data:{labels,datasets:[{data:values,borderColor:'#087f87',backgroundColor:'rgba(8,127,135,.65)',borderRadius:5,tension:.25,fill:false}]},options:{responsive:true,maintainAspectRatio:false,plugins:{legend:{display:false}},scales:{y:{beginAtZero:true}}}});}catch(e){canvas.parentElement.classList.remove('chart-ready');}
  });
});
