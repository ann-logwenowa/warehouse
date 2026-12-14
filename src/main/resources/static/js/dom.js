/**
 * Creates a DOM element. Text is always added as text nodes, never parsed as HTML,
 * so product names or notes typed by users cannot inject markup (no XSS).
 */
export function el(tag, props = {}, ...children) {
    const node = document.createElement(tag);
    for (const [name, value] of Object.entries(props)) {
        if (value === undefined || value === null || value === false) {
            continue;
        }
        if (name.startsWith('on') && typeof value === 'function') {
            node.addEventListener(name.slice(2), value);
        } else if (name === 'class') {
            node.className = value;
        } else {
            node.setAttribute(name, value === true ? '' : String(value));
        }
    }
    for (const child of children.flat(Infinity)) {
        if (child === undefined || child === null || child === false) {
            continue;
        }
        node.append(child instanceof Node ? child : document.createTextNode(String(child)));
    }
    return node;
}

export function clear(node) {
    node.replaceChildren();
}

/** A label that wraps its control, so no ids are needed to connect them. */
export function labeled(label, control, hint) {
    return el('label', { class: 'field' },
        el('span', { class: 'field-label' }, label),
        control,
        hint ? el('span', { class: 'hint' }, hint) : null);
}

const moneyFormat = new Intl.NumberFormat('en-US', {
    minimumFractionDigits: 2,
    maximumFractionDigits: 2,
});

export function formatMoney(value) {
    return moneyFormat.format(value);
}

const countFormat = new Intl.NumberFormat('en-US');

export function formatCount(value) {
    return countFormat.format(value);
}