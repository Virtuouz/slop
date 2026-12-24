// Sheets of the Lady of the Nether: the three rough ideas, then the chosen model. node nether_lady_sheet.mjs <dir>
import{Model,sh}from'./kit.mjs';
import{scene,text,stack,player,strut}from'./nether_lady_lib.mjs';
import{build}from'./nether_lady.mjs';
const dir=process.argv[2]+'/';
// player at 1.8 blocks (28.8 units)
const P=(()=>{const p=player(),k=28.8/p.bounds()[1][1];for(const b of p.bones)for(const c of b.cubes){c.from=c.from.map(v=>v*k);c.size=c.size.map(v=>Math.max(1,Math.round(v*k)));c.pivot=c.pivot.map(v=>v*k)}return p.pack()})();
// ---- rough ideas: flat colours only
const flat=c=>(f)=>()=>[...sh(c,f=='up'?1.15:1),c[0]>150&&c[1]<80?1:0];
const BK=flat([66,58,78]),BK2=flat([100,88,116]),BN=flat([196,184,154]),SV=flat([168,166,178]),RD=flat([222,44,66]),WT=flat([34,30,48]),PL=flat([176,170,178]);
function rough(id,draw){const m=new Model(id,512,512,5);m.bone('root',null,[0,0,0]);const c=(x,y,z,w,h,d,mat,rot)=>([w,h,d]=[w,h,d].map(v=>Math.max(1,Math.round(v))),m.cube('root',[x-w/2,y-h/2,z-d/2],[w,h,d],mat,{rot}));const l=(a,b,t,mat)=>strut(m,'root',a,b,t,mat);draw(c,l,m);return m.pack()}
const hand=(c,l,x,z,h)=>{l([x,0,z],[x,h,z],3,PL);for(const k of[-1,0,1])l([x+k,h,z],[x+k*4,h+7,z-2],1,PL)};
const fan=(l,y,list,z=4)=>{for(const[a,n,mat]of list)for(const s of[-1,1]){const q=a*s*Math.PI/180;l([Math.sin(q)*6,y+Math.cos(q)*6,z],[Math.sin(q)*n,y+Math.cos(q)*n,z],2,mat||BK2)}};
const skirt=(c,top,w)=>{for(let i=0;i<6;i++){const k=i/5;c(0,top-(top-5)*k-5,2,w+k*44,12,12+k*34,i%2?BK:BK2)}};
/** A: she stands upright in blessing; the crown is a black sun's rays; the pool is a ring of reaching hands. */
const benediction=()=>rough('a',(c,l)=>{c(0,.5,0,92,1,88,WT);skirt(c,55,14);c(0,60,2,18,14,10,BK);c(0,30,-18,9,32,2,RD,[20,0,0]);
 for(const s of[-1,1]){l([s*10,64,2],[s*44,58,-4],4,BK);c(s*30,50,0,14,18,1,BK2);for(const k of[-6,0,6])l([s*45,59,-4],[s*55,59+k,-5],1,PL)}
 c(0,80,0,10,14,8,BK);c(0,80,-4.4,7,11,1,RD);fan(l,86,[[14,28,BK2],[30,22],[46,36],[62,23],[78,38],[96,26],[114,32]]);c(0,93,9,28,28,1,BK);c(0,93,9,28,28,1,BK,[0,0,45]);
 for(const s of[-1,1]){l([s*5,90,2],[s*19,100,0],4,BN);l([s*19,100,0],[s*11,116,-2],2,BN);c(s*33,76,2,3,5,3,RD);l([s*33,79,2],[s*33,94,2],1,SV)}
 for(const[x,z,h]of[[-18,-34,12],[2,-39,9],[20,-32,14],[-37,-18,10],[37,-16,11],[-10,-28,7]])hand(c,l,x,z,h)});
/** B: bowed deep, both arms lifting the eclipse; the crown sweeps back like a comb; the pool rises up her back. */
const elevation=()=>rough('b',(c,l)=>{c(0,.5,0,70,1,96,WT);skirt(c,34,14);
 l([0,26,8],[0,52,-2],14,BK);l([0,50,-2],[0,62,-20],11,BK);c(0,62,-24,9,12,8,BK,[28,0,0]);c(0,60,-29,7,9,1,RD,[28,0,0]);
 for(const s of[-1,1]){l([s*8,56,-9],[s*22,76,-20],4,BK);l([s*22,76,-20],[s*9,100,-24],3,BK);for(const k of[-4,0,4])l([s*9,100,-24],[s*4+k,109,-25],1,PL)}
 c(0,110,-24,20,20,2,BK);c(0,110,-24,20,20,2,BK,[0,0,45]);for(let i=0;i<8;i++){const a=i*Math.PI/4;c(Math.sin(a)*14,110+Math.cos(a)*14,-24,11,1,1,RD,[0,0,-i*45])}
 for(let i=0;i<9;i++){const a=-70+i*17.5;l([a*.08,64,-20],[a*.55,92-Math.abs(a)*.25,10+(i%2)*10],2,i%2?BK2:BN)}
 for(let i=0;i<7;i++){const x=-18+i*6;c(x,8+i%3*3,34+(i%2)*4,6,16+i%3*8,10,BK2);l([x,14+i%3*5,32],[x*.6,30+(i%3)*9,16],2,PL)}
 for(const[x,z,h]of[[-30,-26,9],[28,-30,12],[-12,-40,7],[14,-42,9]])hand(c,l,x,z,h)});
/** C: she is the cathedral: her crown grows into pointed arches that root in the pool; the faithful sit in two rows. */
const nave=()=>rough('c',(c,l)=>{c(0,.5,-10,76,1,108,WT);skirt(c,62,12);c(0,68,2,16,14,9,BK);c(0,36,-17,8,38,2,RD,[16,0,0]);c(0,86,0,9,13,8,BK);c(0,86,-4.4,6,10,1,RD);
 for(const s of[-1,1]){for(const[z,w,top,mat]of[[10,46,122,BK2],[-4,30,108,BN]]){l([s*w,0,z],[s*w,62,z],4,mat);l([s*w,62,z],[s*w*.66,95,z],3,mat);l([s*w*.66,95,z],[0,top,z],3,mat)}
  l([s*8,70,2],[s*24,64,-6],4,BK);l([s*24,64,-6],[s*38,74,-10],3,BK);for(const k of[-4,0,4])l([s*38,74,-10],[s*46,78+k,-11],1,PL);
  for(const[x,y]of[[14,100],[30,82],[38,56]]){l([s*x,y+10,6],[s*x,y,6],1,SV);c(s*x,y-2,6,3,5,3,RD)}
  for(let i=0;i<3;i++){c(s*30,3,-24-i*15,12,6,7,BK);c(s*30,10,-24-i*15,7,8,7,PL)}
  for(const[z,h]of[[-30,13],[-46,9]])hand(c,l,s*12,z,h)}
 for(const a of[0,25,50,75])for(const s of[-1,1]){const q=a*s*Math.PI/180;l([Math.sin(q)*5,92+Math.cos(q)*5,3],[Math.sin(q)*24,92+Math.cos(q)*24,3],2,BK)}});

const L=build();
const night={dark:1,bg:[16,14,22],floor:[9,8,12]},day={bg:[92,96,108],floor:[62,62,68]};
const span=(m,yaw,pitch)=>{const a=yaw*Math.PI/180,xs=m.quads().flatMap(q=>q.p.map(p=>Math.cos(a)*p[0]+Math.sin(a)*p[2]));return[Math.min(...xs),Math.max(...xs)]};
function panel(items,{W,H,yaw,pitch=6,scale,label,anim,t,base=H-70,o=day}){const b=new Uint8ClampedArray(W*H*4),gap=8,at=items.map(([m,name])=>{if(anim&&m.anims?.[anim])m.pose=m.sample(anim,t);const s=span(m,yaw);m.pose=null;return{m,name,s,anim:anim&&m.anims?.[anim]?anim:null,t}});
 let x=(W/scale-at.reduce((k,i)=>k+i.s[1]-i.s[0]+gap,-gap))/2;for(const i of at){i.x=x-i.s[0];i.c=(x+(i.s[1]-i.s[0])/2)*scale;x+=i.s[1]-i.s[0]+gap}
 scene(b,W,H,at,{yaw,pitch,scale,base,...o});for(const i of at)if(i.name)text(b,W,i.name,i.c,H-24,2);if(label)text(b,W,label,label.length*6+20,10,3);return b}
const side=list=>{const H=list[0].b.length/4/list[0].w,W=list.reduce((n,p)=>n+p.w,0),o=new Uint8ClampedArray(W*H*4);let x=0;for(const{b,w}of list){for(let y=0;y<H;y++)o.set(b.subarray(y*w*4,(y+1)*w*4),(y*W+x)*4);x+=w}return o};
const pn=(items,o)=>({w:o.W,b:panel(items,o)});
// three ideas
{const all=[[P,'PLAYER'],[benediction(),'A BENEDICTION - CHOSEN'],[elevation(),'B ELEVATION'],[nave(),'C NAVE']];
 stack(dir+'nether_lady_ideas.png',1900,[[210,10,'THREE QUARTER'],[180,6,'FRONT'],[270,4,'SIDE']].map(([yaw,pitch,label])=>panel(all,{W:1900,H:600,yaw,pitch,label,scale:3.6,base:520})));}
const both=[[P,'PLAYER'],[L,'']];
// the chosen one
{const o={H:800,scale:5,base:700};
 stack(dir+'nether_lady.png',1800,[side([pn(both,{...o,W:900,yaw:215,pitch:12,label:'THREE QUARTER'}),pn(both,{...o,W:900,yaw:180,pitch:6,label:'FRONT'})]),
  side([pn(both,{...o,W:900,yaw:270,pitch:5,label:'SIDE'}),pn(both,{...o,W:900,yaw:0,pitch:10,label:'BACK'})])]);}
// head and upper body
{const o={W:900,H:760,scale:11.5,base:1270};
 stack(dir+'nether_lady_close.png',1800,[side([pn([[L,'']],{...o,yaw:180,pitch:0,label:'FRONT'}),pn([[L,'']],{...o,yaw:215,pitch:4,label:'THREE QUARTER'})])]);}
// head and shoulders, large. The camera is centred on her head, not on the whole figure.
{const bone=L.bones.find(b=>b.name=='head'),M=L.matrix(bone),c=[0,1,2].map(i=>M[i*4]+M[i*4+1]*90+M[i*4+2]*0+M[i*4+3]);
 // the side view leaves out what hangs between the camera and her profile
 const bare=Object.assign(Object.create(Object.getPrototypeOf(L)),L,{bones:L.bones.map(b=>/^(lamp_|crown|eclipse|hair_|veil|arm_|sleeve_|forearm_|hand_)/.test(b.name)?{...b,cubes:[]}:b)});
 const cell=(yaw,label,L2=L)=>{const W=640,H=720,S=21,b=new Uint8ClampedArray(W*H*4),a=yaw*Math.PI/180;scene(b,W,H,[{m:L2,x:W/2/S-(Math.cos(a)*c[0]+Math.sin(a)*c[2])}],{yaw,pitch:0,scale:S,base:H*.47+c[1]*S,...day});text(b,W,label,label.length*6+20,10,3);return{w:W,b}};
 stack(dir+'nether_lady_face.png',1920,[side([cell(180,'FRONT'),cell(215,'THREE QUARTER'),cell(270,'SIDE - LOOSE PARTS HIDDEN',bare)])]);}
// her two states: shutters open and shut
{const o={W:900,H:800,scale:5,base:700},h={W:900,H:600,scale:11,base:1180,pitch:2};
 stack(dir+'nether_lady_shutters.png',1800,[side([pn(both,{...o,yaw:195,pitch:8,label:'OPEN'}),pn(both,{...o,yaw:195,pitch:8,label:'VEILED',anim:'shut',t:0})]),
  side([pn([[L,'']],{...h,yaw:180,label:'OPEN'}),pn([[L,'']],{...h,yaw:180,label:'VEILED',anim:'shut',t:0})])]);}
{const o={H:800,scale:5,base:700,o:night};
 stack(dir+'nether_lady_night.png',1800,[side([pn(both,{...o,W:900,yaw:180,pitch:6,label:'NIGHT FRONT'}),pn(both,{...o,W:900,yaw:215,pitch:12,label:'NIGHT THREE QUARTER'})])]);}
// four moments of the idle
stack(dir+'nether_lady_idle.png',1800,[side([0,1,2,3].map(i=>pn([[L,'']],{W:450,H:480,scale:3,base:430,yaw:200,pitch:10,anim:'idle',t:i*2,label:'IDLE '+(i+1)})))]);
