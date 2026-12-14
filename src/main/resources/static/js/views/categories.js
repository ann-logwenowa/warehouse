import { el, labeled } from '../dom.js';
import { confirmDialog, openFormDialog, toast } from '../ui.js';

/** Category list. Everyone may look; only an administrator sees the change buttons. */
export function createCategoriesView({ api, user }) {
    // Hiding buttons is only convenience: the server refuses these requests for other roles.
    const isAdmin = user.role === 'ADMIN';

    const error = el('p', { class: 'form-error', role: 'alert' });
    const tbody = el('tbody');
    const table = el('table', { class: 'table' },
        el('caption', { class: 'sr-only' }, 'Categories'),
        el('thead', {}, el('tr', {},
            el('th', { scope: 'col' }, 'Name'),
            el('th', { scope: 'col' }, 'Description'),
            isAdmin ? el('th', { scope: 'col' }, 'Actions') : null)),
        tbody);

    const view = el('section', { 'aria-labelledby': 'categories-title' },
        el('div', { class: 'view-head' },
            el('h1', { id: 'categories-title' }, 'Categories'),
            isAdmin ? el('button', { type: 'button', class: 'btn btn-primary', onclick: () => openCategoryDialog() }, 'Add category') : null),
        isAdmin ? null : el('p', { class: 'muted' }, 'Only administrators can change categories.'),
        error,
        el('div', { class: 'table-wrap' }, table));

    function renderRows(categories) {
        if (categories.length === 0) {
            tbody.replaceChildren(el('tr', {},
                el('td', { colspan: isAdmin ? 3 : 2, class: 'empty' }, 'No categories yet.')));
            return;
        }
        tbody.replaceChildren(...categories.map((category) => el('tr', {},
            el('td', {}, category.name),
            el('td', {}, category.description ?? '—'),
            isAdmin
                ? el('td', {}, el('div', { class: 'actions' },
                    el('button', { type: 'button', class: 'btn btn-small', onclick: () => openCategoryDialog(category) }, 'Edit'),
                    el('button', { type: 'button', class: 'btn btn-small btn-danger-outline', onclick: () => removeCategory(category) }, 'Delete')))
                : null)));
    }

    async function load() {
        try {
            renderRows(await api.get('/api/categories'));
            error.textContent = '';
        } catch (requestError) {
            error.textContent = requestError.message;
        }
    }

    function openCategoryDialog(category) {
        const isEdit = category !== undefined;
        const name = el('input', { type: 'text', name: 'name', autocomplete: 'off', value: isEdit ? category.name : '' });
        const description = el('input', {
            type: 'text', name: 'description', autocomplete: 'off',
            value: isEdit && category.description ? category.description : '',
        });
        openFormDialog({
            title: isEdit ? 'Edit category' : 'New category',
            focusOn: name,
            content: [labeled('Name', name), labeled('Description (optional)', description)],
            onSubmit: async () => {
                const body = { name: name.value, description: description.value };
                if (isEdit) {
                    await api.put('/api/categories/' + category.id, body);
                } else {
                    await api.post('/api/categories', body);
                }
                toast(isEdit ? 'Category updated' : 'Category created', 'success');
                load();
            },
        });
    }

    async function removeCategory(category) {
        const confirmed = await confirmDialog(`Delete category "${category.name}"?`);
        if (!confirmed) {
            return;
        }
        try {
            await api.del('/api/categories/' + category.id);
            toast('Category deleted', 'success');
            load();
        } catch (requestError) {
            toast(requestError.message, 'error');
        }
    }

    load();
    return view;
}