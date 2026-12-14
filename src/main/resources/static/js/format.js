import { el } from './dom.js';

const TYPE_LABELS = { RECEIPT: 'Receipt', SALE: 'Sale', WRITE_OFF: 'Write-off' };
const STATUS_LABELS = { DRAFT: 'Draft', POSTED: 'Posted', CANCELLED: 'Cancelled' };

export const DOCUMENT_TYPES = Object.keys(TYPE_LABELS);
export const DOCUMENT_STATUSES = Object.keys(STATUS_LABELS);

export function typeLabel(type) {
    return TYPE_LABELS[type] ?? type;
}

export function statusLabel(status) {
    return STATUS_LABELS[status] ?? status;
}

/** The server sends local date-times like 2026-12-14T10:05:30; show them as 2026-12-14 10:05. */
export function formatDateTime(value) {
    return value ? value.replace('T', ' ').slice(0, 16) : '—';
}

export function statusBadge(status) {
    return el('span', { class: 'status status-' + status.toLowerCase() }, statusLabel(status));
}