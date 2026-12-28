// Writes the six packs as .bbmodel files next to the scripts.
import fs from'node:fs';import{ORDER,build}from'./packs.mjs';for(const n of ORDER)fs.writeFileSync(new URL(`../pack_${n}.bbmodel`,import.meta.url),JSON.stringify(build(n).bbmodel()));
