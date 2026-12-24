// Three rough body plans for the lady of the cosmos, next to the player and the Ender Dragon's hit box (16 x 8 blocks).
import{Model,sh,strut,at,scene,text,box,save,blit,player}from'./cosmos_lady_lib.mjs';
const flat=(c,g=0)=>(f,w,h,r)=>(x,y)=>[...sh(c,(f=='up'?1.15:f=='down'?.6:1)*(x==0||y==0?1.2:1)),g];
const A=flat([50,36,92]),B=flat([20,14,36]),V=flat([104,72,168]),V2=flat([70,48,128]),W=flat([222,232,255],1),G=flat([196,156,72],.35);
const mk=id=>{const m=new Model(id,2048,2048,3);m.bone('root',null,[0,0,0]);return m};
const bx=(m,p,s,mat,rot,pivot)=>at(m,'root',p,s,mat,{rot,pivot});
const st=(m,a,b,t,mat,dz)=>strut(m,'root',a,b,t,mat,'root',dz);
const ring=(m,c,r,t,mat,n=16)=>{for(let i=0;i<n;i++){const p=j=>[c[0]+r*Math.cos(j/n*2*Math.PI),c[1]+r*Math.sin(j/n*2*Math.PI),c[2]];st(m,p(i),p(i+1),t,mat)}};

// A: the whole figure above a spire. 14 blocks.
export function spireIdea(){const m=mk('a');
 [[34,26,13],[24,28,40],[14,26,67],[6,22,91]].forEach(([w,h,y])=>bx(m,[0,y,0],[w,h,w],B));
 for(const s of[-1,1]){st(m,[s*9,112,-4],[s*34,46,-6],18,V,1);st(m,[s*12,112,8],[s*44,30,12],24,V2,1);
  st(m,[s*14,148,0],[s*30,126,-4],8,A);st(m,[s*30,126,-4],[s*40,s<0?150:122,-20],7,A);st(m,[s*40,s<0?150:122,-20],[s*46,s<0?112:146,-20],2,W);
  st(m,[s*8,172,4],[s*52,126,14],26,V2,1)}
 bx(m,[0,112,0],[22,12,12],B);bx(m,[0,127,0],[16,22,10],A);bx(m,[0,145,0],[28,14,12],A);bx(m,[0,166,-1],[14,18,12],B);bx(m,[0,167,-7.5],[8,2,1],W);
 bx(m,[0,178,0],[34,3,30],G);for(const[x,h]of[[-13,14],[-7,22],[0,38],[6,26],[12,17]])bx(m,[x,179+h/2,0],[5,h,5],B);
 ring(m,[0,166,14],34,2,G);ring(m,[0,166,18],52,2,G,20);return m.pack()}
// B: only upper body and hands, out of a rift in the sky that she leans from. 12 blocks to the top of the crown.
export function riftIdea(){const m=mk('b');
 for(let i=0;i<14;i++){const p=j=>{const a=j/14*2*Math.PI,k=j%2?1.14:.9;return[78*k*Math.cos(a),62,44*k*Math.sin(a)]};st(m,p(i),p(i+1),7,V,7)}
 bx(m,[0,60,0],[96,1,48],B);
 bx(m,[0,86,6],[34,52,20],A,[-18,0,0]);bx(m,[0,124,-4],[52,30,24],A,[-22,0,0]);
 bx(m,[0,152,-20],[24,28,20],B,[16,0,0]);bx(m,[-5,152,-31],[6,3,1],W,[16,0,0],[0,152,-20]);bx(m,[5,152,-31],[6,3,1],W,[16,0,0],[0,152,-20]);
 bx(m,[0,169,-16],[46,4,38],G,[10,0,0]);for(const[x,h]of[[-18,12],[-9,18],[0,24],[9,15],[18,10]])bx(m,[x,171+h/2,-16],[7,h,7],B);
 for(const s of[-1,1]){st(m,[s*30,132,-8],[s*66,104,-18],14,A);st(m,[s*66,104,-18],[s*70,70,-48],12,A);bx(m,[s*70,66,-56],[22,8,20],B);
  for(let i=0;i<4;i++){const x=s*(61+i*6);st(m,[x,68,-64],[x,58,-76],4,B);st(m,[x,58,-76],[x,42,-78],3,B)}
  st(m,[s*24,162,-6],[s*86,120,14],30,V2,1)}
 return m.pack()}
// C: rings and veils, a face in the middle and two hands that hang apart from it. 16 blocks.
export function orreryIdea(){const m=mk('c'),y=150;
 ring(m,[0,y,8],42,3,G,20);ring(m,[0,y,12],66,3,G,24);ring(m,[0,y,16],94,3,G,28);
 bx(m,[0,y,0],[30,40,14],B);bx(m,[-7,y+4,-8],[9,2,1],W);bx(m,[7,y+4,-8],[9,2,1],W);bx(m,[0,y+27,0],[34,4,16],G);
 for(const[x,h]of[[-12,18],[-4,28],[4,22],[12,14]])bx(m,[x,y+29+h/2,0],[6,h,6],B);
 for(let i=0;i<9;i++){const a=(i-4)*.34,x=Math.sin(a)*24;st(m,[x*.7,y-14,6],[x*2.6,26+Math.abs(i-4)*9,4+i%2*6],14,i%2?V:V2,1)}
 for(const s of[-1,1]){bx(m,[s*74,y-44,-18],[18,20,8],A);for(let i=0;i<4;i++)st(m,[s*(67+i*5),y-52,-20],[s*(67+i*5.6),y-76,-24],4,A);
  st(m,[s*74,y-34,-18],[s*62,y+8,-18],3,W);st(m,[s*62,y+8,-18],[s*78,y+36,-18],3,W)}
 return m.pack()}

export function ideasSheet(file){const scale=2.6,W=2200,H=780,base=H-60,o=new Uint8ClampedArray(W*H*4);
 const list=[['PLAYER 1.8',player(),16],['A SPIRE, 14 BLOCKS',spireIdea(),150],['B RIFT, 12 BLOCKS',riftIdea(),200],['C ORRERY, 16 BLOCKS',orreryIdea(),194]];
 let x=40;const items=[],labels=[];for(const[n,m,w]of list){items.push({m,x:x+w/2});labels.push([n,(x+w/2)*scale]);x+=w+14}
 scene(o,W,H,items,{yaw:200,pitch:5,scale,base});
 const dx=Math.round(x*scale);box(o,W,dx,base-Math.round(128*scale),Math.min(W-6,dx+Math.round(256*scale)),base);
 text(o,W,'ENDER DRAGON, HIT BOX',(dx+W)/2,base-200,2,[220,190,240]);text(o,W,'16 x 16 x 8 BLOCKS',(dx+W)/2,base-175,2,[220,190,240]);
 for(const[n,cx]of labels)text(o,W,n,cx,H-38,3);text(o,W,'COSMOS LADY - THREE BODY PLANS',W/2,14,3);save(file,W,H,o)}
