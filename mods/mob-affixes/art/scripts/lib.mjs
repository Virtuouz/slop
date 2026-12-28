import zlib from 'node:zlib'; import fs from 'node:fs'; import crypto from 'node:crypto';
// ---- PNG
const T=[...Array(256)].map((_,n)=>{for(let k=0;k<8;k++)n=n&1?0xedb88320^(n>>>1):n>>>1;return n>>>0});
const crc=b=>{let c=~0>>>0;for(const x of b)c=T[(c^x)&255]^(c>>>8);return ~c>>>0};
const chunk=(t,d)=>{const b=Buffer.concat([Buffer.from(t),d]),o=Buffer.alloc(b.length+8);o.writeUInt32BE(d.length);b.copy(o,4);o.writeUInt32BE(crc(b),b.length+4);return o};
export const png=(w,h,px)=>{const h0=Buffer.alloc(13);h0.writeUInt32BE(w);h0.writeUInt32BE(h,4);h0[8]=8;h0[9]=6;const raw=Buffer.alloc((w*4+1)*h);for(let y=0;y<h;y++)Buffer.from(px.buffer,y*w*4,w*4).copy(raw,y*(w*4+1)+1);
 return Buffer.concat([Buffer.from([137,80,78,71,13,10,26,10]),chunk('IHDR',h0),chunk('IDAT',zlib.deflateSync(raw)),chunk('IEND',Buffer.alloc(0))])};
export const rng=s=>()=>{s=s+0x6d2b79f5|0;let t=Math.imul(s^s>>>15,1|s);t=t+Math.imul(t^t>>>7,61|t)^t;return((t^t>>>14)>>>0)/4294967296};
// ---- matrices (column vectors, 3x4), Euler ZYX like Blockbench
const mul=(a,b)=>{const r=[];for(let i=0;i<3;i++)for(let j=0;j<4;j++)r.push(a[i*4]*b[j]+a[i*4+1]*b[4+j]+a[i*4+2]*b[8+j]+(j==3?a[i*4+3]:0));return r};
const tr=(x,y,z)=>[1,0,0,x,0,1,0,y,0,0,1,z];
const rot=([x,y,z])=>{const R=Math.PI/180,a=Math.cos(x*R),b=Math.sin(x*R),c=Math.cos(y*R),d=Math.sin(y*R),e=Math.cos(z*R),f=Math.sin(z*R);
 return mul(mul([e,-f,0,0,f,e,0,0,0,0,1,0],[c,0,d,0,0,1,0,0,-d,0,c,0]),[1,0,0,0,0,a,-b,0,0,b,a,0])};
const about=(p,r)=>mul(mul(tr(...p),rot(r)),tr(-p[0],-p[1],-p[2]));
const app=(m,v)=>[0,1,2].map(i=>m[i*4]*v[0]+m[i*4+1]*v[1]+m[i*4+2]*v[2]+m[i*4+3]);
// ---- faces: corners in order top-left, top-right, bottom-right, bottom-left as seen from outside
export const FACES={
 north:{n:[0,0,-1],c:[[1,1,0],[0,1,0],[0,0,0],[1,0,0]],r:(w,h,d)=>[d,d,w,h]},
 east:{n:[1,0,0],c:[[1,1,1],[1,1,0],[1,0,0],[1,0,1]],r:(w,h,d)=>[0,d,d,h]},
 west:{n:[-1,0,0],c:[[0,1,0],[0,1,1],[0,0,1],[0,0,0]],r:(w,h,d)=>[d+w,d,d,h]},
 south:{n:[0,0,1],c:[[0,1,1],[1,1,1],[1,0,1],[0,0,1]],r:(w,h,d)=>[2*d+w,d,w,h]},
 up:{n:[0,1,0],c:[[1,1,1],[0,1,1],[0,1,0],[1,1,0]],r:(w,h,d)=>[d,0,w,d]},
 down:{n:[0,-1,0],c:[[1,0,1],[0,0,1],[0,0,0],[1,0,0]],r:(w,h,d)=>[d+w,0,w,d]}};
export class Model{
 constructor(id,tw,th,seed){Object.assign(this,{id,tw,th,bones:[],r:rng(seed)});this.tex=new Uint8ClampedArray(tw*th*4);this.glow=new Uint8ClampedArray(tw*th*4)}
 bone(name,parent,pivot,rotation=[0,0,0]){this.bones.push({name,parent,pivot,rotation,cubes:[]});return this}
 cube(bone,from,size,mat,o={}){const b=this.bones.find(b=>b.name==bone);b.cubes.push({name:o.name||bone,from,size,mat,pivot:o.pivot||from.map((v,i)=>v+size[i]/2),rotation:o.rot||[0,0,0],inflate:o.inflate||0});return this}
 // Box UV counts whole texels, as GeckoLib does: a cube of 3.6 has a picture of 3. A texel position must be whole too,
 // or every color after it lands a byte or more off. A cube marked late is placed last and moves no other one.
 pack(){const cs=this.bones.flatMap(b=>b.cubes),dim=c=>[2*(c.size[0]+c.size[2]),c.size[1]+c.size[2]];
  let x=0,y=0,row=0;for(const c of [...cs].sort((a,b)=>!!a.late-!!b.late||dim(b)[1]-dim(a)[1])){const[w,h]=dim(c);if(x+w>this.tw){x=0;y+=row;row=0}if(y+h>this.th)throw Error('texture full');c.uv=[Math.round(x),Math.round(y)];x+=w;row=Math.max(row,h)}
  this.used=y+row;
  for(const c of cs)for(const[f,F]of Object.entries(FACES)){const[u,v,w,h]=F.r(...c.size.map(Math.floor));const p=c.mat(f,w,h,this.r,c);for(let j=0;j<h;j++)for(let i=0;i<w;i++){const[r,g,b,gl,a=1]=p(i,j),k=((c.uv[1]+v+j)*this.tw+c.uv[0]+u+i)*4;
   this.tex.set([r,g,b,255*a],k);if(gl)this.glow.set([r,g,b,255*gl],k)}}return this}
 matrix(b){const P=this.pose?.[b.name]||{},r=b.rotation.map((v,i)=>v+(P.r?.[i]||0)),o=P.p||[0,0,0],k=P.s??1;
  const m=mul(mul(mul(tr(...b.pivot.map((v,i)=>v+o[i])),rot(r)),[k,0,0,0,0,k,0,0,0,0,k,0]),tr(...b.pivot.map(v=>-v)));return b.parent?mul(this.matrix(this.bones.find(q=>q.name==b.parent)),m):m}
 // Animations: name -> {length, loop, keys: {bone: {r|p|s: [[time, value], ...]}}}, in Blockbench's own axes.
 sample(name,t){const A=this.anims[name],o={};for(const[b,ch]of Object.entries(A.keys)){o[b]={};for(const[c,ks]of Object.entries(ch)){let i=ks.findIndex(k=>k[0]>t);const[a,z]=i<0?[ks.at(-1),ks.at(-1)]:[ks[Math.max(0,i-1)],ks[i]],f=a===z?0:Math.max(0,(t-a[0])/(z[0]-a[0]));o[b][c]=c=='s'?a[1]+(z[1]-a[1])*f:a[1].map((v,k)=>v+(z[1][k]-v)*f)}}return o}
 gecko(){const n=v=>+v.toFixed(3)+0,C={r:['rotation',v=>[n(-v[0]),n(-v[1]),n(v[2])]],p:['position',v=>[n(-v[0]),n(v[1]),n(v[2])]],s:['scale',v=>[n(v),n(v),n(v)]]};
  return{format_version:'1.8.0',animations:Object.fromEntries(Object.entries(this.anims).map(([k,A])=>[k,{...(A.loop=='once'?{}:{loop:A.loop=='loop'?true:'hold_on_last_frame'}),animation_length:A.length,
   // the times a foot comes down, for its sound, dust and shake
   ...(A.steps&&{sound_effects:Object.fromEntries(A.steps.map(t=>[t.toFixed(4),{effect:'step'}]))}),bones:Object.fromEntries(Object.entries(A.keys).map(([b,ch])=>[b,Object.fromEntries(Object.entries(ch).map(([c,ks])=>[C[c][0],Object.fromEntries(ks.map(([t,v])=>[t.toFixed(4).replace(/0{1,3}$/,''),{vector:C[c][1](v)}]))]))]))}])),geckolib_format_version:2}}
 quads(){const out=[];for(const b of this.bones){const M=this.matrix(b);for(const c of b.cubes){const m=mul(M,about(c.pivot,c.rotation));for(const F of Object.values(FACES)){const[u,v,w,h]=F.r(...c.size.map(Math.floor));
  if(!w||!h)continue;const p=F.c.map(q=>app(m,q.map((t,i)=>c.from[i]+t*c.size[i]+(t*2-1)*c.inflate)));const o=app(m,[0,0,0]),n=app(m,F.n).map((t,i)=>t-o[i]);out.push({p,n,uv:[c.uv[0]+u,c.uv[1]+v,w,h],b:b.name})}}}return out}
 bounds(){const P=this.quads().flatMap(q=>q.p);return[0,1,2].map(i=>[Math.min(...P.map(p=>p[i])),Math.max(...P.map(p=>p[i]))].map(v=>+v.toFixed(1)))}
 render(yaw,pitch,W,H,{dark=0,scale=9,cy=15,bg=[58,62,70]}={}){const q=2,w=W*q,h=H*q,z=new Float32Array(w*h).fill(-1e9),im=new Float32Array(w*h*3);for(let i=0;i<w*h;i++)im.set(bg,i*3);
  const R=mul(rot([pitch,0,0]),rot([0,yaw,0]));const pr=p=>{const v=app(R,[p[0],p[1]-cy,p[2]]);const k=1/(1-v[2]/130);return[w/2+v[0]*scale*q*k,h/2-v[1]*scale*q*k,v[2],k]};
  const L=[.35,.8,.5],ln=Math.hypot(...L);
  for(const{p,n,uv}of this.quads()){const s=p.map(pr),nv=app(R,n);const li=(.5+.5*Math.max(0,(nv[0]*L[0]+nv[1]*L[1]+nv[2]*L[2])/ln))*(dark?.22:1.15);
   for(const t of[[0,1,2],[0,2,3]]){const[a,b,c]=t.map(i=>s[i]),U=[[0,0],[1,0],[1,1],[0,1]],[ua,ub,uc]=t.map(i=>U[i]);const D=(b[0]-a[0])*(c[1]-a[1])-(c[0]-a[0])*(b[1]-a[1]);if(Math.abs(D)<1e-6||nv[2]<=0)continue;
    for(let y=Math.max(0,Math.floor(Math.min(a[1],b[1],c[1])));y<=Math.min(h-1,Math.max(a[1],b[1],c[1]));y++)for(let x=Math.max(0,Math.floor(Math.min(a[0],b[0],c[0])));x<=Math.min(w-1,Math.max(a[0],b[0],c[0]));x++){
     const X=x+.5,Y=y+.5,e1=((X-a[0])*(c[1]-a[1])-(c[0]-a[0])*(Y-a[1]))/D,e2=((b[0]-a[0])*(Y-a[1])-(X-a[0])*(b[1]-a[1]))/D,e0=1-e1-e2;if(e0<0||e1<0||e2<0)continue;
     const d=e0*a[2]+e1*b[2]+e2*c[2],k=y*w+x;if(d<=z[k])continue;const g=(i)=>e0*ua[i]+e1*ub[i]+e2*uc[i];
     const tx=uv[0]+Math.min(uv[2]-1,Math.floor(g(0)*uv[2])),ty=uv[1]+Math.min(uv[3]-1,Math.floor(g(1)*uv[3])),o=(ty*this.tw+tx)*4;if(this.tex[o+3]<128)continue;z[k]=d;const G=this.glow[o+3]/255;
     for(let i=0;i<3;i++)im[k*3+i]=this.tex[o+i]*(li*(1-G)+G*1.05)}}}
  const out=new Uint8ClampedArray(W*H*4);for(let y=0;y<H;y++)for(let x=0;x<W;x++){const k=(y*W+x)*4;for(let i=0;i<3;i++){let s=0;for(let a=0;a<q;a++)for(let b=0;b<q;b++)s+=im[((y*q+a)*w+x*q+b)*3+i];out[k+i]=s/(q*q)}out[k+3]=255}return out}
 sheet(file,views,W,H,cols){const rows=Math.ceil(views.length/cols),o=new Uint8ClampedArray(W*cols*H*rows*4);views.forEach((v,i)=>{const im=this.render(v[0],v[1],W,H,v[2]);for(let y=0;y<H;y++)o.set(im.subarray(y*W*4,(y+1)*W*4),((Math.floor(i/cols)*H+y)*W*cols+(i%cols)*W)*4)});fs.writeFileSync(file,png(W*cols,H*rows,o))}
 bbmodel(){const id=s=>{const h=crypto.createHash('md5').update(this.id+s).digest('hex');return`${h.slice(0,8)}-${h.slice(8,12)}-4${h.slice(13,16)}-a${h.slice(17,20)}-${h.slice(20)}`};const els=[];
  const node=b=>({name:b.name,origin:b.pivot,rotation:b.rotation,uuid:id('b'+b.name),export:true,isOpen:true,visibility:true,children:[...b.cubes.map((c,i)=>{const u=id(b.name+i);els.push({name:c.name,box_uv:true,type:'cube',uuid:u,from:c.from,to:c.from.map((v,k)=>v+c.size[k]),inflate:c.inflate,autouv:0,origin:c.pivot,rotation:c.rotation,uv_offset:c.uv,
   faces:Object.fromEntries(Object.entries(FACES).map(([f,F])=>{const[x,y,w,h]=F.r(...c.size.map(Math.floor)),X=c.uv[0]+x,Y=c.uv[1]+y;return[f,{uv:f=='up'?[X+w,Y+h,X,Y]:f=='down'?[X+w,Y,X,Y+h]:[X,Y,X+w,Y+h],texture:0}]}))});return u}),...this.bones.filter(q=>q.parent==b.name).map(node)]});
  const outliner=this.bones.filter(b=>!b.parent).map(node);const tx=(n,p,i)=>({name:n,id:String(i),width:this.tw,height:this.th,uv_width:this.tw,uv_height:this.th,uuid:id('t'+i),mode:'bitmap',saved:false,source:'data:image/png;base64,'+png(this.tw,this.th,p).toString('base64')});
  return{meta:{format_version:'4.10',model_format:'bedrock',box_uv:true},name:this.id,model_identifier:this.id,visible_box:[3,3,1],resolution:{width:this.tw,height:this.th},elements:els,outliner,textures:[tx(this.id+'.png',this.tex,0),tx(this.id+'_glowmask.png',this.glow,1)],animations:Object.entries(this.anims||{}).map(([k,A])=>({uuid:id('a'+k),name:k,loop:A.loop,override:false,length:A.length,snapping:20,selected:false,animators:Object.fromEntries(Object.entries(A.keys).map(([b,ch])=>[id('b'+b),{name:b,type:'bone',keyframes:Object.entries(ch).flatMap(([c,ks])=>ks.map(([t,v],i)=>{const[x,y,z]=c=='s'?[v,v,v]:c=='r'?[-v[0],-v[1],v[2]]:[-v[0],v[1],v[2]];return{channel:{r:'rotation',p:'position',s:'scale'}[c],data_points:[{x,y,z}],uuid:id(k+b+c+i),time:t,color:-1,interpolation:'linear'}}))}]))}))}}
 geo(){const n=v=>+v.toFixed(4)+0,R=r=>[n(-r[0]),n(-r[1]),n(r[2])];return{format_version:'1.12.0','minecraft:geometry':[{description:{identifier:'geometry.'+this.id,texture_width:this.tw,texture_height:this.th,visible_bounds_width:4,visible_bounds_height:3.5,visible_bounds_offset:[0,1.25,0]},
  bones:this.bones.map(b=>({name:b.name,...(b.parent?{parent:b.parent}:{}),pivot:[n(-b.pivot[0]),b.pivot[1],b.pivot[2]],...(b.rotation.some(Boolean)?{rotation:R(b.rotation)}:{}),cubes:b.cubes.map(c=>({origin:[n(-(c.from[0]+c.size[0])),n(c.from[1]),n(c.from[2])],size:c.size,...(c.inflate?{inflate:c.inflate}:{}),...(c.rotation.some(Boolean)?{pivot:[n(-c.pivot[0]),n(c.pivot[1]),n(c.pivot[2])],rotation:R(c.rotation)}:{}),uv:c.uv}))}))}]}}
}
