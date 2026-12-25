/** Collects mistakes, so that a build shows all of them at once and not only the first. */
export class Problems {
  list = [];
  add(where, what) {
    this.list.push(`${where}: ${what}`);
  }
  /** Ends the build if there were any. */
  stop() {
    if (this.list.length) throw new WikiError(this.list);
  }
}

export class WikiError extends Error {
  constructor(list) {
    super(`The wiki can't be built. ${list.length === 1 ? 'One thing is' : `${list.length} things are`} missing or wrong:\n\n${list.map(l => `  - ${l}`).join('\n')}\n\nwiki/README.md says how to add texts.`);
    this.problems = list;
  }
}
