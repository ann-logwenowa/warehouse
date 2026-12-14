import { el } from './dom.js';

export function totalPages(page) {
    return Math.max(1, Math.ceil(page.totalItems / page.pageSize));
}

/** Previous/Next buttons with a "Showing a–b of n" line. onPage gets the requested page number. */
export function createPager(onPage) {
    let current = 1;
    const summary = el('span', { class: 'muted' });
    const pageInfo = el('span');
    const previous = el('button', { type: 'button', class: 'btn', onclick: () => onPage(current - 1) }, 'Previous');
    const next = el('button', { type: 'button', class: 'btn', onclick: () => onPage(current + 1) }, 'Next');
    const element = el('div', { class: 'pager' }, summary,
        el('div', { class: 'pager-controls' }, previous, pageInfo, next));

    function update(page) {
        current = page.page;
        const pages = totalPages(page);
        const from = page.totalItems === 0 ? 0 : (page.page - 1) * page.pageSize + 1;
        const to = from === 0 ? 0 : from + page.items.length - 1;
        summary.textContent = `Showing ${from}–${to} of ${page.totalItems}`;
        pageInfo.textContent = `Page ${page.page} of ${pages}`;
        previous.disabled = page.page <= 1;
        next.disabled = page.page >= pages;
    }

    function clear() {
        summary.textContent = '';
    }

    return { element, update, clear };
}