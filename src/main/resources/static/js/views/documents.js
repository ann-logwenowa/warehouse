import { el, formatMoney, labeled } from '../dom.js';
import {
    DOCUMENT_STATUSES, DOCUMENT_TYPES, formatDateTime, statusBadge, statusLabel, typeLabel,
} from '../format.js';
import { createPager } from '../pager.js';
import { createProductPicker } from '../productPicker.js';
import { openFormDialog, toast } from '../ui.js';

const PAGE_SIZE = 20;
const HEADERS = [
    { label: '#' }, { label: 'Type' }, { label: 'Status' }, { label: 'Created' },
    { label: 'Posted' }, { label: 'By' }, { label: 'Items', numeric: true }, { label: 'Total', numeric: true },
];

/** The list of stock documents. Filtering and paging are done by the server in SQL. */
export function createDocumentsView({ api }) {
    const state = { type: '', status: '', page: 1 };
    let requestCounter = 0;

    const typeFilter = el('select', { onchange: onFilterChange },
        el('option', { value: '' }, 'All types'),
        DOCUMENT_TYPES.map((type) => el('option', { value: type }, typeLabel(type))));
    const statusFilter = el('select', { onchange: onFilterChange },
        el('option', { value: '' }, 'All statuses'),
        DOCUMENT_STATUSES.map((status) => el('option', { value: status }, statusLabel(status))));

    const error = el('p', { class: 'form-error', role: 'alert' });
    const tbody = el('tbody');
    const table = el('table', { class: 'table' },
        el('caption', { class: 'sr-only' }, 'Stock documents'),
        el('thead', {}, el('tr', {},
            HEADERS.map((header) => el('th', { scope: 'col', class: header.numeric ? 'num' : null }, header.label)))),
        tbody);
    const pager = createPager(goTo);

    const view = el('section', { 'aria-labelledby': 'documents-title' },
        el('div', { class: 'view-head' },
            el('h1', { id: 'documents-title' }, 'Stock documents'),
            el('button', { type: 'button', class: 'btn btn-primary', onclick: addDocument }, 'New document')),
        el('form', { class: 'filters', onsubmit: (event) => event.preventDefault() },
            labeled('Type', typeFilter),
            labeled('Status', statusFilter)),
        error,
        el('div', { class: 'table-wrap' }, table),
        pager.element);

    function renderRows(items) {
        if (items.length === 0) {
            tbody.replaceChildren(el('tr', {},
                el('td', { colspan: HEADERS.length, class: 'empty' }, 'No documents match the filters.')));
            return;
        }
        tbody.replaceChildren(...items.map((doc) => el('tr', {},
            el('td', {}, el('a', { href: '#/documents/' + doc.id }, '#' + doc.id)),
            el('td', {}, typeLabel(doc.type)),
            el('td', {}, statusBadge(doc.status)),
            el('td', {}, formatDateTime(doc.createdAt)),
            el('td', {}, formatDateTime(doc.postedAt)),
            el('td', {}, doc.createdBy),
            el('td', { class: 'num' }, String(doc.itemCount)),
            el('td', { class: 'num' }, formatMoney(doc.total)))));
    }

    async function load() {
        // Only the answer to the newest request may update the screen.
        const ticket = ++requestCounter;
        table.setAttribute('aria-busy', 'true');
        try {
            const params = new URLSearchParams({ page: state.page, size: PAGE_SIZE });
            if (state.type !== '') {
                params.set('type', state.type);
            }
            if (state.status !== '') {
                params.set('status', state.status);
            }
            const page = await api.get('/api/documents?' + params);
            if (ticket !== requestCounter) {
                return;
            }
            error.textContent = '';
            renderRows(page.items);
            pager.update(page);
        } catch (requestError) {
            if (ticket !== requestCounter) {
                return;
            }
            error.textContent = requestError.message;
            tbody.replaceChildren();
            pager.clear();
        } finally {
            if (ticket === requestCounter) {
                table.setAttribute('aria-busy', 'false');
            }
        }
    }

    function onFilterChange() {
        state.type = typeFilter.value;
        state.status = statusFilter.value;
        state.page = 1;
        load();
    }

    function goTo(page) {
        state.page = page;
        load();
    }

    /** Creates a draft together with its first line in one server transaction. */
    function addDocument() {
        const type = el('select', { name: 'type' },
            DOCUMENT_TYPES.map((name) => el('option', { value: name }, typeLabel(name))));
        const note = el('input', { type: 'text', name: 'note', autocomplete: 'off' });
        const picker = createProductPicker(api);
        const quantity = el('input', { type: 'number', step: '1', min: '1', name: 'quantity', value: '1' });
        openFormDialog({
            title: 'New document',
            submitLabel: 'Create draft',
            focusOn: type,
            content: [
                labeled('Type', type),
                labeled('Note (optional)', note),
                labeled('First product', picker.element, 'The draft and its first line are saved in one transaction'),
                labeled('Quantity', quantity),
            ],
            onSubmit: async () => {
                const product = picker.selected();
                const created = await api.post('/api/documents/with-items', {
                    type: type.value,
                    note: note.value,
                    items: [{
                        productId: product === null ? null : product.id,
                        quantity: quantity.value === '' ? null : Number(quantity.value),
                    }],
                });
                toast('Draft created', 'success');
                location.hash = '#/documents/' + created.id;
            },
        });
    }

    load();
    return view;
}