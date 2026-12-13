import { el, formatMoney, labeled } from '../dom.js';
import { confirmDialog, toast } from '../ui.js';
import { openProductDialog } from './productDialog.js';

const COLUMNS = [
    { label: 'SKU', sort: 'SKU' },
    { label: 'Name', sort: 'NAME' },
    { label: 'Category', sort: 'CATEGORY' },
    { label: 'In stock', sort: 'QUANTITY', numeric: true },
    { label: 'Purchase price', sort: 'PURCHASE_PRICE', numeric: true },
    { label: 'Sale price', sort: 'SALE_PRICE', numeric: true },
];
const PAGE_SIZES = [10, 20, 50];
const SEARCH_DELAY_MS = 300;
const DEFAULT_FILTERS = { q: '', categoryId: '', minPrice: '', maxPrice: '', inStock: false };

/** The product catalog. All searching, sorting and paging is done by the server in SQL. */
export function createCatalogView({ api, user }) {
    const state = { ...DEFAULT_FILTERS, sort: 'NAME', dir: 'ASC', page: 1, size: 20 };
    let categories = [];
    let requestCounter = 0;
    let searchTimer = null;
    // Hiding the button is only convenience: the server refuses the request for other roles.
    const canDelete = user.role === 'ADMIN';

    // --- controls ---------------------------------------------------------
    const search = el('input', { type: 'search', placeholder: 'SKU or name', oninput: onSearchInput });
    const categoryFilter = el('select', { onchange: onFilterChange },
        el('option', { value: '' }, 'All categories'));
    const minPrice = el('input', { type: 'number', step: '0.01', onchange: onFilterChange });
    const maxPrice = el('input', { type: 'number', step: '0.01', onchange: onFilterChange });
    const inStock = el('input', { type: 'checkbox', onchange: onFilterChange });
    const pageSize = el('select', { onchange: onFilterChange },
        PAGE_SIZES.map((size) => el('option', { value: size, selected: size === state.size }, size)));

    const filters = el('form', { class: 'filters', onsubmit: (event) => event.preventDefault() },
        labeled('Search', search),
        labeled('Category', categoryFilter),
        labeled('Min price', minPrice),
        labeled('Max price', maxPrice),
        labeled('Rows per page', pageSize),
        el('label', { class: 'check' }, inStock, el('span', {}, 'In stock only')),
        el('button', { type: 'button', class: 'btn', onclick: resetFilters }, 'Reset'));

    // --- table and pager --------------------------------------------------
    const error = el('p', { class: 'form-error', role: 'alert' });
    const headRow = el('tr');
    const tbody = el('tbody');
    const table = el('table', { class: 'table' },
        el('caption', { class: 'sr-only' }, 'Products'),
        el('thead', {}, headRow),
        tbody);

    const summary = el('span', { class: 'muted' });
    const pageInfo = el('span');
    const previous = el('button', { type: 'button', class: 'btn', onclick: () => goTo(state.page - 1) }, 'Previous');
    const next = el('button', { type: 'button', class: 'btn', onclick: () => goTo(state.page + 1) }, 'Next');
    const pager = el('div', { class: 'pager' }, summary,
        el('div', { class: 'pager-controls' }, previous, pageInfo, next));

    const view = el('section', { class: 'catalog', 'aria-labelledby': 'catalog-title' },
        el('div', { class: 'view-head' },
            el('h1', { id: 'catalog-title' }, 'Product catalog'),
            el('button', { type: 'button', class: 'btn btn-primary', onclick: addProduct }, 'Add product')),
        filters,
        error,
        el('div', { class: 'table-wrap' }, table),
        pager);

    // --- rendering --------------------------------------------------------
    function renderHead() {
        headRow.replaceChildren(
            ...COLUMNS.map(sortableHeader),
            el('th', { scope: 'col' }, 'Actions'));
    }

    function sortableHeader(column) {
        const active = state.sort === column.sort;
        const arrow = active ? (state.dir === 'ASC' ? ' ▲' : ' ▼') : '';
        return el('th', {
            scope: 'col',
            class: column.numeric ? 'num' : null,
            'aria-sort': active ? (state.dir === 'ASC' ? 'ascending' : 'descending') : 'none',
        }, el('button', { type: 'button', class: 'sort-btn', onclick: () => sortBy(column.sort) },
            column.label + arrow));
    }

    function renderRows(items) {
        if (items.length === 0) {
            tbody.replaceChildren(el('tr', {},
                el('td', { colspan: COLUMNS.length + 1, class: 'empty' }, 'No products match the filters.')));
            return;
        }
        tbody.replaceChildren(...items.map(renderRow));
    }

    function renderRow(product) {
        return el('tr', {},
            el('td', {}, product.sku),
            el('td', {}, product.name),
            el('td', {}, product.categoryName),
            el('td', { class: 'num' }, String(product.quantity),
                product.quantity === 0 ? el('span', { class: 'badge' }, 'Out of stock') : null),
            el('td', { class: 'num' }, formatMoney(product.purchasePrice)),
            el('td', { class: 'num' }, formatMoney(product.salePrice)),
            el('td', { class: 'actions' },
                el('button', { type: 'button', class: 'btn btn-small', onclick: () => editProduct(product) }, 'Edit'),
                canDelete
                    ? el('button', { type: 'button', class: 'btn btn-small btn-danger-outline', onclick: () => removeProduct(product) }, 'Delete')
                    : null));
    }

    function totalPages(page) {
        return Math.max(1, Math.ceil(page.totalItems / page.pageSize));
    }

    function renderPager(page) {
        const pages = totalPages(page);
        const from = page.totalItems === 0 ? 0 : (page.page - 1) * page.pageSize + 1;
        const to = from === 0 ? 0 : from + page.items.length - 1;
        summary.textContent = `Showing ${from}–${to} of ${page.totalItems}`;
        pageInfo.textContent = `Page ${page.page} of ${pages}`;
        previous.disabled = page.page <= 1;
        next.disabled = page.page >= pages;
    }

    // --- loading ----------------------------------------------------------
    function buildQuery() {
        const params = new URLSearchParams({
            sort: state.sort, dir: state.dir, page: state.page, size: state.size,
        });
        const optional = {
            q: state.q.trim(),
            categoryId: state.categoryId,
            minPrice: state.minPrice,
            maxPrice: state.maxPrice,
        };
        for (const [key, value] of Object.entries(optional)) {
            if (value !== '') {
                params.set(key, value);
            }
        }
        if (state.inStock) {
            params.set('inStock', 'true');
        }
        return params.toString();
    }

    async function load() {
        // Only the answer to the newest request may update the screen.
        const ticket = ++requestCounter;
        table.setAttribute('aria-busy', 'true');
        try {
            const page = await api.get('/api/products?' + buildQuery());
            if (ticket !== requestCounter) {
                return;
            }
            if (state.page > totalPages(page)) {
                // For example the last row of the last page was deleted: go back one page.
                state.page = totalPages(page);
                await load();
                return;
            }
            error.textContent = '';
            renderRows(page.items);
            renderPager(page);
        } catch (requestError) {
            if (ticket !== requestCounter) {
                return;
            }
            error.textContent = requestError.message;
            tbody.replaceChildren();
            summary.textContent = '';
        } finally {
            if (ticket === requestCounter) {
                table.setAttribute('aria-busy', 'false');
            }
        }
    }

    // --- event handlers ---------------------------------------------------
    function onSearchInput() {
        clearTimeout(searchTimer);
        searchTimer = setTimeout(() => {
            state.q = search.value;
            state.page = 1;
            load();
        }, SEARCH_DELAY_MS);
    }

    function onFilterChange() {
        state.categoryId = categoryFilter.value;
        state.minPrice = minPrice.value;
        state.maxPrice = maxPrice.value;
        state.inStock = inStock.checked;
        state.size = Number(pageSize.value);
        state.page = 1;
        load();
    }

    function resetFilters() {
        clearTimeout(searchTimer);
        Object.assign(state, DEFAULT_FILTERS, { page: 1 });
        search.value = '';
        categoryFilter.value = '';
        minPrice.value = '';
        maxPrice.value = '';
        inStock.checked = false;
        load();
    }

    function sortBy(field) {
        if (state.sort === field) {
            state.dir = state.dir === 'ASC' ? 'DESC' : 'ASC';
        } else {
            state.sort = field;
            state.dir = 'ASC';
        }
        state.page = 1;
        renderHead();
        load();
    }

    function goTo(page) {
        state.page = page;
        load();
    }

    function addProduct() {
        openProductDialog({ api, categories, onSaved: load });
    }

    function editProduct(product) {
        openProductDialog({ api, categories, product, onSaved: load });
    }

    async function removeProduct(product) {
        const confirmed = await confirmDialog(
            `Delete product ${product.sku} (${product.name})? This cannot be undone.`);
        if (!confirmed) {
            return;
        }
        try {
            await api.del('/api/products/' + product.id);
            toast('Product deleted', 'success');
            load();
        } catch (requestError) {
            toast(requestError.message, 'error');
        }
    }

    // --- start ------------------------------------------------------------
    async function init() {
        renderHead();
        try {
            categories = await api.get('/api/categories');
            for (const category of categories) {
                categoryFilter.append(el('option', { value: category.id }, category.name));
            }
        } catch (requestError) {
            error.textContent = requestError.message;
        }
        await load();
    }
    init();

    return view;
}