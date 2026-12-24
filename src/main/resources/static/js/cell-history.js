/*
 * Click a physical progress report value to see when it was last updated and its previous values.
 * Cells carry data-hf (field); their row carries data-hc (component), data-hl (N/S/D level) and data-hid.
 */
(function () {
    'use strict';
    if (window.cellHistoryLoaded) {
        return;
    }
    window.cellHistoryLoaded = true;

    var script = document.currentScript;
    var base = script && script.src ? script.src.replace(/\/static\/js\/cell-history\.js.*$/, '') : '';
    var endpoint = base + '/physicalProgressReports/cell-history';
    var popup = null;
    var activeCell = null;

    var style = document.createElement('style');
    style.textContent =
        'tr[data-hc] td[data-hf] { cursor: pointer; }' +
        'tr[data-hc] td[data-hf]:hover { outline: 2px solid #1e6fd9; outline-offset: -2px; }' +
        'tr[data-hc] td[data-hf].cell-history-active { outline: 2px solid #1e6fd9; outline-offset: -2px; background-color: #e8f1fd !important; }' +
        '.cell-history-pop { position: absolute; z-index: 3000; width: 360px; max-width: calc(100vw - 16px); background: #fff;' +
        ' border: 1px solid #b9c6d6; border-radius: 6px; box-shadow: 0 6px 24px rgba(0,0,0,.18); font-size: 13px; color: #1b2733; text-align: left; white-space: normal; }' +
        '.cell-history-pop .ch-head { padding: 8px 32px 8px 12px; background: #f1f5fa; border-bottom: 1px solid #dde5ee; border-radius: 6px 6px 0 0; }' +
        '.cell-history-pop .ch-title { font-weight: 600; }' +
        '.cell-history-pop .ch-sub { color: #52606d; font-size: 12px; margin-top: 2px; }' +
        '.cell-history-pop .ch-close { position: absolute; top: 4px; right: 6px; border: 0; background: none; font-size: 20px; line-height: 1; cursor: pointer; color: #52606d; }' +
        '.cell-history-pop .ch-body { padding: 8px 12px 10px; max-height: 320px; overflow-y: auto; }' +
        '.cell-history-pop table { width: 100%; border-collapse: collapse; margin: 0; }' +
        '.cell-history-pop th, .cell-history-pop td { border-bottom: 1px solid #edf1f5; padding: 5px 4px; vertical-align: top; font-size: 12.5px; background: none !important; color: inherit !important; position: static !important; }' +
        '.cell-history-pop th { color: #52606d; font-weight: 600; }' +
        '.cell-history-pop tr.ch-current td { font-weight: 600; }' +
        '.cell-history-pop .ch-note { color: #8a5a00; font-size: 11.5px; font-weight: normal; }' +
        '.cell-history-pop .ch-foot { color: #6b7785; font-size: 11.5px; margin-top: 6px; }';
    document.head.appendChild(style);

    function escapeHtml(text) {
        return String(text == null ? '' : text).replace(/[&<>"']/g, function (c) {
            return {'&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;'}[c];
        });
    }

    function formatValue(value) {
        if (value == null) {
            return '-';
        }
        if (/^-?\d+(\.\d+)?$/.test(value)) {
            var n = Number(value);
            if (isFinite(n) && Math.abs(n) >= 1000) {
                return n.toLocaleString('en-IN', {maximumFractionDigits: 4});
            }
        }
        return value;
    }

    /** Column start index of a cell, counting colspans before it in the row. */
    function columnIndex(cell) {
        var index = 0;
        var sibling = cell.previousElementSibling;
        while (sibling) {
            index += sibling.colSpan || 1;
            sibling = sibling.previousElementSibling;
        }
        return index;
    }

    /** Header texts above a body column, outermost first. */
    function columnTitle(cell) {
        var table = cell.closest('table');
        if (!table) {
            return '';
        }
        var rows = table.querySelectorAll('thead > tr');
        var grid = [];
        for (var r = 0; r < rows.length; r++) {
            var col = 0;
            var cells = rows[r].children;
            grid[r] = grid[r] || [];
            for (var i = 0; i < cells.length; i++) {
                while (grid[r][col]) {
                    col++;
                }
                var span = cells[i].colSpan || 1;
                var rowSpan = cells[i].rowSpan || 1;
                for (var rr = 0; rr < rowSpan; rr++) {
                    grid[r + rr] = grid[r + rr] || [];
                    for (var cc = 0; cc < span; cc++) {
                        grid[r + rr][col + cc] = cells[i];
                    }
                }
                col += span;
            }
        }
        var target = columnIndex(cell);
        var parts = [];
        for (var g = 0; g < grid.length; g++) {
            var head = grid[g][target];
            var text = head ? head.textContent.replace(/\s+/g, ' ').trim() : '';
            if (text && parts.indexOf(text) === -1 && !/^\(?\d+\)?$/.test(text)) {
                parts.push(text);
            }
        }
        return parts.join(' › ');
    }

    function rowTitle(row) {
        var level = row.getAttribute('data-hl');
        var cells = row.children;
        for (var i = 0; i < cells.length && i < 3; i++) {
            var text = cells[i].textContent.replace(/\s+/g, ' ').trim();
            if (text && !/^\d+$/.test(text)) {
                return text;
            }
        }
        return level === 'N' ? 'Grand Total' : '';
    }

    function close() {
        if (popup) {
            popup.remove();
            popup = null;
        }
        if (activeCell) {
            activeCell.classList.remove('cell-history-active');
            activeCell = null;
        }
    }

    function place(cell) {
        var rect = cell.getBoundingClientRect();
        var width = popup.offsetWidth;
        var left = rect.left + window.pageXOffset;
        var maxLeft = window.pageXOffset + document.documentElement.clientWidth - width - 8;
        left = Math.max(window.pageXOffset + 8, Math.min(left, maxLeft));
        var top = rect.bottom + window.pageYOffset + 4;
        var below = window.innerHeight - rect.bottom;
        if (below < popup.offsetHeight + 12 && rect.top > popup.offsetHeight + 12) {
            top = rect.top + window.pageYOffset - popup.offsetHeight - 4;
        }
        popup.style.left = left + 'px';
        popup.style.top = top + 'px';
    }

    function render(cell, bodyHtml) {
        popup.querySelector('.ch-body').innerHTML = bodyHtml;
        place(cell);
    }

    function resultHtml(data) {
        if (!data.available) {
            return '<div>' + escapeHtml(data.message || 'No history available.') + '</div>';
        }
        var html = '<table><thead><tr><th>Value</th><th>From</th><th>To</th></tr></thead><tbody>';
        data.runs.forEach(function (run, i) {
            html += '<tr' + (i === 0 ? ' class="ch-current"' : '') + '>' +
                '<td>' + escapeHtml(formatValue(run.value)) + (i === 0 ? ' <span class="ch-note">(current)</span>' : '') +
                (run.note ? '<div class="ch-note">' + escapeHtml(run.note) + '</div>' : '') + '</td>' +
                '<td>' + escapeHtml(run.from) + '</td>' +
                '<td>' + escapeHtml(run.to || (i === 0 ? 'till now' : '')) + '</td></tr>';
        });
        html += '</tbody></table>';
        var last = data.runs[data.runs.length - 1];
        var foot = 'Current value updated on <strong>' + escapeHtml(data.runs[0].from) + '</strong>.';
        if (data.runs.length === 1) {
            foot = 'No change since ' + escapeHtml(data.historyFrom) + ' (history is kept from that date).';
        } else if (last && last.from === data.historyFrom) {
            foot += ' History is kept from ' + escapeHtml(data.historyFrom) + '; the oldest value may be older.';
        }
        html += '<div class="ch-foot">' + foot + '<br>Source: ' + escapeHtml(data.source) + '.</div>';
        return html;
    }

    function open(cell) {
        var row = cell.closest('tr[data-hc]');
        if (!row || !row.getAttribute('data-hid')) {
            return;
        }
        close();
        activeCell = cell;
        cell.classList.add('cell-history-active');

        var report = cell.closest('#asOnDateReport');
        var asOn = report ? report.getAttribute('data-as-on') : (cell.closest('[data-as-on]') || {getAttribute: function () { return null; }}).getAttribute('data-as-on');
        var params = new URLSearchParams({
            component: row.getAttribute('data-hc'),
            level: row.getAttribute('data-hl'),
            id: row.getAttribute('data-hid'),
            field: cell.getAttribute('data-hf'),
            shown: cell.textContent.trim()
        });
        if (asOn) {
            params.set('asOnDate', asOn);
        }

        popup = document.createElement('div');
        popup.className = 'cell-history-pop';
        popup.setAttribute('role', 'dialog');
        var title = rowTitle(row);
        var column = columnTitle(cell);
        popup.innerHTML =
            '<button type="button" class="ch-close" aria-label="Close">&times;</button>' +
            '<div class="ch-head"><div class="ch-title">' + escapeHtml(title || 'History') + '</div>' +
            (column ? '<div class="ch-sub">' + escapeHtml(column) + '</div>' : '') + '</div>' +
            '<div class="ch-body">Loading history…</div>';
        popup.querySelector('.ch-close').addEventListener('click', close);
        document.body.appendChild(popup);
        place(cell);

        var current = popup;
        fetch(endpoint + '?' + params.toString(), {credentials: 'same-origin', headers: {'Accept': 'application/json'}})
            .then(function (response) {
                var type = response.headers.get('content-type') || '';
                if (response.redirected || response.status === 401 || response.status === 403 || type.indexOf('json') === -1) {
                    throw new Error('login');
                }
                return response.json();
            })
            .then(function (data) {
                if (popup === current) {
                    render(cell, resultHtml(data));
                }
            })
            .catch(function (error) {
                if (popup === current) {
                    render(cell, error && error.message === 'login'
                        ? 'Please log in to see the update history of report values.'
                        : 'Could not load the history. Please try again.');
                }
            });
    }

    document.addEventListener('click', function (event) {
        if (popup && popup.contains(event.target)) {
            return;
        }
        var cell = event.target.closest ? event.target.closest('tr[data-hc] td[data-hf]') : null;
        if (cell && !event.target.closest('a, button, input, select')) {
            if (cell === activeCell) {
                close();
            } else {
                open(cell);
            }
            return;
        }
        close();
    });
    document.addEventListener('keydown', function (event) {
        if (event.key === 'Escape') {
            close();
        }
    });
    document.addEventListener('htmx:beforeSwap', close);
})();
