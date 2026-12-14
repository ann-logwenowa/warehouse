import { createApi } from './api.js';
import { clear, el } from './dom.js';
import { toast } from './ui.js';
import { createCatalogView } from './views/catalog.js';
import { createCategoriesView } from './views/categories.js';
import { createDocumentDetailView } from './views/documentDetail.js';
import { createDocumentsView } from './views/documents.js';
import { createLoginView } from './views/login.js';
import { createUsersView } from './views/users.js';
import { createReportsView } from './views/reports.js';

/**
 * Pages of the application. "roles" limits who sees a page in the menu; it is only
 * convenience, because the server checks every request again.
 * A hash like #/documents/12 opens the page "documents" with arg = "12".
 */
const PAGES = [
    { path: 'catalog', title: 'Catalog', create: createCatalogView },
    {
        path: 'documents',
        title: 'Documents',
        create: (context) => (context.arg === undefined
            ? createDocumentsView(context)
            : createDocumentDetailView(context)),
    },
    { path: 'categories', title: 'Categories', create: createCategoriesView },
    { path: 'reports', title: 'Reports', create: createReportsView },
    { path: 'users', title: 'Users', roles: ['ADMIN'], create: createUsersView },
];

const root = document.getElementById('app');
const api = createApi(() => showLogin('Your session has expired. Please log in again.'));
// Who is logged in. Used only to build the screen: the server decides what is allowed.
let currentUser = null;

function isAllowed(page) {
    return !page.roles || page.roles.includes(currentUser.role);
}

function parseHash(hash) {
    const [path, arg] = hash.replace(/^#\/?/, '').split('/');
    const page = PAGES.find((item) => item.path === path);
    if (!page || !isAllowed(page)) {
        return null;
    }
    return { page, arg: arg === undefined || arg === '' ? undefined : arg };
}

function showLogin(message) {
    currentUser = null;
    for (const dialog of document.querySelectorAll('dialog[open]')) {
        dialog.close();
    }
    clear(root);
    root.append(createLoginView({ api, message, onLoggedIn: showApp }));
}

function showApp(user) {
    currentUser = user;
    const nav = el('nav', { class: 'nav', 'aria-label': 'Main' },
        PAGES.filter(isAllowed).map((page) =>
            el('a', { href: '#/' + page.path, 'data-path': page.path }, page.title)));
    const header = el('header', { class: 'topbar' },
        el('span', { class: 'brand' }, 'Warehouse'),
        nav,
        el('span', { class: 'user' }, `${user.fullName} (${user.role})`),
        el('button', { type: 'button', class: 'btn', onclick: logout }, 'Log out'));
    clear(root);
    root.append(header, el('main', { id: 'view', class: 'main' }));
    renderPage();
}

function renderPage() {
    const main = document.getElementById('view');
    if (!currentUser || !main) {
        return;
    }
    const target = parseHash(location.hash);
    if (!target) {
        // Unknown page or no permission: go to the first page ("hashchange" renders it).
        location.hash = '#/' + PAGES[0].path;
        return;
    }
    for (const link of document.querySelectorAll('.nav a')) {
        if (link.dataset.path === target.page.path) {
            link.setAttribute('aria-current', 'page');
        } else {
            link.removeAttribute('aria-current');
        }
    }
    clear(main);
    main.append(target.page.create({ api, user: currentUser, arg: target.arg }));
}

async function logout() {
    try {
        await api.post('/api/auth/logout', undefined, { auth: false });
    } catch (error) {
        if (error.status !== 401) {
            toast(error.message, 'error');
            return;
        }
    }
    showLogin();
}

function showFatal(message) {
    clear(root);
    root.append(el('div', { class: 'login-page' },
        el('div', { class: 'card login' },
            el('h1', {}, 'Warehouse'),
            el('p', { class: 'form-error', role: 'alert' }, message),
            el('button', { type: 'button', class: 'btn btn-primary', onclick: start }, 'Try again'))));
}

async function start() {
    try {
        showApp(await api.get('/api/auth/me', { auth: false }));
    } catch (error) {
        if (error.status === 401) {
            showLogin();
        } else {
            showFatal(error.message);
        }
    }
}

window.addEventListener('hashchange', renderPage);
start();