import { el } from './dom.js';
import { toast } from './ui.js';

const SUGGEST_DELAY_MS = 250;
const SUGGESTION_COUNT = 20;
const SEPARATOR = ' — ';
let pickerCount = 0;

/**
 * A text box that suggests products while the user types. The server searches in SQL;
 * the browser only shows the first matches. selected() returns the product whose
 * suggestion was picked, or null.
 */
export function createProductPicker(api) {
    pickerCount += 1;
    const listId = 'product-suggestions-' + pickerCount;
    const known = new Map();
    let timer = null;
    let ticket = 0;

    const options = el('datalist', { id: listId });
    const input = el('input', {
        type: 'text',
        autocomplete: 'off',
        list: listId,
        placeholder: 'Type SKU or name…',
        oninput: onInput,
        onfocus: onFocus,
    });
    const element = el('div', { class: 'picker' }, input, options);

    function label(product) {
        return product.sku + SEPARATOR + product.name;
    }

    async function suggest() {
        const mine = ++ticket;
        try {
            const params = new URLSearchParams({
                sort: 'NAME', dir: 'ASC', page: 1, size: SUGGESTION_COUNT,
            });
            // If a suggestion was edited, search by the part before the separator.
            const text = input.value.split(SEPARATOR)[0].trim();
            if (text !== '') {
                params.set('q', text);
            }
            const page = await api.get('/api/products?' + params);
            if (mine !== ticket) {
                return;
            }
            const nodes = [];
            for (const product of page.items) {
                known.set(label(product), product);
                nodes.push(el('option', { value: label(product) }));
            }
            options.replaceChildren(...nodes);
        } catch (requestError) {
            toast(requestError.message, 'error');
        }
    }

    function onInput() {
        clearTimeout(timer);
        if (known.has(input.value)) {
            return; // a suggestion was just picked: nothing to search for
        }
        timer = setTimeout(suggest, SUGGEST_DELAY_MS);
    }

    function onFocus() {
        if (options.childElementCount === 0) {
            suggest();
        }
    }

    return { element, selected: () => known.get(input.value) ?? null };
}