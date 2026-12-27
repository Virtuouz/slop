// Check the exported curves between keys, including the phases with one foot down.
import {Model} from './lib.mjs';
import {at,mul,sub,sum} from './skeleton_rig.mjs';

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
 const clear=armClearance(m,star);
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
   if(!skull&&!broken&&i%3==0)clear(name,t);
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
    if(!star){
     const shin='leg_'+side+'_lower',foot='leg_'+side+'_foot',a=g.pivot(foot);
     if(distance(at(g.matrix(shin),a),at(g.matrix(foot),a))>.01)
      fail(`${name} ${t} ${foot} separated from shin`)
    }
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

// A broadside view can hide a hand inside the muzzle. Test oriented boxes
// on the three axes of each box and the nine possible edge cross products.
const dot=([x,y,z],[a,b,c])=>x*a+y*b+z*c;
const cross=([x,y,z],[a,b,c])=>[y*c-z*b,z*a-x*c,x*b-y*a];
function intersects(a,b){
 const d=sub(b.centre,a.centre);
 if(dot(d,d)>(a.radius+b.radius)**2)return false;
 function apart(axis){
  let reach=0;
  for(const edge of a.edges)reach+=Math.abs(dot(edge,axis));
  for(const edge of b.edges)reach+=Math.abs(dot(edge,axis));
  return Math.abs(dot(axis,d))>=reach
 }
 if(a.edges.some(apart)||b.edges.some(apart))return false;
 for(const u of a.edges)for(const v of b.edges){
  const axis=cross(u,v);
  if(dot(axis,axis)>1e-12&&apart(axis))return false
 }
 return true
}

function armClearance(m,star){
 const shape=Object.create(Model.prototype),boxes=[];
 for(const b of m.bones){
  if(!/^(arm_|forearm_|head$|jaw$|neck_mass$|torso_mass$|body_mass$|spine_)/.test(b.name))continue;
  for(const cube of b.cubes){
   shape.bones=[{...b,parent:null,rotation:[0,0,0],cubes:[cube]}];
   const faces=shape.quads();
   if(faces.length!=6)continue;
   const p=faces[0].p[0],centre=mul(sum(p,faces[3].p[2]),.5);
   const ends=[faces[0].p[1],faces[0].p[3],faces[1].p[0]].map(q=>sum(centre,mul(sub(q,p),.5)));
   boxes.push({b,cube,centre,ends})
  }
 }
 return (name,t)=>{
  const hands=[],body=[];
  for(const box of boxes){
   const {b,cube}=box,M=m.matrix(b),centre=at(M,box.centre);
   const edges=box.ends.map(p=>sub(at(M,p),centre));
   const radius=Math.sqrt(edges.reduce((n,e)=>n+dot(e,e),0));
   (b.name.includes('arm_')?hands:body).push({bone:b.name,part:cube.name,centre,edges,radius})
  }
  for(const a of hands)for(const b of body){
   // The King's shoulders grow out of the ribs and his bow hand grips his spine.
   if(!star&&(b.bone=='torso_mass'||b.bone=='body_mass')&&a.bone!='forearm_right')continue;
   if(intersects(a,b))throw Error(`${m.id} ${name} ${t} ${a.bone} ${a.part} inside ${b.bone} ${b.part}`)
  }
 }
}
