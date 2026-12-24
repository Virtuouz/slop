// Draft pictures: all six creeper looks and a player at true size, and frames of idle and walk.
import{png}from'./lib.mjs';import fs from'node:fs';
import{scene,text,stack,player,vanilla}from'./creeper_lib.mjs';
import{creeper,settings,TIERS}from'./creeper_tiers.mjs';
import{behemoth,worldEnder}from'./creeper_bosses.mjs';
const tiers=TIERS.map((_,t)=>creeper(t));
const row=[[player(),'PLAYER',20],[vanilla(),'VANILLA',20],[tiers[0],'LEATHER',24],[tiers[1],'GOLD',28],[tiers[2],'IRON',34],[tiers[3],'DIAMOND',46],[behemoth(),'BEHEMOTH',84],[worldEnder(),'WORLD-ENDER',120]];
const W=1800,S=4.5,dir='../drafts/creeper/';
const panel=(title,view,H=520)=>{
 // room for each is its width in this view, so nothing overlaps
 const span=row.map(([m])=>{const a=(view.yaw)*Math.PI/180,xs=m.quads().flatMap(q=>q.p.map(p=>Math.cos(a)*p[0]+Math.sin(a)*p[2]));return[Math.min(...xs),Math.max(...xs)]});
 const need=span.reduce((n,s,i)=>n+Math.max(s[1]-s[0],row[i][1].length*9/S),0),scale=Math.min(S,(W-20)/(need+8*(row.length+1))),gap=(W/scale-need)/(row.length+1);
 let x=gap;const items=row.map(([m,name],i)=>{const wide=Math.max(span[i][1]-span[i][0],name.length*9/S),ox=x+wide/2-(span[i][0]+span[i][1])/2;const c=x+wide/2;x+=wide+gap;return{m,x:ox,name,c:c*scale}});
 const o=new Uint8ClampedArray(W*H*4);scene(o,W,H,items,{...view,scale,base:H-44});
 for(const i of items)text(o,W,i.name,i.c,H-30,2);text(o,W,title,110,12,3);return{o,scale}};
const views={front:{yaw:180},side:{yaw:90},back:{yaw:0},three:{yaw:215,pitch:8},night:{yaw:215,pitch:8,dark:1,bg:[16,18,28],floor:[10,11,14]}};
const h=m=>m.bounds()[1][1];
const tall=Math.max(...row.map(([m])=>h(m)));
const all=Object.entries(views).map(([k,v])=>{const{o,scale}=panel(k.toUpperCase()+(k=='three'?' QUARTER':''),v,Math.ceil(tall*S)+90);return[k,o]});
stack(dir+'contact_sheet.png',W,all.filter(([k])=>k!='night').map(a=>a[1]));
stack(dir+'contact_sheet_night.png',W,all.filter(([k])=>k=='night'||k=='three').map(a=>a[1]));
// the four tiers large, and their outlines alone
{const w=1600,cells=(dark,view,H,S)=>{const o=new Uint8ClampedArray(w*H*4);scene(o,w,H,tiers.map((m,i)=>({m,x:(200+400*i)/S})),{...view,scale:S,base:H-30});tiers.forEach((m,i)=>text(o,w,TIERS[i].toUpperCase(),200+400*i,H-20,2));return o};
 stack(dir+'tiers_close.png',w,[cells(0,views.front,420,8),cells(0,views.three,420,8),cells(0,views.side,420,8),cells(0,views.back,420,8),cells(1,views.night,420,8)]);
 const black=o=>{for(let i=0;i<o.length;i+=4){const bg=Math.abs(o[i]-200)<3&&Math.abs(o[i+1]-200)<3;if(!bg){o[i]=o[i+1]=o[i+2]=18}}return o};
 const sil={bg:[200,200,200],floor:[200,200,200]};
 const o=cells(0,{yaw:180,...sil},300,6),p=cells(0,{yaw:90,...sil},300,6);stack(dir+'tiers_outline.png',w,[black(o),black(p)]);}
// every animation frame by frame, one sheet per tier, with the warnings on as the game would show them
const ORDER=['idle','walk','attack','hurt','death','cinder_spit','cinder_dash','lesser_fissure','swell','burnt_out'];
tiers.forEach((m,t)=>{const w=1680,H=[200,230,260,300][t],S=[5,5,4.6,3.8][t],set=settings(t);
 const rows=ORDER.map(k=>{const a=m.anims[k],strike=set.strikes[k],o=new Uint8ClampedArray(w*H*4);
  const times=strike?[0,.35*strike,.65*strike,.92*strike,strike,strike+.15,(strike+a.length)/2,a.length]:[0,1,2,3,4,5,6,7].map(i=>a.length*i/(a.loop=='loop'?8:7));
  const items=times.map((time,i)=>{const stages=strike&&time<=strike?set.warnings[k]:k=='swell'?set.warnings.fuse:null,p=time/(strike||a.length);
   const show=stages?stages.filter((_,j)=>time>0&&p>=j/stages.length).flat():[];return{m,x:(140+200*i)/S,anim:k,t:time,show}});
  scene(o,w,H,items,{yaw:['idle','swell','hurt'].includes(k)?200:125,scale:S,base:H-24});
  times.forEach((time,i)=>text(o,w,time.toFixed(2),140+200*i,H-18,2,strike&&time==strike?[255,170,60]:[235,230,220]));
  text(o,w,k.replaceAll('_',' '),110,8,2);return o});
 stack(dir+`frames_${TIERS[t]}.png`,w,rows)});
// the signs: at rest, charged, the fuse at a third, two thirds and full, and after the first blast
{const w=1400,S=4,cols=['REST','CHARGED','FUSE 0.3','FUSE 0.7','FUSE 1.0','AFTER BLAST','BURNT OUT'];
 const panel=(dark)=>tiers.map((m,t)=>{const H=[140,160,185,230][t],o=new Uint8ClampedArray(w*H*4),set=settings(t),stages=set.warnings.fuse;
  const fuse=p=>({anim:'swell',t:p*1.5,show:stages.filter((_,j)=>p>=j/stages.length).flat()});
  const states=[{},{show:set.parts.charged.show},fuse(.3),fuse(.7),fuse(1),{show:['core_cracked']},{show:['core_cracked'],anim:'burnt_out',t:.4}];
  scene(o,w,H,states.map((s,i)=>({m,x:(100+200*i)/S,...s})),{yaw:200,scale:S,base:H-20,...(dark?{dark:1,bg:[16,18,28],floor:[10,11,14]}:{})});
  cols.forEach((c,i)=>text(o,w,c,100+200*i,H-14,2));return o});
 stack(dir+'signs.png',w,[...panel(false),...panel(true)]);}
