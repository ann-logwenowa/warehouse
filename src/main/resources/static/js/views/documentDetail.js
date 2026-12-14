import { el, formatMoney, labeled } from '../dom.js';
import { formatDateTime, statusBadge, typeLabel } from '../format.js';
import { createProductPicker } from '../productPicker.js';
import { confirmDialog, toast } from '../ui.js';

function quantityOf(input) {
    return input.value === '' ? null : Number(input.value);
}

function statusNote(doc) {
    if (doc.status === 'POSTED') {
        return 'This document is posted: the stock has been updated and it can no longer be changed.';
    }
    if (doc.status === 'CANCELLED') {
        return 'This document was cancelled: the stock was not changed.';
    }
    return 'Draft: the stock changes only when the document is posted.';
}

/** One document with its lines. A draft can be edited, posted or cancelled. */
export function createDocumentDetailView({ api, arg }) {
    const path = '/api/documents/' + encodeURIComponent(arg);
    let current = null;

    const error = el('p', { class: 'form-error', role: 'alert' });
    const body = el('div');
    const view = el('section', { class: 'document' },
        el('p', {}, el('a', { href: '#/documents' }, '← All documents')),
        error,
        body);

    async function refresh() {
        try {
            render(await api.get(path));
        } catch (requestError) {
            error.textContent = requestError.message;
        }
    }

    /** Runs a change on the server; on success shows the updated document it returns. */
    async function run(action, successMessage) {
        error.textContent = '';
        try {
            render(await action());
            toast(successMessage, 'success');
        } catch (requestError) {
            error.textContent = requestError.message;
            toast(requestError.message, 'error');
            if (requestError.status === 409) {
                // The document may have changed since it was loaded: show its real state.
                await refresh();
            }
        }
    }

    function render(doc) {
        current = doc;
        body.replaceChildren(...[
            renderHeader(doc),
            renderLines(doc),
            doc.status === 'DRAFT' ? renderAddLine() : null,
        ].filter(Boolean));
    }

    function renderHeader(doc) {
        const actions = doc.status === 'DRAFT'
            ? el('div', { class: 'actions' },
                el('button', { type: 'button', class: 'btn btn-primary', onclick: postDocument }, 'Post document'),
                el('button', { type: 'button', class: 'btn btn-danger-outline', onclick: cancelDocument }, 'Cancel document'))
            : null;
        return el('div', { class: 'view-head' },
            el('div', {},
                el('h1', {}, `${typeLabel(doc.type)} #${doc.id} `, statusBadge(doc.status)),
                el('p', { class: 'muted' },
                    `Created by ${doc.createdBy} on ${formatDateTime(doc.createdAt)}`,
                    doc.postedAt ? ` · Posted ${formatDateTime(doc.postedAt)}` : null),
                doc.note ? el('p', {}, 'Note: ' + doc.note) : null,
                el('p', { class: 'hint' }, statusNote(doc))),
            actions);
    }

    function renderLines(doc) {
        const editable = doc.status === 'DRAFT';
        const columns = ['SKU', 'Product', 'Quantity', 'Unit price', 'Line total'];
        const head = el('tr', {},
            columns.map((name, index) => el('th', { scope: 'col', class: index >= 2 ? 'num' : null }, name)),
            editable ? el('th', { scope: 'col' }, 'Actions') : null);
        const rows = doc.items.length === 0
            ? [el('tr', {}, el('td', { colspan: editable ? 6 : 5, class: 'empty' }, 'No lines yet.'))]
            : doc.items.map((item) => renderLine(item, editable));
        return el('div', { class: 'table-wrap' },
            el('table', { class: 'table' },
                el('caption', { class: 'sr-only' }, 'Document lines'),
                el('thead', {}, head),
                el('tbody', {}, rows),
                el('tfoot', {}, el('tr', {},
                    el('th', { scope: 'row', colspan: 4, class: 'num' }, 'Total'),
                    el('th', { class: 'num' }, formatMoney(doc.total)),
                    editable ? el('th') : null))));
    }

    function renderLine(item, editable) {
        return el('tr', {},
            el('td', {}, item.sku),
            el('td', {}, item.productName),
            el('td', { class: 'num' }, editable ? quantityEditor(item) : String(item.quantity)),
            el('td', { class: 'num' }, formatMoney(item.unitPrice)),
            el('td', { class: 'num' }, formatMoney(item.lineTotal)),
            editable
                ? el('td', {}, el('button', {
                    type: 'button',
                    class: 'btn btn-small btn-danger-outline',
                    onclick: () => run(() => api.del(`${path}/items/${item.productId}`), 'Line removed'),
                }, 'Remove'))
                : null);
    }

    function quantityEditor(item) {
        const input = el('input', {
            type: 'number', step: '1', min: '1', value: item.quantity, 'aria-label': 'Quantity of ' + item.sku,
        });
        const update = el('button', {
            type: 'button',
            class: 'btn btn-small',
            onclick: () => run(
                () => api.put(`${path}/items/${item.productId}`, { quantity: quantityOf(input) }),
                'Quantity updated'),
        }, 'Update');
        return el('span', { class: 'qty-editor' }, input, update);
    }

    function renderAddLine() {
        const picker = createProductPicker(api);
        const quantity = el('input', { type: 'number', step: '1', min: '1', value: '1' });
        const form = el('form', {
                class: 'filters',
                novalidate: true,
                onsubmit: (event) => {
                    event.preventDefault();
                    const product = picker.selected();
                    run(() => api.post(`${path}/items`, {
                        productId: product === null ? null : product.id,
                        quantity: quantityOf(quantity),
                    }), 'Line added');
                },
            },
            labeled('Product', picker.element),
            labeled('Quantity', quantity),
            el('button', { type: 'submit', class: 'btn btn-primary' }, 'Add line'));
        return el('div', { class: 'section-gap' },
            form,
            el('p', { class: 'hint' },
                'The price comes from the catalog (sale price for sales, purchase price for receipts and write-offs) '
                + 'and is saved in the line, so later catalog changes do not affect this document.'));
    }

    async function postDocument() {
        const doc = current;
        const effect = doc.type === 'RECEIPT' ? 'increase' : 'decrease';
        const confirmed = await confirmDialog(
            `Post ${typeLabel(doc.type).toLowerCase()} #${doc.id}? The stock of ${doc.items.length} product(s) `
            + `will ${effect}. This cannot be undone.`,
            'Post', { danger: false });
        if (confirmed) {
            await run(() => api.post(path + '/post'), 'Document posted');
        }
    }

    async function cancelDocument() {
        const doc = current;
        const confirmed = await confirmDialog(
            `Cancel document #${doc.id}? A cancelled document cannot be reopened.`,
            'Yes, cancel document');
        if (confirmed) {
            await run(() => api.post(path + '/cancel'), 'Document cancelled');
        }
    }

    refresh();
    return view;
}