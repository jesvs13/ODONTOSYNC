document.addEventListener("DOMContentLoaded", () => {
    const dialog = document.querySelector("[data-schedule-dialog]");
    const openButton = document.querySelector("[data-open-schedule-dialog]");

    if (!dialog) return;

    if (openButton) {
        openButton.addEventListener("click", () => {
            if (!dialog.open) dialog.showModal();
        });
    }

    if (dialog.dataset.autoOpen === "true" && !dialog.open) {
        dialog.showModal();
    }

    dialog.addEventListener("click", (event) => {
        const box = dialog.getBoundingClientRect();

        const inside = event.clientX >= box.left && event.clientX <= box.right
            && event.clientY >= box.top && event.clientY <= box.bottom;

        if (!inside) dialog.close();
    });
});
// Horario semanal y excepciones, disponible para los tres perfiles.
document.addEventListener('DOMContentLoaded',()=>{
    const grid=document.querySelector('[data-week-grid]');
    const minute=s=>{const [h,m]=s.split(':').map(Number);return h*60+m;};
    if(grid){
        const bands=[...grid.querySelectorAll('[data-start][data-end]')];
        const timed=bands.filter(b=>b.dataset.allDay!=='true');
        const low=Math.max(0,Math.floor(Math.min(480,...timed.map(b=>minute(b.dataset.start)))/60)*60);
        const high=Math.min(1440,Math.ceil(Math.max(1080,...timed.map(b=>minute(b.dataset.end)))/60)*60);
        const scale=.8,height=(high-low)*scale;
        grid.querySelectorAll('[data-schedule-track],[data-schedule-axis]').forEach(x=>x.style.height=`${height}px`);
        const axis=grid.querySelector('[data-schedule-axis]');
        for(let i=low;i<high;i+=60){const tick=document.createElement('span');tick.className='schedule-tick';tick.textContent=String(i/60).padStart(2,'0')+':00';tick.style.top=`${(i-low)*scale+6}px`;axis.append(tick);}
        bands.forEach(b=>{const start=Math.max(low,minute(b.dataset.start)),end=Math.min(high,minute(b.dataset.end));b.style.top=`${(start-low)*scale}px`;b.style.height=`${Math.max(1,(end-start)*scale)}px`;});
    }
    const dialog=document.querySelector('[data-block-dialog]');
    if(dialog){
        document.querySelector('[data-open-block-dialog]').addEventListener('click',()=>dialog.showModal());
        dialog.querySelector('[data-close-block-dialog]').addEventListener('click',()=>dialog.close());
        const type=dialog.querySelector('[data-block-type]');
        const update=()=>dialog.querySelectorAll('[data-block-time]').forEach(label=>{const hide=type.value==='dia';label.hidden=hide;const input=label.querySelector('input');input.disabled=hide;input.required=!hide;});
        type.addEventListener('change',update);update();
    }
    document.querySelectorAll('[data-cancel-block]').forEach(form=>form.addEventListener('submit',e=>{const message='¿Cancelar este bloqueo y volver a habilitar su intervalo según el horario activo?';if(window.OdontoAlerts)window.OdontoAlerts.confirmSubmit(form,e,message);else if(!window.confirm(message))e.preventDefault();}));
});
