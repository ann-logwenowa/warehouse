import { el, formatCount, formatMoney, labeled } from '../dom.js';
import { saveFile, toast } from '../ui.js';

const REPORTS = [
    { key: 'stock-by-category', title: 'Stock value by category', period: false, minUnits: false },
    { key: 'top-products', title: 'Best-selling products', period: true, minUnits: true },
    { key: 'user-activity', title: 'Posted documents by author', period: true, minUnits: false, roles: ['ADMIN'] },
];

function formatValue(column, value) {
    if (value === '' || value === null || value === undefined) {
        return '';
    }
    if (column.type === 'MONEY') {
        return formatMoney(value);
    }
    if (column.type === 'COUNT') {
        return formatCount(value);
    }
    return String(value);
}

function cell(tag, column, value) {
    return el(tag, { class: column.type === 'TEXT' ? null : 'num' }, formatValue(column, value));
}

/** Report page. The table is built from what the server returns; all sums come from the server. */
export function createReportsView({ api, user }) {
    // Hiding a report is only convenience: the server refuses it for other roles.
    const available = REPORTS.filter((report) => !report.roles || report.roles.includes(user.role));
    let requestCounter = 0;

    const reportSelect = el('select', { onchange: onReportChange },
        available.map((report) => el('option', { value: report.key }, report.title)));
    const from = el('input', { type: 'date' });
    const to = el('input', { type: 'date' });
    const minUnits = el('input', { type: 'number', step: '1', min: '1', placeholder: '1' });
    const fromField = labeled('From', from, 'Empty: 30 days before the end date');
    const toField = labeled('To', to, 'Empty: today');
    const minUnitsField = labeled('Minimum units sold', minUnits);

    const error = el('p', { class: 'form-error', role: 'alert' });
    const heading = el('h2', { class: 'report-heading' });
    const subtitle = el('p', { class: 'muted' });
    const output = el('div');

    const form = el('form', {
            class: 'filters',
            novalidate: true,
            onsubmit: (event) => {
                event.preventDefault();
                load();
            },
        },
        labeled('Report', reportSelect),
        fromField,
        toField,
        minUnitsField,
        el('button', { type: 'submit', class: 'btn btn-primary' }, 'Show'),
        el('button', { type: 'button', class: 'btn', onclick: exportCsv }, 'Download CSV'));

    const view = el('section', { 'aria-labelledby': 'reports-title' },
        el('div', { class: 'view-head' }, el('h1', { id: 'reports-title' }, 'Reports')),
        form,
        error,
        heading,
        subtitle,
        output);

    function current() {
        return available.find((report) => report.key === reportSelect.value);
    }

    function syncFields() {
        const report = current();
        fromField.hidden = !report.period;
        toField.hidden = !report.period;
        minUnitsField.hidden = !report.minUnits;
    }

    function query(report) {
        const params = new URLSearchParams();
        if (report.period) {
            if (from.value !== '') {
                params.set('from', from.value);
            }
            if (to.value !== '') {
                params.set('to', to.value);
            }
        }
        if (report.minUnits && minUnits.value.trim() !== '') {
            params.set('minUnits', minUnits.value.trim());
        }
        const text = params.toString();
        return text === '' ? '' : '?' + text;
    }

    function renderTable(table) {
        heading.textContent = table.title;
        subtitle.textContent = table.subtitle;
        const head = el('tr', {}, table.columns.map((column) =>
            el('th', { scope: 'col', class: column.type === 'TEXT' ? null : 'num' }, column.title)));
        const body = table.rows.length === 0
            ? [el('tr', {}, el('td', { colspan: table.columns.length, class: 'empty' }, 'No data to show.'))]
            : table.rows.map((row) => el('tr', {},
                row.map((value, index) => cell('td', table.columns[index], value))));
        const foot = table.rows.length === 0
            ? null
            : el('tfoot', {}, el('tr', {},
                table.totals.map((value, index) => cell('th', table.columns[index], value))));
        output.replaceChildren(el('div', { class: 'table-wrap' },
            el('table', { class: 'table' },
                el('caption', { class: 'sr-only' }, table.title),
                el('thead', {}, head),
                el('tbody', {}, body),
                foot)));
    }

    async function load() {
        const report = current();
        // Only the answer to the newest request may update the screen.
        const ticket = ++requestCounter;
        try {
            const table = await api.get(`/api/reports/${report.key}${query(report)}`);
            if (ticket !== requestCounter) {
                return;
            }
            error.textContent = '';
            renderTable(table);
        } catch (requestError) {
            if (ticket !== requestCounter) {
                return;
            }
            error.textContent = requestError.message;
            heading.textContent = '';
            subtitle.textContent = '';
            output.replaceChildren();
        }
    }

    async function exportCsv() {
        const report = current();
        try {
            const file = await api.download(`/api/reports/${report.key}/export${query(report)}`);
            saveFile(file.blob, file.filename);
            toast('Report downloaded', 'success');
        } catch (requestError) {
            toast(requestError.message, 'error');
        }
    }

    function onReportChange() {
        syncFields();
        error.textContent = '';
        load();
    }

    syncFields();
    load();
    return view;
}