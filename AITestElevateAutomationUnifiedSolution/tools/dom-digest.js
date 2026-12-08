#!/usr/bin/env node
/**
 * tools/dom-digest.js
 *
 * Produces the browser-side function used to capture a locator digest of
 * the current page. The digest is what `tools/resolve-locators.js` reads
 * offline, so no locator guessing ever happens against a live site.
 *
 * Usage (Playwright MCP):
 *
 *   node tools/dom-digest.js            # prints the function to evaluate
 *
 * The agent passes the printed function to the MCP tool
 * `browser_evaluate` and saves the JSON result to:
 *
 *   src/test/playwright/locators/snapshots/<NN>-<step>.json
 *
 * Every candidate carries the information needed by the locator
 * priority chain: data-testid -> role+name -> label -> CSS.
 * XPath is deliberately never produced.
 */

const DIGEST_FUNCTION = `() => {

    const MAX_TEXT = 120;

    const clean = (value) =>
        (value || '')
            .replace(/\\s+/g, ' ')
            .trim()
            .slice(0, MAX_TEXT);

    /* Implicit ARIA role for the elements this framework drives. */
    const roleOf = (el) => {

        const explicit = el.getAttribute('role');
        if (explicit) return explicit.toLowerCase();

        const tag = el.tagName.toLowerCase();
        const type = (el.getAttribute('type') || '').toLowerCase();

        if (tag === 'button') return 'button';
        if (tag === 'a' && el.hasAttribute('href')) return 'link';
        if (tag === 'select') return 'combobox';
        if (tag === 'textarea') return 'textbox';
        if (/^h[1-6]$/.test(tag)) return 'heading';

        if (tag === 'input') {
            if (type === 'search') return 'searchbox';
            if (type === 'checkbox') return 'checkbox';
            if (type === 'radio') return 'radio';
            if (['button', 'submit', 'reset'].includes(type)) return 'button';
            return 'textbox';
        }

        return '';
    };

    /* Accessible name, following the order Playwright's getByRole uses. */
    const accessibleName = (el) => {

        const labelledBy = el.getAttribute('aria-labelledby');
        if (labelledBy) {
            const parts = labelledBy
                .split(/\\s+/)
                .map((id) => document.getElementById(id))
                .filter(Boolean)
                .map((node) => node.textContent);
            if (parts.length) return clean(parts.join(' '));
        }

        const ariaLabel = el.getAttribute('aria-label');
        if (ariaLabel) return clean(ariaLabel);

        if (el.id) {
            const label = document.querySelector('label[for="' + CSS.escape(el.id) + '"]');
            if (label && label.textContent) return clean(label.textContent);
        }

        const wrapping = el.closest('label');
        if (wrapping && wrapping.textContent) return clean(wrapping.textContent);

        const title = el.getAttribute('title');
        if (title) return clean(title);

        const value = el.getAttribute('value');
        if (el.tagName.toLowerCase() === 'input' && value) return clean(value);

        return clean(el.textContent);
    };

    const isVisible = (el) => {
        const rect = el.getBoundingClientRect();
        if (rect.width === 0 || rect.height === 0) return false;
        const style = window.getComputedStyle(el);
        return style.visibility !== 'hidden' && style.display !== 'none';
    };

    /* Short, stable CSS path used only as the last resort. */
    const cssPath = (el) => {

        if (el.id) return '#' + CSS.escape(el.id);

        const parts = [];
        let node = el;
        let depth = 0;

        while (node && node.nodeType === 1 && depth < 4) {

            let part = node.tagName.toLowerCase();

            if (node.id) {
                parts.unshift('#' + CSS.escape(node.id));
                break;
            }

            const parent = node.parentElement;

            if (parent) {
                const sameTag = Array.from(parent.children)
                    .filter((child) => child.tagName === node.tagName);
                if (sameTag.length > 1) {
                    part += ':nth-of-type(' + (sameTag.indexOf(node) + 1) + ')';
                }
            }

            parts.unshift(part);
            node = node.parentElement;
            depth++;
        }

        return parts.join(' > ');
    };

    const SELECTOR = [
        'button',
        'a[href]',
        'input',
        'select',
        'textarea',
        'h1', 'h2', 'h3', 'h4', 'h5', 'h6',
        '[role]',
        '[data-testid]',
        '[data-test]',
        '[data-cy]',
    ].join(',');

    const candidates = Array.from(document.querySelectorAll(SELECTOR))
        .filter(isVisible)
        .map((el) => ({
            tag: el.tagName.toLowerCase(),
            type: (el.getAttribute('type') || '').toLowerCase(),
            role: roleOf(el),
            name: accessibleName(el),
            testId:
                el.getAttribute('data-testid') ||
                el.getAttribute('data-test') ||
                el.getAttribute('data-cy') ||
                '',
            label: (() => {
                if (!el.id) return '';
                const label = document.querySelector('label[for="' + CSS.escape(el.id) + '"]');
                return label ? clean(label.textContent) : '';
            })(),
            placeholder: clean(el.getAttribute('placeholder')),
            id: el.id || '',
            nameAttr: el.getAttribute('name') || '',
            css: cssPath(el),
        }))
        .filter((c) => c.name || c.testId || c.placeholder || c.label);

    return {
        url: location.href,
        title: document.title,
        capturedAt: new Date().toISOString(),
        candidates,
    };
}`;

if (require.main === module) {
    console.log(DIGEST_FUNCTION);
}

module.exports = { DIGEST_FUNCTION };

