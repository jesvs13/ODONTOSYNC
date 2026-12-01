/*
 * Paginación y filtro local para tablas largas.
 * Se activa con: <div class="table-scroll" data-paginate="10" data-filter>
 * No modifica datos ni consultas: solo muestra u oculta filas ya cargadas.
 */
(function () {
  'use strict';

  var SIZES = [10, 25, 50];
  var reduceMotion = window.matchMedia && window.matchMedia('(prefers-reduced-motion: reduce)').matches;

  function normalize(text) {
    return (text || '').toLowerCase().normalize('NFD').replace(/[\u0300-\u036f]/g, '');
  }

  function make(tag, className, text) {
    var node = document.createElement(tag);
    if (className) node.className = className;
    if (text != null) node.textContent = text;
    return node;
  }

  function init(wrap) {
    var table = wrap.querySelector('table');
    if (!table || !table.tBodies[0]) return;
    var body = table.tBodies[0];
    var rows = Array.prototype.filter.call(body.rows, function (row) {
      return !row.querySelector('td.empty');
    });
    if (rows.length <= SIZES[0]) return;

    var size = parseInt(wrap.getAttribute('data-paginate'), 10);
    if (SIZES.indexOf(size) < 0) size = SIZES[0];
    var columns = table.tHead && table.tHead.rows[0] ? table.tHead.rows[0].cells.length : 1;
    var page = 1;
    var filtered = rows.slice();
    var query = '';

    rows.forEach(function (row) { row._text = normalize(row.textContent); });

    var noResults = make('tr', 'table-no-results');
    var noCell = make('td', 'empty', 'No hay resultados para el filtro aplicado.');
    noCell.colSpan = columns;
    noResults.appendChild(noCell);
    noResults.hidden = true;
    body.appendChild(noResults);

    if (wrap.hasAttribute('data-filter')) {
      var tools = make('div', 'table-tools');
      var input = make('input', 'table-filter');
      input.type = 'search';
      input.placeholder = 'Filtrar en esta tabla…';
      input.setAttribute('aria-label', 'Filtrar en esta tabla');
      input.autocomplete = 'off';
      tools.appendChild(input);
      wrap.parentNode.insertBefore(tools, wrap);
      input.addEventListener('input', function () {
        query = normalize(input.value.trim());
        filtered = rows.filter(function (row) { return !query || row._text.indexOf(query) !== -1; });
        page = 1;
        render(false);
      });
    }

    var pager = make('div', 'table-pager');
    pager.setAttribute('role', 'navigation');
    pager.setAttribute('aria-label', 'Paginación de la tabla');
    var info = make('span', 'pager-info');
    info.setAttribute('aria-live', 'polite');
    var controls = make('div', 'pager-controls');

    var sizeLabel = make('label', 'pager-size');
    sizeLabel.appendChild(make('span', null, 'Filas'));
    var select = make('select');
    SIZES.forEach(function (value) {
      var option = make('option', null, String(value));
      option.value = String(value);
      if (value === size) option.selected = true;
      select.appendChild(option);
    });
    sizeLabel.appendChild(select);
    select.addEventListener('change', function () {
      size = parseInt(select.value, 10);
      page = 1;
      render(false);
    });

    var nav = make('div', 'pager-nav');
    controls.appendChild(sizeLabel);
    controls.appendChild(nav);
    pager.appendChild(info);
    pager.appendChild(controls);
    wrap.parentNode.insertBefore(pager, wrap.nextSibling);

    function goTo(target) {
      page = target;
      render(true);
    }

    function button(label, target, options) {
      var btn = make('button', 'btn tiny secondary pager-btn', label);
      btn.type = 'button';
      if (options && options.current) {
        btn.className += ' is-current';
        btn.setAttribute('aria-current', 'page');
      }
      if (options && options.disabled) btn.disabled = true;
      if (options && options.aria) btn.setAttribute('aria-label', options.aria);
      btn.addEventListener('click', function () { goTo(target); });
      return btn;
    }

    function render(scrollToTop) {
      var total = filtered.length;
      var pages = Math.max(1, Math.ceil(total / size));
      if (page > pages) page = pages;
      var start = (page - 1) * size;
      var end = Math.min(start + size, total);

      rows.forEach(function (row) { row.hidden = true; });
      filtered.slice(start, end).forEach(function (row) { row.hidden = false; });
      noResults.hidden = total > 0;

      info.textContent = total
        ? 'Mostrando ' + (start + 1) + '–' + end + ' de ' + total + (query ? ' (filtrado de ' + rows.length + ')' : '')
        : 'Sin resultados';

      nav.textContent = '';
      if (pages > 1) {
        nav.appendChild(button('‹ Anterior', page - 1, { disabled: page === 1, aria: 'Página anterior' }));
        var shown = [];
        for (var p = 1; p <= pages; p++) {
          if (p === 1 || p === pages || Math.abs(p - page) <= 1) shown.push(p);
        }
        var last = 0;
        shown.forEach(function (p) {
          if (p - last > 1) nav.appendChild(make('span', 'pager-ellipsis', '…'));
          nav.appendChild(button(String(p), p, { current: p === page, aria: 'Página ' + p }));
          last = p;
        });
        nav.appendChild(button('Siguiente ›', page + 1, { disabled: page === pages, aria: 'Página siguiente' }));
      }

      if (scrollToTop) {
        var card = wrap.closest('.table-card') || wrap;
        if (card.getBoundingClientRect().top < 0) {
          card.scrollIntoView({ block: 'start', behavior: reduceMotion ? 'auto' : 'smooth' });
        }
      }
    }

    render(false);
  }

  function boot() {
    Array.prototype.forEach.call(document.querySelectorAll('[data-paginate]'), init);
  }

  if (document.readyState === 'loading') document.addEventListener('DOMContentLoaded', boot);
  else boot();
})();
