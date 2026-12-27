// Models from boxes, paint, a pixel font and the pipe to trace.cpp. Shared by the packs and the vigils.
import fs from'node:fs';import zlib from'node:zlib';import crypto from'node:crypto';import{spawn}from'node:child_process';
export const OUT=process.env.OUT||'/home/dev/slop-work/scratch/a555';
export const rng=s=>()=>{s=s+0x6d2b79f5|0;let t=Math.imul(s^s>>>15,1|s);t=t+Math.imul(t^t>>>7,61|t)^t;return((t^t>>>14)>>>0)/4294967296};
const h1=(a,b,c)=>{let n=Math.imul(a|0,374761393)+Math.imul(b|0,668265263)+Math.imul(c|0,1274126177)|0;n=Math.imul(n^n>>>13,1274126177);return((n^n>>>16)>>>0)/4294967296};
/** Smooth noise 0..1. */
export const noise=(x,y=0,z=0)=>{const X=Math.floor(x),Y=Math.floor(y),u=x-X,v=y-Y,a=u*u*(3-2*u),b=v*v*(3-2*v);const q=(i,j)=>h1(X+i,Y+j,Math.floor(z*1000));return(q(0,0)*(1-a)+q(1,0)*a)*(1-b)+(q(0,1)*(1-a)+q(1,1)*a)*b};
export const cl=(v,a=0,b=1)=>Math.max(a,Math.min(b,v)),mix=(a,b,t)=>a.map((v,i)=>v+(b[i]-v)*t),sm=(a,b,x)=>{const t=cl((x-a)/(b-a));return t*t*(3-2*t)},lerp=(a,b,t)=>a+(b-a)*t;
// ---- PNG
const T=[...Array(256)].map((_,n)=>{for(let k=0;k<8;k++)n=n&1?0xedb88320^(n>>>1):n>>>1;return n>>>0});
const crc=b=>{let c=~0>>>0;for(const x of b)c=T[(c^x)&255]^(c>>>8);return~c>>>0};
const chunk=(t,d)=>{const b=Buffer.concat([Buffer.from(t),d]),o=Buffer.alloc(b.length+8);o.writeUInt32BE(d.length);b.copy(o,4);o.writeUInt32BE(crc(b),b.length+4);return o};
export const png=(w,h,px,ch=4)=>{const h0=Buffer.alloc(13);h0.writeUInt32BE(w);h0.writeUInt32BE(h,4);h0[8]=8;h0[9]=ch==4?6:2;const raw=Buffer.alloc((w*ch+1)*h);for(let y=0;y<h;y++)Buffer.from(px.buffer,px.byteOffset+y*w*ch,w*ch).copy(raw,y*(w*ch+1)+1);
 return Buffer.concat([Buffer.from([137,80,78,71,13,10,26,10]),chunk('IHDR',h0),chunk('IDAT',zlib.deflateSync(raw)),chunk('IEND',Buffer.alloc(0))])};
// ---- matrices 3x4
export const mul=(a,b)=>{const r=[];for(let i=0;i<3;i++)for(let j=0;j<4;j++)r.push(a[i*4]*b[j]+a[i*4+1]*b[4+j]+a[i*4+2]*b[8+j]+(j==3?a[i*4+3]:0));return r};
export const tr=(x,y,z)=>[1,0,0,x,0,1,0,y,0,0,1,z],sc=(x,y=x,z=x)=>[x,0,0,0,0,y,0,0,0,0,z,0];
export const rot=([x,y,z])=>{const R=Math.PI/180,a=Math.cos(x*R),b=Math.sin(x*R),c=Math.cos(y*R),d=Math.sin(y*R),e=Math.cos(z*R),f=Math.sin(z*R);return mul(mul([e,-f,0,0,f,e,0,0,0,0,1,0],[c,0,d,0,0,1,0,0,-d,0,c,0]),[1,0,0,0,0,a,-b,0,0,b,a,0])};
export const about=(p,r)=>mul(mul(tr(...p),rot(r)),tr(-p[0],-p[1],-p[2]));
export const app=(m,v)=>[0,1,2].map(i=>m[i*4]*v[0]+m[i*4+1]*v[1]+m[i*4+2]*v[2]+m[i*4+3]);
export const chain=(...m)=>m.reduce(mul);
const FACES={north:{c:[[1,1,0],[0,1,0],[1,0,0]],r:(w,h,d)=>[d,d,w,h]},east:{c:[[1,1,1],[1,1,0],[1,0,1]],r:(w,h,d)=>[0,d,d,h]},west:{c:[[0,1,0],[0,1,1],[0,0,0]],r:(w,h,d)=>[d+w,d,d,h]},
 south:{c:[[0,1,1],[1,1,1],[0,0,1]],r:(w,h,d)=>[2*d+w,d,w,h]},up:{c:[[1,1,1],[0,1,1],[1,1,0]],r:(w,h,d)=>[d,0,w,d]},down:{c:[[1,0,1],[0,0,1],[1,0,0]],r:(w,h,d)=>[d+w,0,w,d]}};
let nextTex=1;export const texId=()=>nextTex++;
export class Model{
 constructor(id,seed=1){Object.assign(this,{id,bones:new Map,r:rng(seed),tid:texId()})}
 bone(name,parent=null,pivot=[0,0,0],rotation=[0,0,0]){this.bones.set(name,{name,parent,pivot,rotation,cubes:[]});return this}
 /** size: whole numbers. mat: (face,w,h,random,cube)=>(x,y)=>[r,g,b,glow=0,alpha=1] */
 box(bone,from,size,mat,o={}){const b=this.bones.get(bone);if(!b)throw Error('no bone '+bone);b.cubes.push({from,size,mat,pivot:o.pivot||from.map((v,i)=>v+size[i]/2),rotation:o.rot||[0,0,0],inflate:o.inf||0,name:o.name||bone,cast:o.cast!==false});return this}
 get cubes(){return[...this.bones.values()].flatMap(b=>b.cubes)}
 pack(){const cs=this.cubes,dim=c=>[2*(c.size[0]+c.size[2]),c.size[1]+c.size[2]];
  for(const[tw,th]of[[32,32],[64,32],[64,64],[128,64],[128,128],[256,128],[256,256],[512,256],[512,512],[1024,512],[1024,1024]]){let x=0,y=0,row=0,ok=true;for(const c of[...cs].sort((a,b)=>dim(b)[1]-dim(a)[1])){const[w,h]=dim(c);if(w>tw){ok=false;break}if(x+w>tw){x=0;y+=row;row=0}if(y+h>th){ok=false;break}c.uv=[x,y];x+=w;row=Math.max(row,h)}
   if(ok){Object.assign(this,{tw,th});break}}
  this.tex=new Uint8ClampedArray(this.tw*this.th*4);this.glow=new Uint8ClampedArray(this.tw*this.th);this.texels=[];
  for(const b of this.bones.values())for(const c of b.cubes)for(const[f,F]of Object.entries(FACES)){const[u,v,w,h]=F.r(...c.size);if(!w||!h)continue;const p=c.mat(f,w,h,this.r,c);for(let j=0;j<h;j++)for(let i=0;i<w;i++){const q=p(i,j),k=(c.uv[1]+v+j)*this.tw+c.uv[0]+u+i;if(!q)continue;const[r,g,bb,gl=0,al=1]=q;
   this.tex.set([r,g,bb,255*al],k*4);this.glow[k]=255*gl;this.texels.push({k,b,c,f,x:i,y:j,w,h})}}return this}
 matrix(name,pose={}){const b=this.bones.get(name),q=pose[name]||{};let m=tr(...(q.p||[0,0,0]));m=mul(m,chain(tr(...b.pivot),rot(b.rotation.map((v,i)=>v+(q.r?.[i]||0))),sc(q.s??1),tr(...b.pivot.map(v=>-v))));return b.parent?mul(this.matrix(b.parent,pose),m):m}
 /** Rectangles for the renderer. at: matrix that puts the model into the world. */
 quads(at=tr(0,0,0),pose={},o={}){const out=[];for(const b of this.bones.values()){if(!b.cubes.length||pose[b.name]?.hide)continue;const M=mul(at,this.matrix(b.name,pose));for(const c of b.cubes){const m=mul(M,about(c.pivot,c.rotation)),thin=c.size.some(v=>!v)&&!c.inflate;for(const F of Object.values(FACES)){const[u,v,w,h]=F.r(...c.size);if(!w||!h)continue;
   const[p,a,d]=F.c.map(q=>app(m,q.map((t,i)=>c.from[i]+t*c.size[i]+(t*2-1)*c.inflate)));out.push({t:o.tid||this.tid,uv:[c.uv[0]+u,c.uv[1]+v,w,h],o:p,a:a.map((x,i)=>x-p[i]),b:d.map((x,i)=>x-p[i]),f:(thin?0:0)|(c.cast?0:2)|(o.flags||0),al:o.alpha??1,tint:o.tint})}}}return out}
 texture(){return{id:this.tid,w:this.tw,h:this.th,c:this.tex,g:this.glow}}
 /** A changed copy of the paint for one frame. fn(color, glow, texel, rest position) => [r,g,b,glow,alpha] or nothing. */
 live(fn,pose={},tid=this.tid){const c=this.tex.slice(),g=this.glow.slice(),Ms=new Map;for(const e of this.texels){let m=Ms.get(e.c);if(!m)Ms.set(e.c,m=mul(this.matrix(e.b.name,pose),about(e.c.pivot,e.c.rotation)));
   const F=FACES[e.f].c,U=(e.x+.5)/e.w,W=(e.y+.5)/e.h,p=app(m,[0,1,2].map(i=>e.c.from[i]+(F[0][i]+(F[1][i]-F[0][i])*U+(F[2][i]-F[0][i])*W)*e.c.size[i]));const q=fn([c[e.k*4],c[e.k*4+1],c[e.k*4+2]],g[e.k]/255,e,p);if(q){c.set([q[0],q[1],q[2],255*(q[4]??1)],e.k*4);g[e.k]=255*(q[3]||0)}}return{id:tid,w:this.tw,h:this.th,c,g}}
 at(name,p,pose={},M=tr(0,0,0)){return app(mul(M,this.matrix(name,pose)),p)}
 bbmodel(){const id=s=>{const h=crypto.createHash('md5').update(this.id+s).digest('hex');return`${h.slice(0,8)}-${h.slice(8,12)}-4${h.slice(13,16)}-a${h.slice(17,20)}-${h.slice(20)}`},els=[],B=[...this.bones.values()];
  const node=b=>({name:b.name,origin:b.pivot,rotation:b.rotation,uuid:id('b'+b.name),export:true,isOpen:true,visibility:true,children:[...b.cubes.map((c,i)=>{const u=id(b.name+'#'+i);els.push({name:c.name,box_uv:true,type:'cube',uuid:u,from:c.from,to:c.from.map((v,k)=>v+c.size[k]),inflate:c.inflate,autouv:0,origin:c.pivot,rotation:c.rotation,uv_offset:c.uv,
    faces:Object.fromEntries(Object.entries(FACES).map(([f,F])=>{const[x,y,w,h]=F.r(...c.size),X=c.uv[0]+x,Y=c.uv[1]+y;return[f,{uv:f=='up'?[X+w,Y+h,X,Y]:f=='down'?[X+w,Y,X,Y+h]:[X,Y,X+w,Y+h],texture:0}]}))});return u}),...B.filter(q=>q.parent==b.name).map(node)]});
  const outliner=B.filter(b=>!b.parent).map(node),gl=new Uint8ClampedArray(this.tw*this.th*4);for(let i=0;i<this.glow.length;i++)if(this.glow[i])gl.set([this.tex[i*4],this.tex[i*4+1],this.tex[i*4+2],this.glow[i]],i*4);
  const tx=(n,p,i)=>({name:n,id:String(i),width:this.tw,height:this.th,uv_width:this.tw,uv_height:this.th,uuid:id('t'+i),mode:'bitmap',saved:false,source:'data:image/png;base64,'+png(this.tw,this.th,p).toString('base64')});
  return{meta:{format_version:'4.10',model_format:'bedrock',box_uv:true},name:this.id,model_identifier:this.id,visible_box:[3,3,1],resolution:{width:this.tw,height:this.th},elements:els,outliner,textures:[tx(this.id+'.png',this.tex,0),tx(this.id+'_glowmask.png',gl,1)],animations:[]}}
}
// ---- paint. A ramp goes from dark to light; every pixel takes one of its colors.
export const pick=(R,v)=>R[cl(Math.round(v*(R.length-1)),0,R.length-1)];
/** General surface. o: base light, clump (big spots), grain (single pixels), col / row (streaks), top / low (edges), rim (all edges), spots: [[chance,color]] */
export const surf=(R,o={})=>(f,w,h,r)=>{const{base=.5,clump=.3,grain=.3,col=0,row=0,top=.2,low=.2,rim=0,spots=[]}=o,g=[...Array(w*h)].map(()=>r()),C=[...Array(w)].map(()=>r()),L=[...Array(h)].map(()=>r()),ox=r()*90,oy=r()*90;
 return(x,y)=>{const i=y*w+x;for(const[k,c]of spots)if(h1(x+ox*9,y+oy*9,k*1e4)<k)return c;let v=base+(noise(ox+x*.45,oy+y*.45)-.5)*clump*2+(g[i]-.5)*grain+(C[x]-.5)*col+(L[y]-.5)*row;if(h>2){if(y==0)v+=top;if(y==h-1)v-=low}if(rim&&w>2&&(x==0||x==w-1))v+=rim;if(f=='down')v-=.25;if(f=='up')v+=.08;return pick(R,v)}};
/** Paint something over a material: fn(x,y,w,h,face,r) gives a color or nothing. */
export const over=(mat,fn)=>(f,w,h,r,c)=>{const b=mat(f,w,h,r,c);return(x,y)=>{const q=fn(x,y,w,h,f,r);return q===undefined||q===false?b(x,y):q}};
export const cut=(mat,fn)=>over(mat,(x,y,w,h,f,r)=>fn(x,y,w,h,f,r)?[0,0,0,0,0]:undefined);
/** Rows of letters on one face; other letters keep what is below. */
export const stamp=(mat,face,rows,colors,dx=0,dy=0)=>over(mat,(x,y,w,h,f)=>[face].flat().includes(f)?colors[rows[y-dy]?.[x-dx]]:undefined);
export const hex=s=>s.split(' ').map(c=>[1,3,5].map(i=>parseInt(c.slice(i,i+2),16)));
// ---- font 5x7
const G=`A 14 17 17 31 17 17 17|B 30 17 17 30 17 17 30|C 14 17 16 16 16 17 14|D 30 17 17 17 17 17 30|E 31 16 16 30 16 16 31|F 31 16 16 30 16 16 16|G 14 17 16 23 17 17 14|H 17 17 17 31 17 17 17|I 14 4 4 4 4 4 14|J 7 2 2 2 2 18 12|K 17 18 20 24 20 18 17|L 16 16 16 16 16 16 31|M 17 27 21 21 17 17 17|N 17 25 21 19 17 17 17|O 14 17 17 17 17 17 14|P 30 17 17 30 16 16 16|Q 14 17 17 17 21 18 13|R 30 17 17 30 20 18 17|S 15 16 16 14 1 1 30|T 31 4 4 4 4 4 4|U 17 17 17 17 17 17 14|V 17 17 17 17 17 10 4|W 17 17 17 21 21 27 17|X 17 17 10 4 10 17 17|Y 17 17 10 4 4 4 4|Z 31 1 2 4 8 16 31|0 14 17 19 21 25 17 14|1 4 12 4 4 4 4 14|2 14 17 1 6 8 16 31|3 30 1 1 14 1 1 30|4 2 6 10 18 31 2 2|5 31 16 30 1 1 17 14|6 6 8 16 30 17 17 14|7 31 1 2 4 8 8 8|8 14 17 17 14 17 17 14|9 14 17 17 15 1 2 12|. 0 0 0 0 0 12 12|, 0 0 0 0 12 4 8|: 0 12 12 0 12 12 0|- 0 0 0 31 0 0 0|+ 0 4 4 31 4 4 0|' 4 4 8 0 0 0 0|/ 1 1 2 4 8 16 16`;
const FONT=Object.fromEntries(G.split('|').map(l=>{const[c,...v]=l.split(' ');return[c,v.map(Number)]}));
/** An RGB picture to put things together on. */
export class Canvas{constructor(w,h,c=[222,223,218]){this.w=w;this.h=h;this.d=new Uint8ClampedArray(w*h*3);for(let i=0;i<w*h;i++)this.d.set(c,i*3)}
 rect(x,y,w,h,c,a=1){x|=0;y|=0;for(let j=Math.max(0,y);j<Math.min(this.h,y+h);j++)for(let i=Math.max(0,x);i<Math.min(this.w,x+w);i++){const k=(j*this.w+i)*3;for(let q=0;q<3;q++)this.d[k+q]=this.d[k+q]*(1-a)+c[q]*a}return this}
 text(s,x,y,z=4,c=[30,30,34],al='c'){s=s.toUpperCase();const W=s.length*6*z-z;x=al=='c'?x-W/2:al=='r'?x-W:x;[...s].forEach((ch,i)=>{const g=FONT[ch];if(!g)return;g.forEach((r,j)=>{for(let q=0;q<5;q++)if(r>>(4-q)&1)this.rect(Math.round(x+i*6*z+q*z),y+j*z,z,z,c)})});return this}
 put(im,x,y,z=1){for(let j=0;j<im.h*z;j++)for(let i=0;i<im.w*z;i++){const X=x+i|0,Y=y+j|0;if(X<0||Y<0||X>=this.w||Y>=this.h)continue;const s=((j/z|0)*im.w+(i/z|0));if(im.a&&!im.a[s])continue;const k=(Y*this.w+X)*3;this.d[k]=im.d[s*3];this.d[k+1]=im.d[s*3+1];this.d[k+2]=im.d[s*3+2]}return this}
 save(f){fs.writeFileSync(f,png(this.w,this.h,this.d,3));console.log(f,this.w,this.h)}}
// ---- the renderer
const DAY={sun:[-.5,.8,.75],sunC:[.66,.63,.57],sunR:.05,sky:[.77,.79,.84],gnd:[.58,.56,.55],ao:12,aoR:26,zen:[222,223,218],hor:[222,223,218],stars:0,moon:[0,1,0],moonC:[0,0,0],moonS:0,fog:[0,0,0],fogA:0,fogB:0,bloom:0,flat:1};
export const NIGHT={sun:[-.35,.6,-.5],sunC:[.2,.235,.33],sunR:.05,sky:[.28,.315,.42],gnd:[.15,.16,.2],ao:10,aoR:26,zen:[9,11,20],hor:[24,28,42],stars:1,moon:[-.35,.4,.8],moonC:[205,212,222],moonS:.09,fog:[22,26,38],fogA:240,fogB:900,bloom:.38,flat:0};
export const BLOOD={...NIGHT,sun:[-.5,.55,-.2],sunC:[.56,.19,.16],sky:[.42,.21,.22],gnd:[.2,.11,.12],zen:[24,6,9],hor:[66,17,18],stars:.35,moonC:[206,44,32],moonS:.15,fog:[50,14,16]};
export const SHEET=DAY;
export class Tracer{constructor(th=process.env.THREADS||8){this.p=spawn(OUT+'/work/trace',{stdio:['pipe','pipe','inherit'],env:{...process.env,OMP_NUM_THREADS:String(th)}});this.q=[];this.n=0;this.want=null;this.sent=new Map;this.p.stdout.on('data',d=>{this.q.push(d);this.n+=d.length;this.poll()});this.p.on('exit',c=>{if(this.want)throw Error('tracer stopped '+c)})}
 poll(){if(this.want&&this.n>=this.want.n){const b=Buffer.concat(this.q),w=this.want;this.want=null;this.q=[b.subarray(w.n)];this.n=b.length-w.n;w.ok(new Uint8ClampedArray(b.subarray(0,w.n)))}}
 /** cam: {eye,to,fov (upright, degrees) or ortho (half height)}. s: {quads,tex,lights,env} */
 async draw(W,H,cam,s,ss=2){const e={...DAY,...s.env},B=[],f=a=>B.push(Buffer.from(new Float32Array(a).buffer)),n=(...a)=>B.push(Buffer.from(new Int32Array(a).buffer));
  const d=cam.to.map((v,i)=>v-cam.eye[i]),L=Math.hypot(...d),F=d.map(v=>v/L);let R=[-F[2],0,F[0]];const l=Math.hypot(...R);R=R.map(v=>v/l);const U=[R[1]*F[2]-R[2]*F[1],R[2]*F[0]-R[0]*F[2],R[0]*F[1]-R[1]*F[0]];
  const ro=(cam.roll||0)*Math.PI/180,R2=R.map((v,i)=>v*Math.cos(ro)+U[i]*Math.sin(ro)),U2=U.map((v,i)=>v*Math.cos(ro)-R[i]*Math.sin(ro));
  n(0x51515151,W,H,ss);f([...cam.eye,...R2,...U2,...F,cam.ortho||Math.tan((cam.fov||40)*Math.PI/360)]);n(cam.ortho?1:0);f([...e.sun,...e.sunC,e.sunR,...e.sky,...e.gnd]);n(e.ao);f([e.aoR,...e.zen,...e.hor,e.stars,...e.moon,...e.moonC,e.moonS,...e.fog,e.fogA,e.fogB,e.bloom,e.flat]);
  const li=s.lights||[];n(li.length);for(const q of li)f([...q.p,...q.c,q.size??1,q.range??160]);
  const tx=s.tex.filter(t=>this.sent.get(t.id)!==t.c);n(tx.length);for(const t of tx){this.sent.set(t.id,t.c);n(t.id,t.w,t.h);B.push(Buffer.from(t.c.buffer,t.c.byteOffset,t.c.length),Buffer.from(t.g.buffer,t.g.byteOffset,t.g.length))}
  n(s.quads.length);const qb=Buffer.alloc(s.quads.length*76);let o=0;const wf=v=>{qb.writeFloatLE(v,o);o+=4},wi=v=>{qb.writeInt32LE(v,o);o+=4};for(const q of s.quads){wi(q.t);q.uv.forEach(wf);q.o.forEach(wf);q.a.forEach(wf);q.b.forEach(wf);wi(q.f||0);wf(q.al??1);(q.tint||[1,1,1]).forEach(wf)}B.push(qb);
  const out=new Promise(ok=>{this.want={n:W*H*3,ok}});this.p.stdin.write(Buffer.concat(B));this.poll();return{w:W,h:H,d:await out}}
 end(){this.p.stdin.end()}}
export const envMix=(a,b,t)=>{const o={};for(const k in{...a,...b}){const x=a[k]??DAY[k],y=b[k]??DAY[k];o[k]=Array.isArray(x)?mix(x,y,t):typeof x=='number'?lerp(x,y,t):x}o.ao=10;o.flat=0;return o};
/** Film file from canvases, nothing kept on the disk in between. */
export class Film{constructor(file,w,h,fps=24,crf=17){this.file=file;this.p=spawn('/home/dev/slop-work/scratch/film/ffmpeg',['-y','-loglevel','error','-f','rawvideo','-pix_fmt','rgb24','-s',`${w}x${h}`,'-r',String(fps),'-i','-','-c:v','libx264','-preset','medium','-crf',String(crf),'-pix_fmt','yuv420p','-movflags','+faststart',file],{stdio:['pipe','inherit','inherit']})}
 async add(d){if(!this.p.stdin.write(Buffer.from(d.buffer,d.byteOffset,d.length)))await new Promise(r=>this.p.stdin.once('drain',r))}
 end(){return new Promise(r=>{this.p.on('exit',c=>{console.log(this.file,c,(fs.statSync(this.file).size/1e6).toFixed(1)+' MB');r()});this.p.stdin.end()})}}
/** Flat free picture for fire, smoke, water: fn(x,y)=>[r,g,b,glow,alpha] or nothing. */
export const picture=(w,h,fn)=>{const c=new Uint8ClampedArray(w*h*4),g=new Uint8ClampedArray(w*h);for(let y=0;y<h;y++)for(let x=0;x<w;x++){const q=fn(x,y);if(q){c.set([q[0],q[1],q[2],255*(q[4]??1)],(y*w+x)*4);g[y*w+x]=255*(q[3]||0)}}return{id:texId(),w,h,c,g}};
export const plane=(t,o,a,b,x={})=>({t:t.id,uv:x.uv||[0,0,t.w,t.h],o,a,b,f:(x.flags??3),al:x.al??1,tint:x.tint});
/** Upright picture that turns to the camera. p: middle of its lower edge. */
export const stand=(t,p,w,h,eye,x={})=>{const dx=eye[0]-p[0],dz=eye[2]-p[2],l=Math.hypot(dx,dz)||1,R=[dz/l,0,-dx/l];return plane(t,[p[0]-R[0]*w/2,p[1]+h,p[2]-R[2]*w/2],R.map(v=>v*w),[0,-h,0],x)};
export const catcher=(y=0,s=4000)=>{const t=catcher.t??=picture(1,1,()=>[128,128,128,0,1]);return{q:{t:t.id,uv:[0,0,1,1],o:[s,y,s],a:[-2*s,0,0],b:[0,0,-2*s],f:4|2,al:1},t}};
