import { el } from './dom.js';

/** Shows a modal question; resolves to true only if the user confirms. */
export function confirmDialog(message, confirmLabel = 'Delete') {
    return new Promise((resolve) => {
        const cancel = el('button', { type: 'button', class: 'btn', onclick: () => dialog.close('cancel') }, 'Cancel');
        const confirm = el('button', { type: 'button', class: 'btn btn-danger', onclick: () => dialog.close('confirm') }, confirmLabel);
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