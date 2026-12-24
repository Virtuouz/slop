// Frame strips of every animation from the side and three-quarter, and the numbers for them.
// node creeper_strips.mjs <directory>
import fs from'node:fs';
import{scene,text,stack,special}from'./creeper_lib.mjs';
import{creeper,settings,TIERS}from'./creeper_tiers.mjs';
import{WALK_SPEEDS}from'./creeper_anims.mjs';
const dir=(process.argv[2]??'out/strips')+'/';fs.mkdirSync(dir,{recursive:true});
const ORDER=['idle','walk','attack','hurt','death','cinder_spit','cinder_dash','lesser_fissure','swell','burnt_out'];
TIERS.forEach((tier,t)=>{const m=creeper(t),set=settings(t),w=1680,H=[200,230,260,300][t],S=[5,5,4.6,3.8][t];
 for(const[view,yaw]of[['side',90],['quarter',215]]){const rows=ORDER.map(k=>{const a=m.anims[k],strike=set.strikes[k],o=new Uint8ClampedArray(w*H*4);
   const times=strike?[0,.35*strike,.65*strike,.92*strike,strike,strike+.15,(strike+a.length)/2,a.length]
    :k=='idle'?[0,...[[2.1,2.16,2.21],[3.2,3.26,3.31],[1.5,1.56,1.84],[3.6,3.7,3.8]][t],a.length*.2,a.length*.45,a.length*.7,a.length*.9].sort((a,b)=>a-b)
    :[0,1,2,3,4,5,6,7].map(i=>a.length*i/(a.loop=='loop'?8:7));
   const items=times.map((time,i)=>{const stages=strike&&time<=strike?set.warnings[k]:k=='swell'?set.warnings.fuse:null,p=time/(strike||a.length);
    const show=[...stages?stages.filter((_,j)=>time>0&&p>=j/stages.length).flat():[],...k=='burnt_out'?set.parts.burnt_out.show:[]];return{m,x:(140+200*i)/S,anim:k,t:time,show}});
   scene(o,w,H,items,{yaw,scale:S,base:H-24});
   times.forEach((time,i)=>text(o,w,time.toFixed(2),140+200*i,H-18,2,strike&&time==strike?[255,170,60]:[235,230,220]));
   text(o,w,k.replaceAll('_',' '),110,8,2);return o});
  stack(dir+`${tier}_${view}.png`,w,rows);}
 // numbers: what a planted foot slides against the walk's speed, how far one hangs over the ground, the lowest point of every pose
 const legs=['front_right','front_left','back_right','back_left'].map(n=>'leg_'+n+'_foot'),walk=m.anims.walk,v=WALK_SPEEDS[t]*16,dt=1/120;
 let slide=0,planted=0,hover=0,clear=0,down=1;
 for(const leg of legs){const at=s=>{m.pose=m.sample('walk',s);const P=m.quads().filter(q=>q.b==leg||q.b==leg+'_fine').flatMap(q=>q.p);return[Math.min(...P.map(p=>p[1])),P]};
  m.pose=null;const rest=m.quads().filter(q=>q.b==leg||q.b==leg+'_fine').flatMap(q=>q.p),ix=rest.flatMap((p,i)=>p[1]<1.2?[i]:[]),z=P=>ix.reduce((n,i)=>n+P[i][2],0)/ix.length;
  for(let s=0;s+dt<walk.length;s+=dt){const[y0,P]=at(s),[y1,Q]=at(s+dt),move=(z(Q)-z(P))/dt;clear=Math.max(clear,y0);
   // planted: on the ground at both ends
   if(y0<.35&&y1<.35){slide+=Math.abs(move-v);planted++;hover=Math.max(hover,y0)}else if(move>0&&y0<1)hover=Math.max(hover,y0);}
  let n=0;for(let s=0;s<walk.length;s+=dt)if(at(s)[0]<.5)n++;down=Math.min(down,n*dt/walk.length);}
 const low=Object.entries(m.anims).map(([k,a])=>{let y=1e9;for(let s=0;s<=a.length;s+=a.length/60){m.pose=m.sample(k,s);y=Math.min(y,...m.quads().filter(q=>!special(q.b)).flatMap(q=>q.p.map(p=>p[1])))}return k+' '+y.toFixed(1)});m.pose=null;
 const boxes=m.bones.flatMap(b=>b.cubes).length,small=m.bones.filter(b=>b.name.endsWith('_fine')).flatMap(b=>b.cubes).length;
 console.log(tier,`speed ${WALK_SPEEDS[t]} slide ${(slide/planted/v*100).toFixed(1)}% least time down ${(down*100).toFixed(0)}% swing clearance ${clear.toFixed(1)} boxes ${boxes} without _fine ${boxes-small}\n lowest: ${low.join(', ')}`);});
