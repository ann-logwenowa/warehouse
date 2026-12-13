import { el, labeled } from '../dom.js';

/** The login screen. onLoggedIn receives the user returned by the server. */
export function createLoginView({ api, message, onLoggedIn }) {
    const error = el('p', { class: 'form-error', role: 'alert' }, message ?? '');
    const username = el('input', { type: 'text', name: 'username', autocomplete: 'username', required: true, autofocus: true });
    const password = el('input', { type: 'password', name: 'password', autocomplete: 'current-password', required: true });
    const submit = el('button', { type: 'submit', class: 'btn btn-primary' }, 'Log in');

    const form = el('form', {
            class: 'card login',
            onsubmit: async (event) => {
                event.preventDefault();
                error.textContent = '';
                submit.disabled = true;
                try {
                    const user = await api.post('/api/auth/login',
                        { username: username.value, password: password.value }, { auth: false });
                    onLoggedIn(user);
                } catch (requestError) {
                    error.textContent = requestError.message;
                    password.value = '';
                    password.focus();
                } finally {
                    submit.disabled = false;
                }
            },
        },
        el('h1', {}, 'Warehouse'),
        el('p', { class: 'muted' }, 'Log in to continue'),
        labeled('Username', username),
        labeled('Password', password),
        error,
        submit);

    return el('div', { class: 'login-page' }, form);
}