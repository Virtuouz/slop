// Check the exported curves between keys, including the phases with one foot down.
import {at,sub} from './skeleton_rig.mjs';

export function checkSkeleton(m,star,g,speed){
 const parts=Object.keys(g.points).filter(n=>!n.startsWith('warn_'));
 const limbs=parts.filter(n=>/^(leg_|arm_|forearm_|head|jaw|antler_|charm_|braid)/.test(n));
 const fail=msg=>{throw Error(m.id+' '+msg)};
 const distance=(p,q)=>Math.hypot(...sub(p,q));
 const pose=(n,t)=>m.pose=m.sample(n,t);
 function join(from,to){
  const a=pose(from,m.anims[from].length),b=pose(to,0);
  for(const [n,ch] of Object.entries(a))for(const [key,v]of Object.entries(ch)){
   if(!b[n]?.[key]&&b[n]?.[key]!==0||distance([v].flat(),[b[n][key]].flat())>.012)
    fail(`${from} to ${to} jumps at ${n}.${key}: ${v} to ${b[n]?.[key]}`)
  }
 }
 let slip=0,low=Infinity;
 for(const [name,c] of Object.entries(m.anims)){
  const walk=name=='walk',skull=name.startsWith('unstrung'),spawn=name=='spawn';
  const broken=['collapse','death','rebuild','rebuild_cracked'].includes(name);
  if(c.loop=='loop')join(name,name);
  if(name.startsWith('rebuild'))join('collapse',name);
  else if(!spawn&&!skull&&!walk)join('idle',name);
  if(!skull&&!walk&&name!='collapse'&&name!='death')join(name,'idle');
  const contacts=new Map();
  for(let i=0;i<=Math.round(c.length*120);i++){
   const t=i/120;pose(name,t);
   // The back swims below the surface. The spawn comes from underground.
   // The server's two whole-body dives are applied after animation.
   for(const n of limbs){
    if(spawn||skull&&/^(leg|arm|forearm)/.test(n))continue;
    const y=g.lowest(n)-(star&&!skull?24:0);
    if(!(y>=-.05))fail(`${name} ${t} ${n} below floor: ${y}`);
    low=Math.min(low,y)
   }
   if(name=='death'&&t>=c.length-1){
    for(const n of parts.filter(n=>!/^(arrow|string|soul)/.test(n))){
     const y=g.lowest(n)-(star?24:0);
     if(Math.abs(y)>.6)fail(`airborne remains: ${n} at ${t}, ${y}`)
    }
   }
   if(skull||spawn||broken)continue;
   for(const [side,offset]of [['left',0],['right',.5]]){
    const u=t/c.length-offset;
    if(walk&&u-Math.floor(u)<.4-1e-6)continue;
    const n=star?'forearm_'+side:'leg_'+side+'_foot';
    // A raised claw can reach out. The instant it lands it must be back at its post.
    if(star&&!walk&&name!='idle'&&Math.min(g.lowest(n),g.lowest('arm_'+side))>24.4)continue;
    const M=g.matrix(n);
    for(const [j,p]of g.points[n].entries()){
     const q=at(M,p);
     if(walk)q[2]-=16*speed*t;
     const id=side+j+'/'+(walk?Math.floor(u):0);
     if(!contacts.has(id))contacts.set(id,q);
     const drift=distance(q,contacts.get(id));
     if(!(drift<.21))fail(`${name} ${t} ${n} slides ${drift}`);
     slip=Math.max(slip,drift)
    }
   }
  }
 }
 join('unstrung','unstrung_rest');join('unstrung_rest','unstrung');
 // The heap changes to block displays. Only the crowned skull survives
 // the swap, scaled by the default unstrung_height in the game.
 for(const n of limbs.filter(b=>/^(head|jaw|braid|antler|charm)/.test(b))){
  pose('collapse',1);
  const before=g.matrix(n);
  pose('unstrung',0);
  const after=g.matrix(n);
  for(const p of g.points[n]){
   const a=sub(at(before,p),[0,star?24:0,0]),b=at(after,p).map(x=>x*.29);
   if(distance(a,b)>.02)fail('size change moves '+n+' by '+distance(a,b))
  }
 }
 m.pose=null;
 console.log(m.id,'max plant error',slip.toFixed(3),'lowest limb',low.toFixed(3))
}
