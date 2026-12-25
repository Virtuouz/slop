// Reads the text files. wiki/README.md describes what they look like.
import fs from 'node:fs';
import path from 'node:path';

const FIELD = /^([a-z]+): *(.*)$/;

/**
 * @returns {{file: string, head: Object<string, string>, intro: string,
 *   sections: Map<string, {id: string, name: string, text: string, fields: Object<string, string>}>}}
 */
export function parse(source, file, problems) {
  const lines = source.replace(/\r/g, '').split('\n');
  const takeFields = (at, into) => {
    let i = at;
    for (; i < lines.length; i++) {
      const m = FIELD.exec(lines[i]);
      if (!m) break;
      into[m[1]] = m[2].trim();
    }
    return i;
  };
  const text = { file, head: {}, intro: '', sections: new Map() };
  let i = takeFields(0, text.head);
  let section = null;
  const add = line => { if (section) section.text += line + '\n'; else text.intro += line + '\n'; };
  for (; i < lines.length; i++) {
    const m = /^## +([a-z0-9_]+)(?:: *(.+))?$/.exec(lines[i].trimEnd());
    if (!m) {
      if (/^## /.test(lines[i])) problems.add(`${file}, line ${i + 1}`, `a heading looks like "## some_id" or "## some_id: A Name", but this is "${lines[i]}"`);
      else add(lines[i]);
      continue;
    }
    if (text.sections.has(m[1])) problems.add(`${file}, line ${i + 1}`, `"${m[1]}" is there twice`);
    section = { id: m[1], name: (m[2] || '').trim(), text: '', fields: {} };
    text.sections.set(m[1], section);
    i = takeFields(i + 1, section.fields) - 1;
  }
  text.intro = text.intro.trim();
  for (const s of text.sections.values()) s.text = s.text.trim();
  return text;
}

/** All files of a folder, by name without `.md`. */
export function readFolder(root, folder, problems) {
  const dir = path.join(root, folder), found = new Map();
  if (!fs.existsSync(dir)) return found;
  for (const name of fs.readdirSync(dir).sort()) {
    if (folder === '.' && fs.statSync(path.join(dir, name)).isDirectory()) continue;
    if (!name.endsWith('.md')) { problems.add(`wiki/texts/${folder}/${name}`, 'only .md files belong here'); continue; }
    const id = name.slice(0, -3);
    if (!/^[a-z0-9][a-z0-9_-]*$/.test(id)) problems.add(`wiki/texts/${folder}/${name}`, 'use only small letters, digits, - and _ in the name');
    found.set(id, parse(fs.readFileSync(path.join(dir, name), 'utf8'), `wiki/texts/${folder}/${name}`.replace('/./', '/'), problems));
  }
  return found;
}

/** Complains about fields nobody reads, which are usually misspelled. */
export function checkFields(fields, known, where, problems) {
  for (const key of Object.keys(fields)) if (!known.includes(key)) problems.add(where, `there is no field "${key}". Known here: ${known.join(', ') || 'none'}`);
}

/**
 * Compares what a file has with what the project has.
 * @param wanted by ID, what to call it in the message
 */
export function checkSections(text, wanted, problems) {
  for (const [id, what] of wanted) {
    const s = text.sections.get(id);
    if (!s) problems.add(text.file, `the text for ${what} is missing. Add a heading "## ${id}" and one to three sentences`);
    else if (!s.text) problems.add(text.file, `the text under "## ${id}" is empty`);
  }
  for (const id of text.sections.keys()) {
    if (!wanted.has(id)) problems.add(text.file, `"${id}" isn't in the project (any more). Known here: ${[...wanted.keys()].join(', ')}. Correct the ID or remove the text`);
  }
}

export const number = n => String(+(+n).toFixed(2));

/**
 * Puts the project's numbers into a text: `{name}`, or `{name%}` for a share shown as percent.
 * @param lookup gives a number, or undefined
 * @param strict no digits may be typed by hand
 */
export function fill(text, lookup, where, problems, strict = false) {
  // Frater's name is no number.
  if (strict && /\d/.test(text.replace(/\{[^}]*\}/g, '').replace(/Frater 474/g, ''))) {
    problems.add(where, 'a number is typed by hand. Write the setting\'s name in braces instead, such as {damage}, so that it stays true');
  }
  return text.replace(/(?<!\{)\{([a-z0-9_.]+)(%?)\}(?!\})/g, (all, name, percent) => {
    const value = lookup(name);
    if (typeof value !== 'number') { problems.add(where, `there is no number called ${all}`); return all; }
    return percent ? `${number(value * 100)}%` : number(value);
  });
}
