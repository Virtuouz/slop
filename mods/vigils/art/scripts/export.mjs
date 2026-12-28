// node export.mjs. Writes the approved keeper (keepers.mjs, "hands") to where the game reads it, and its .bbmodel.
// The light on the stone is worked out here: how open each corner is, and how much of the fire it sees.
import fs from'node:fs';import{png,chain,app,rot,tr,cl,sm,rng,noise}from'./kit.mjs';import{KEEPERS,ASH,SCALE,between}from'./keepers.mjs';
const HERE=new URL('..',import.meta.url).pathname,RES=HERE+'../src/main/resources/assets/slop_vigils/';
const m=KEEPERS.hands(),BONES=[...m.bones.keys()],about=(p,r)=>chain(tr(...p),rot(r),tr(...p.map(v=>-v)));
const FACES={north:[[1,1,0],[0,1,0],[1,0,0]],east:[[1,1,1],[1,1,0],[1,0,1]],west:[[0,1,0],[0,1,1],[0,0,0]],south:[[0,1,1],[1,1,1],[0,0,1]],up:[[1,1,1],[0,1,1],[1,1,0]],down:[[1,0,1],[0,0,1],[1,0,0]]};
const RECT={north:(w,h,d)=>[d,d,w,h],east:(w,h,d)=>[0,d,d,h],west:(w,h,d)=>[d+w,d,d,h],south:(w,h,d)=>[2*d+w,d,w,h],up:(w,h,d)=>[d,0,w,d],down:(w,h,d)=>[d+w,0,w,d]};
const sub=(a,b)=>a.map((v,i)=>v-b[i]),add=(a,b,k=1)=>a.map((v,i)=>v+b[i]*k),dot=(a,b)=>a[0]*b[0]+a[1]*b[1]+a[2]*b[2],cross=(a,b)=>[a[1]*b[2]-a[2]*b[1],a[2]*b[0]-a[0]*b[2],a[0]*b[1]-a[1]*b[0]],unit=a=>{const l=Math.hypot(...a)||1;return a.map(v=>v/l)};
const turn=(M,v)=>sub(app(M,v),app(M,[0,0,0]));
// ---- the embers get a small picture of their own, as they never stand still
const EW=64,EH=32;{let x=0,y=0,row=0;for(const c of m.bones.get('ash').cubes.toSorted((a,b)=>b.size[1]+b.size[2]-a.size[1]-a.size[2])){const w=2*(c.size[0]+c.size[2]),h=c.size[1]+c.size[2];if(x+w>EW){x=0;y+=row;row=0}c.ember=[x,y];x+=w;row=Math.max(row,h)}if(y+row>EH)throw Error('embers need '+(y+row))}
const ember=new Uint8ClampedArray(EW*EH*4);
// ---- quads at rest
const quads=[];for(const[bi,b]of[...m.bones.values()].entries())for(const c of b.cubes){const C=about(c.pivot,c.rotation),mid=app(C,c.from.map((v,i)=>v+c.size[i]/2));
 for(const f in FACES){const[rx,ry,w,h]=RECT[f](...c.size);if(!w||!h)continue;const at=q=>app(C,q.map((t,i)=>c.from[i]+t*c.size[i]+(t*2-1)*c.inflate)),[o,p,q]=FACES[f].map(at),a=sub(p,o),d=sub(q,o);
  let pts=[o,add(o,d),add(add(o,d),a),p];const u0=c.uv[0]+rx,v0=c.uv[1]+ry;let uv=[[u0,v0],[u0,v0+h],[u0+w,v0+h],[u0+w,v0]];const n=unit(cross(sub(pts[1],pts[0]),sub(pts[2],pts[0])));
  if(dot(n,sub(app(C,FACES[f].reduce((s,q)=>s,[0,0,0]).map((_,i)=>c.from[i]+c.size[i]/2)),pts[0]))>0){pts.reverse();uv.reverse()}
  const e=c.ember&&[c.ember[0]-c.uv[0],c.ember[1]-c.uv[1]];if(e)for(let j=0;j<h;j++)for(let i=0;i<w;i++){const k=((v0+j)*m.tw+u0+i),K=((v0+e[1]+j)*EW+u0+e[0]+i)*4;const hot=m.glow[k]>229;ember.set(hot?[255,0,0,255]:[m.tex[k*4],m.tex[k*4+1],m.tex[k*4+2],255],K);if(hot)m.tex.set(ASH[1+(noise(i*.7,j*.7)*3|0)],k*4)}
  quads.push({b:bi,pts,uv,e})}}
// ---- light
const N=40,dirs=(()=>{const r=rng(5),l=[];for(let i=0;i<N;i++){const z=1-2*(i+.5)/N,a=i*2.399963+r()*.3,s=Math.sqrt(1-z*z);l.push([s*Math.cos(a),z,s*Math.sin(a)])}return l})();
function light(state){const pose=m.stance(m.states[state]),solid=[];for(const b of m.bones.values()){const M=m.matrix(b.name,pose);for(const c of b.cubes){const Q=chain(M,about(c.pivot,c.rotation)),ax=[0,1,2].map(i=>{const v=[0,0,0];v[i]=1;return turn(Q,v)});solid.push({o:app(Q,c.from.map((v,i)=>v+c.size[i]/2)),ax,h:c.size.map(v=>v/2+c.inflate)})}}
 const hits=(p,d,far)=>solid.some(s=>{const r=sub(p,s.o);let a=.02,b=far;for(let i=0;i<3;i++){const q=dot(s.ax[i],r),v=dot(s.ax[i],d);if(Math.abs(v)<1e-6){if(Math.abs(q)>s.h[i])return false;continue}let t1=(-s.h[i]-q)/v,t2=(s.h[i]-q)/v;if(t1>t2)[t1,t2]=[t2,t1];a=Math.max(a,t1);b=Math.min(b,t2);if(a>b)return false}return true});
 const power=m.states[state].fire,F=[m.fire[0],m.fire[1]+2+3*power,m.fire[2]];
 return quads.map(q=>{const M=m.matrix(BONES[q.b],pose),P=q.pts.map(v=>app(M,v)),n=unit(cross(sub(P[1],P[0]),sub(P[2],P[0]))),mid=[0,1,2].map(i=>(P[0][i]+P[1][i]+P[2][i]+P[3][i])/4);
  return P.map(v=>{const s=add(add(v,sub(mid,v),.18),n,.06);let open=0,all=0;for(const d of dirs){const k=dot(d,n);if(k<=.05)continue;all+=k;if(!(d[1]<0&&s[1]+d[1]*14<0)&&!hits(s,d,14))open+=k}
   q.seen||=open>0;const ao=.34+.66*open/all,face=.78+.22*n[1]+.06*n[2]*n[2]-(n[1]<-.5?.12:0),to=sub(F,s),l=Math.hypot(...to),u=unit(to),w=power>0?cl(dot(n,u)*.8+.25)*power*cl(1.5-l/19)*(hits(s,u,l-2.5)?.25:1):0,cold=power>0?.86:1;
   return[1,.84,.6].map((c,i)=>Math.round(255*cl(ao*face*cold+w*c*.75)))})})}
const lit=Object.fromEntries(['open','closed','out'].map(s=>[s,light(s)]));
// what nobody can ever see is left out
const keep=quads.map(q=>q.seen);
const r3=v=>Math.round(v*1e3)/1e3,poses=s=>{const p=m.stance(s);return BONES.map(b=>m.matrix(b,p).map(r3))},STEPS=12,hex=l=>l.flat().map(v=>v.toString(16).padStart(2,'0')).join('');
const move=(a,b)=>[...Array(STEPS+1)].map((_,i)=>poses(between(m,a,b,i/STEPS)));
const out={scale:SCALE,texture:[m.tw,m.th],embers:[EW,EH],fire:m.fire,bones:BONES,steps:STEPS,moves:{open_closed:move('open','closed'),open_out:move('open','out'),closed_out:move('closed','out')},
 quads:quads.flatMap((q,i)=>keep[i]?[{b:q.b,...(q.e?{e:q.e}:{}),p:q.pts.flat().map(r3),t:q.uv.flat(),open:hex(lit.open[i]),closed:hex(lit.closed[i]),out:hex(lit.out[i])}]:[])};
for(const d of['textures/block','vigil'])fs.mkdirSync(RES+d,{recursive:true});
fs.writeFileSync(RES+'textures/block/campfire.png',png(m.tw,m.th,m.tex));fs.writeFileSync(RES+'textures/block/embers.png',png(EW,EH,ember));
const{quads:Q,moves,...head}=out;fs.writeFileSync(RES+'vigil/keeper.json','{\n'+Object.entries(head).map(([k,v])=>`"${k}": ${JSON.stringify(v)},\n`).join('')+'"moves": {\n'+Object.entries(moves).map(([k,v])=>`"${k}": [\n${v.map(p=>JSON.stringify(p)).join(',\n')}\n]`).join(',\n')+'\n},\n"quads": [\n'+Q.map(q=>JSON.stringify(q)).join(',\n')+'\n]\n}\n');
fs.writeFileSync(HERE+'vigil_hands.bbmodel',JSON.stringify(KEEPERS.hands().bbmodel()));
console.log(quads.length,'quads,',Q.length,'seen,',fs.statSync(RES+'vigil/keeper.json').size,'bytes');
