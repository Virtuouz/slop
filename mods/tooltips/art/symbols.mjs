// Run with node mods/tooltips/art/symbols.mjs
import fs from 'node:fs';
import { Picture } from './pix.mjs';

const dir = new URL('../src/main/resources/assets/slop_tooltips/textures/symbol/', import.meta.url);
fs.mkdirSync(dir, {recursive:true});
function symbol(id, m, d, rows) {
    const image = new Picture(9,9);
    image.stamp(0,0,rows,{h:'#f7e6c8', m, d});
    fs.writeFileSync(new URL(id+'.png',dir),image.png());
}

symbol('effect', '#dc9960', '#8e5140', [
    '.....m...',
    '....hm...',
    '...hmd.m.',
    '.m.hmd.mm',
    '.mhmdd.dm',
    '.hmd.h.dm',
    '.mm.hh.md',
    '..mdmmd..',
    '...ddd...'
]);
symbol('gem', '#7fc6be', '#446874', [
    '.........',
    '..hhmmm..',
    '.hm.h.dm.',
    'hmmmmmmdm',
    '.m.h.d.d.',
    '..mh.dd..',
    '...hmd...',
    '....d....',
    '.........'
]);
symbol('enchantment', '#bca1dc', '#745892', [
    '....h....',
    '....m..m.',
    '..m.hm...',
    '...h.dm..',
    'hmh...mdm',
    '..mh.dm..',
    '.m..md...',
    '....m....',
    '....d....'
]);
symbol('ability', '#eaca84', '#a57044', [
    '.....hhm.',
    '....hmm..',
    '...hmm...',
    '..hmm....',
    '.hmmmmmd.',
    '....mmd..',
    '...mmd...',
    '..md.....',
    '.d.......'
]);
symbol('set', '#b6c5d1', '#606d88', [
    '.hh...hm.',
    'hmmh.hmmm',
    'mm.dmd.mm',
    '..m...d..',
    '..h.m.d..',
    '..h.m.d..',
    '..h...d..',
    '..mmmmd..',
    '.........'
]);
symbol('trim', '#ceae7c', '#88604d', [
    '.........',
    'hmm...mmm',
    'm..m.m..d',
    'm.m.h.m.d',
    '.m.h.d.d.',
    '..m.d.m..',
    '...m.d...',
    '....d....',
    '.........'
]);
