// Text to HTML. Everything that comes from outside goes through escape().

const ENTITIES = { '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' };
export const escape = text => String(text).replace(/[&<>"']/g, c => ENTITIES[c]);
export const unescape = html => Object.entries(ENTITIES).reverse().reduce((text, [c, e]) => text.replaceAll(e, c), html);

/** Bold, code and links of one paragraph. Links may only lead into the wiki or to https pages. */
export function inline(text, link) {
  return escape(text)
    .replace(/`([^`]+)`/g, '<code>$1</code>')
    .replace(/\*\*([^*]+)\*\*/g, '<b>$1</b>')
    .replace(/\[([^\]]+)\]\((\/[^)\s]*|https:\/\/[^)\s]+)\)/g, (_, label, to) => `<a href="${to[0] === '/' ? link(to.slice(1)) : to}">${label}</a>`);
}

/** Paragraphs, `### ` headings, `- ` lists and `| ` tables. */
export function blocks(text, link) {
  return text.trim().split(/\n\s*\n/).filter(Boolean).map(block => {
    const lines = block.split('\n');
    if (lines[0].startsWith('### ')) {
      const rest = lines.slice(1).join('\n');
      return `<h3>${inline(lines[0].slice(4), link)}</h3>${rest ? blocks(rest, link) : ''}`;
    }
    if (lines[0].startsWith('- ')) {
      const items = [];
      for (const l of lines) {
        if (l.startsWith('- ')) items.push(l.slice(2));
        else items[items.length - 1] += ' ' + l.trim();
      }
      return `<ul>${items.map(i => `<li>${inline(i, link)}</li>`).join('')}</ul>`;
    }
    if (lines[0].startsWith('|')) {
      const rows = lines.map(l => l.replace(/^\||\|\s*$/g, '').split('|').map(c => inline(c.trim(), link)));
      return table(rows[0], rows.slice(/^[|\s:-]+$/.test(lines[1] || '') ? 2 : 1));
    }
    return `<p>${inline(lines.join(' '), link)}</p>`;
  }).join('\n');
}

/** The cells are HTML already. */
export const table = (head, rows) =>
  `<div class="tablebox" tabindex="0" role="group" aria-label="Table"><table><thead><tr>${head.map(c => `<th scope="col">${c}</th>`).join('')}</tr></thead><tbody>${rows.map(r => `<tr>${r.map((c, i) => (i ? `<td>${c}</td>` : `<th scope="row">${c}</th>`)).join('')}</tr>`).join('')}</tbody></table></div>`;

/** The text without its marks, for search and link previews. */
export const plain = text => text.replace(/\[([^\]]+)\]\([^)]*\)/g, '$1').replace(/^(### |- )/gm, '').replace(/[`*|]/g, '').replace(/\s+/g, ' ').trim();
