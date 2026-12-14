import { el, labeled } from '../dom.js';
import { openFormDialog, toast } from '../ui.js';

function textOrNull(value) {
    const trimmed = value.trim();
    return trimmed === '' ? null : trimmed;
}

/** Opens the product form. Pass a product to edit it, or omit it to create a new one. */
export function openProductDialog({ api, categories, product, onSaved }) {
    const isEdit = product !== undefined;

    const sku = el('input', { type: 'text', name: 'sku', autocomplete: 'off', value: isEdit ? product.sku : '' });
    const name = el('input', { type: 'text', name: 'name', autocomplete: 'off', value: isEdit ? product.name : '' });
    const category = el('select', { name: 'categoryId' },
        el('option', { value: '' }, 'Choose a category…'),
        categories.map((item) => el('option', { value: item.id }, item.name)));
    if (isEdit) {
        category.value = String(product.categoryId);
    }
    const purchase = el('input', { type: 'number', step: '0.01', name: 'purchasePrice', value: isEdit ? product.purchasePrice : '' });
    const sale = el('input', { type: 'number', step: '0.01', name: 'salePrice', value: isEdit ? product.salePrice : '' });

    openFormDialog({
        title: isEdit ? 'Edit product' : 'New product',
        focusOn: sku,
        content: [
            categories.length === 0
                ? el('p', { class: 'form-error' }, 'There are no categories yet. Ask an administrator to create one first.')
                : null,
            labeled('SKU', sku, 'Latin letters, digits and hyphens'),
            labeled('Name', name),
            labeled('Category', category),
            labeled('Purchase price', purchase),
            labeled('Sale price', sale, 'Must not be lower than the purchase price'),
            isEdit ? el('p', { class: 'hint' }, 'Stock quantity changes only through receipts, sales and write-offs.') : null,
        ],
        onSubmit: async () => {
            const body = {
                sku: sku.value,
                name: name.value,
                categoryId: category.value === '' ? null : Number(category.value),
                purchasePrice: textOrNull(purchase.value),
                salePrice: textOrNull(sale.value),
            };
            if (isEdit) {
                await api.put('/api/products/' + product.id, body);
            } else {
                await api.post('/api/products', body);
            }
            toast(isEdit ? 'Product updated' : 'Product created', 'success');
            onSaved();
        },
    });
}