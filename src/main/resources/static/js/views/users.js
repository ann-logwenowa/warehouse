import { el, labeled } from '../dom.js';
import { openFormDialog, toast } from '../ui.js';

const ROLES = ['STOREKEEPER', 'ADMIN'];

/** Administrator-only page: create accounts and see what each role may do. */
export function createUsersView({ api }) {
    function openUserDialog() {
        const username = el('input', { type: 'text', name: 'username', autocomplete: 'off' });
        const fullName = el('input', { type: 'text', name: 'fullName', autocomplete: 'off' });
        const password = el('input', { type: 'password', name: 'password', autocomplete: 'new-password' });
        const role = el('select', { name: 'role' }, ROLES.map((name) => el('option', { value: name }, name)));
        openFormDialog({
            title: 'New user',
            submitLabel: 'Create user',
            focusOn: username,
            content: [
                labeled('Username', username, 'Latin letters, digits, dots, hyphens, underscores (3–30)'),
                labeled('Full name', fullName),
                labeled('Password', password, 'At least 8 characters, with a letter and a digit'),
                labeled('Role', role),
            ],
            onSubmit: async () => {
                const created = await api.post('/api/users', {
                    username: username.value,
                    fullName: fullName.value,
                    password: password.value,
                    role: role.value,
                });
                toast(`User ${created.username} created`, 'success');
            },
        });
    }

    return el('section', { 'aria-labelledby': 'users-title' },
        el('div', { class: 'view-head' },
            el('h1', { id: 'users-title' }, 'Users'),
            el('button', { type: 'button', class: 'btn btn-primary', onclick: openUserDialog }, 'Add user')),
        el('div', { class: 'table-wrap' },
            el('table', { class: 'table' },
                el('caption', { class: 'sr-only' }, 'What each role may do'),
                el('thead', {}, el('tr', {},
                    el('th', { scope: 'col' }, 'Role'),
                    el('th', { scope: 'col' }, 'May do'))),
                el('tbody', {},
                    el('tr', {},
                        el('td', {}, 'ADMIN'),
                        el('td', {}, 'Everything a storekeeper can, plus: manage categories, delete products, create users, see the author activity report.')),
                    el('tr', {},
                        el('td', {}, 'STOREKEEPER'),
                        el('td', {}, 'View the catalog, categories, documents and reports (except the author activity report); create and edit products; create, edit, post and cancel documents.'))))));
}