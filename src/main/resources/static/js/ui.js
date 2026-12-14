import { el } from './dom.js';

/**
 * Shows a modal question; resolves to true only if the user confirms.
 * Use { danger: false } for a confirmation that is not destructive.
 */
export function confirmDialog(message, confirmLabel = 'Delete', { danger = true } = {}) {
    return new Promise((resolve) => {
        const cancel = el('button', { type: 'button', class: 'btn', onclick: () => dialog.close('cancel') }, 'Cancel');
        const confirm = el('button', {
            type: 'button',
            class: danger ? 'btn btn-danger' : 'btn btn-primary',
            onclick: () => dialog.close('confirm'),
        }, confirmLabel);
        const dialog = el('dialog', { class: 'dialog' },
            el('p', {}, message),
            el('div', { class: 'dialog-actions' }, cancel, confirm));
        dialog.addEventListener('close', () => {
            resolve(dialog.returnValue === 'confirm');
            dialog.remove();
        });
        document.body.append(dialog);
        dialog.showModal();
    });
}

/** Shows a short message in the corner; kind is 'info', 'success' or 'error'. */
export function toast(message, kind = 'info') {
    const node = el('div', { class: 'toast toast-' + kind }, message);
    document.getElementById('toasts').append(node);
    setTimeout(() => node.remove(), 4000);
}

/**
 * Opens a modal form. onSubmit does the request; if it throws, the error message is shown
 * inside the form and the dialog stays open, otherwise the dialog closes.
 * The form has no browser-side validation (novalidate): the server checks every rule.
 */
export function openFormDialog({ title, content, submitLabel = 'Save', focusOn, onSubmit }) {
    const error = el('p', { class: 'form-error', role: 'alert' });
    const save = el('button', { type: 'submit', class: 'btn btn-primary' }, submitLabel);
    const cancel = el('button', { type: 'button', class: 'btn', onclick: () => dialog.close() }, 'Cancel');
    const form = el('form', { class: 'form', novalidate: true, onsubmit: submit },
        el('h2', {}, title),
        content,
        error,
        el('div', { class: 'dialog-actions' }, cancel, save));
    const dialog = el('dialog', { class: 'dialog' }, form);
    dialog.addEventListener('close', () => dialog.remove());

    async function submit(event) {
        event.preventDefault();
        error.textContent = '';
        save.disabled = true;
        try {
            await onSubmit();
            dialog.close('saved');
        } catch (requestError) {
            error.textContent = requestError.message;
        } finally {
            save.disabled = false;
        }
    }

    document.body.append(dialog);
    dialog.showModal();
    if (focusOn) {
        focusOn.focus();
    }
}


/** Offers a downloaded file to the user as if a link to it had been clicked. */
export function saveFile(blob, filename) {
    const url = URL.createObjectURL(blob);
    const link = el('a', { href: url, download: filename });
    document.body.append(link);
    link.click();
    link.remove();
    setTimeout(() => URL.revokeObjectURL(url), 1000);
}