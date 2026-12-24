// Writes a boss of the evoker's as the game reads it (see "Putting in a boss pair" in ../TIERS.md).
import fs from'node:fs';import{png}from'./lib.mjs';
const put=(f,data)=>{fs.mkdirSync(f.slice(0,f.lastIndexOf('/')),{recursive:true});fs.writeFileSync(f,data)};
/** In the game a glow pixel has no strength (see glowing in evoker_lib.mjs). What should glow only faintly, such as
 * the light on an upper edge, therefore glows fully in a darker color, and the faintest traces not at all. */
function night(m){const g=m.glow;for(let i=0;i<g.length;i+=4){const a=g[i+3]/255;if(a<.3){g.fill(0,i,i+4);continue}
 if(a<.75)for(let k=0;k<3;k++)g[i+k]*=.55;g[i+3]=255}}
export function writeBoss(m,settings){night(m);
 const names=new Set(m.bones.map(b=>b.name));
 for(const[k,A]of Object.entries(m.anims))for(const[b,ch]of Object.entries(A.keys)){
  if(!names.has(b)||b=='look')throw Error(`${m.id} ${k}: ${b}`);
  for(const ks of Object.values(ch))ks.forEach((x,i)=>{if(i&&x[0]<=ks[i-1][0]||x[0]>A.length+1e-6)throw Error(`${m.id} ${k} ${b} ${x[0]}`)})}
 for(const b of Object.values(settings.warnings).flat(2))if(!names.has(b))throw Error(`${m.id}: no bone ${b}`);
 for(const k of Object.keys(settings.strikes))if(!m.anims[k])throw Error(`${m.id}: no animation ${k}`);
 const a='out/assets',at=(kind,end)=>`${a}/${kind}/evoker/${m.id}${end}`;
 put(at('looks','.json'),JSON.stringify(settings,null,2)+'\n');put(at('geo/look','.geo.json'),JSON.stringify(m.geo())+'\n');
 put(at('animations/look','.animation.json'),JSON.stringify(m.gecko())+'\n');
 put(at('textures/entity/look','.png'),png(m.tw,m.th,m.tex));put(at('textures/entity/look','_glowmask.png'),png(m.tw,m.th,m.glow));
 put(`out/looks/evoker/${m.id}.bbmodel`,JSON.stringify(m.bbmodel()));
 console.log(m.id,'bounds',JSON.stringify(m.bounds()),'cubes',m.bones.flatMap(b=>b.cubes).length,'bones',m.bones.length,'tex',m.tw,m.th)}
