import { createApi } from './api.js';
import { clear, el } from './dom.js';
import { toast } from './ui.js';
import { createCatalogView } from './views/catalog.js';
import { createLoginView } from './views/login.js';

/** Pages of the application. Stage 16 adds categories and documents here. */
const PAGES = [
    { path: '/catalog', title: 'Catalog', create: createCatalogView },
];

const root = document.getElementById('app');
const api = createApi(() => showLogin('Your session has expired. Please log in again.'));
// Who is logged in. Used only to build the screen: the server decides what is allowed.
let currentUser = null;

function findPage(hash) {
    return PAGES.find((page) => '#' + page.path === hash);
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
        PAGES.map((page) => el('a', { href: '#' + page.path, 'data-path': page.path }, page.title)));
    const header = el('header', { class: 'topbar' },
        el('span', { class: 'brand' }, 'Warehouse'),
        nav,
        el('span', { class: 'user' }, `${user.fullName} (${user.role})`),
        el('button', { type: 'button', class: 'btn', onclick: logout }, 'Log out'));
    clear(root);
    root.append(header, el('main', { id: 'view', class: 'main' }));

    if (findPage(location.hash)) {
        renderPage();
    } else {
        // Changing the hash fires "hashchange", which renders the page.
        location.hash = '#' + PAGES[0].path;
    }
}

function renderPage() {
    const page = findPage(location.hash);
    const main = document.getElementById('view');
    if (!page || !main || !currentUser) {
        return;
    }
    for (const link of document.querySelectorAll('.nav a')) {
        if (link.dataset.path === page.path) {
            link.setAttribute('aria-current', 'page');
        } else {
            link.removeAttribute('aria-current');
        }
    }
    clear(main);
    main.append(page.create({ api, user: currentUser }));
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