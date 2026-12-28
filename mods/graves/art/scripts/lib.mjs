// Models, the picture maker and the lettering of the Slop Graves drafts. 16 units are one block, models face -Z.
import fs from'node:fs';import{Model,png,FACES}from'../../../mob-affixes/art/scripts/lib.mjs';
export{png,FACES};
const D=Math.PI/180;
// ---------------------------------------------------------------- small helpers
export const cl=(v,a=0,b=1)=>Math.max(a,Math.min(b,v)),sh=(c,k)=>c.map(v=>cl(v*k,0,255)),mix=(a,b,t)=>a.map((v,i)=>v+(b[i]-v)*t);
export const hash=(x,y=0,z=0)=>{let h=Math.imul(x|0,374761393)+Math.imul(y|0,668265263)+Math.imul(z|0,2147483647)|0;h=Math.imul(h^h>>>13,1274126177);return((h^h>>>16)>>>0)/4294967296};
const fl=Math.floor,ease=t=>t*t*(3-2*t);
export const noise=(x,y,z=0)=>{const X=fl(x),Y=fl(y),Z=fl(z),u=ease(x-X),v=ease(y-Y),w=ease(z-Z),l=(a,b,t)=>a+(b-a)*t,h=(i,j,k)=>hash(X+i,Y+j,Z+k);
 return l(l(l(h(0,0,0),h(1,0,0),u),l(h(0,1,0),h(1,1,0),u),v),l(l(h(0,0,1),h(1,0,1),u),l(h(0,1,1),h(1,1,1),u),v),w)};
// ---------------------------------------------------------------- lettering, 5 by 7
const GL={A:'0E11111F111111',B:'1E11111E11111E',C:'0E11101010110E',D:'1E11111111111E',E:'1F10101E10101F',F:'1F10101E101010',G:'0E11101713110F',H:'1111111F111111',I:'0E04040404040E',J:'0702020202120C',K:'11121418141211',L:'1010101010101F',M:'111B1515111111',N:'11191915131311',O:'0E11111111110E',P:'1E11111E101010',Q:'0E11111115120D',R:'1E11111E141211',S:'0F10100E01011E',T:'1F040404040404',U:'1111111111110E',V:'11111111110A04',W:'11111115151B11',X:'11110A040A1111',Y:'11110A04040404',Z:'1F01020408101F',
 0:'0E11131519110E',1:'040C040404040E',2:'0E11010204081F',3:'1F02040201110E',4:'02060A121F0202',5:'1F101E0101110E',6:'0608101E11110E',7:'1F010204080808',8:'0E11110E11110E',9:'0E11110F01020C',',':'00000000040408','.':'00000000000C0C',"'":'04040800000000','-':'0000001F000000',':':'000C0C000C0C00','/':'01010204081010'};
export const textW=(s,k)=>s.length*6*k-k;
export function text(o,W,s,cx,y,k=3,col=[28,28,30]){let x=Math.round(cx-textW(s,k)/2);const H=o.length/4/W;for(const c of s.toUpperCase()){const g=GL[c];if(g)for(let j=0;j<7;j++){const b=parseInt(g.substr(j*2,2),16);for(let i=0;i<5;i++)if(b>>(4-i)&1)for(let a=0;a<k;a++)for(let d=0;d<k;d++){const X=x+i*k+a,Y=y+j*k+d;if(X>=0&&Y>=0&&X<W&&Y<H)o.set([...col,255],(Y*W+X)*4)}}x+=6*k}}
// ---------------------------------------------------------------- models
export const mul=(a,b)=>{const r=[];for(let i=0;i<3;i++)for(let j=0;j<4;j++)r.push(a[i*4]*b[j]+a[i*4+1]*b[4+j]+a[i*4+2]*b[8+j]+(j==3?a[i*4+3]:0));return r};
export const turn=([x,y,z])=>{const a=Math.cos(x*D),b=Math.sin(x*D),c=Math.cos(y*D),d=Math.sin(y*D),e=Math.cos(z*D),f=Math.sin(z*D);return mul(mul([e,-f,0,0,f,e,0,0,0,0,1,0],[c,0,d,0,0,1,0,0,-d,0,c,0]),[1,0,0,0,0,a,-b,0,0,b,a,0])};
export const tr=p=>[1,0,0,p[0],0,1,0,p[1],0,0,1,p[2]],app=(m,v)=>[0,1,2].map(i=>m[i*4]*v[0]+m[i*4+1]*v[1]+m[i*4+2]*v[2]+m[i*4+3]);
export const world=fn=>(f,w,h,r,c)=>{const q=FACES[f].c;return(i,j)=>{const a=(i+.5)/w,b=(j+.5)/h,p=[0,1,2].map(k=>c.from[k]+c.size[k]*(q[0][k]+(q[1][k]-q[0][k])*a+(q[3][k]-q[0][k])*b));return fn(p[0],p[1],p[2],f,i,j,w,h,c)}};
/** Boxes with px texels to the unit (2, faces 4); a painter may return null for a see-through texel. */
export class Fig extends Model{
 cube(bone,from,size,mat,o={}){const px=o.px||2,s=size.map(v=>v&&Math.max(1,Math.round(v*px+1e-6))/px);from=from.map((v,i)=>v+(size[i]-s[i])/2);super.cube(bone,from,s,mat,o);this.bones.find(b=>b.name==bone).cubes.at(-1).px=px;return this}
 /** A box from a to b, w wide and d deep. Its texture runs from b (top) to a. */
 limb(bone,a,b,w,d,mat,o={}){const v=b.map((q,i)=>q-a[i]),L=Math.hypot(...v),x=Math.asin(v[2]/L)/D,z=Math.atan2(-v[0],v[1])/D,m=a.map((q,i)=>(q+b[i])/2),over=o.over??.4;
  return this.cube(bone,[m[0]-w/2,m[1]-L/2-over/2,m[2]-d/2],[w,L+over,d],mat,{...o,pivot:m,rot:[x,0,z]})}
 rect(c,F){return F.r(...c.size.map(v=>Math.round(v*c.px)))}
 pack(){const cs=this.bones.flatMap(b=>b.cubes),dim=c=>[2*(c.size[0]+c.size[2])*c.px,(c.size[1]+c.size[2])*c.px];let x=0,y=0,row=0;
  for(const c of[...cs].sort((a,b)=>dim(b)[1]-dim(a)[1])){const[w,h]=dim(c);if(x+w>this.tw){x=0;y+=row;row=0}if(y+h>this.th)throw Error('texture full '+this.id);c.uv=[x,y];x+=w;row=Math.max(row,h)}this.used=y+row;
  for(const c of cs)for(const[f,F]of Object.entries(FACES)){const[u,v,w,h]=this.rect(c,F);if(!w||!h)continue;const p=c.mat(f,w,h,this.r,c);for(let j=0;j<h;j++)for(let i=0;i<w;i++){const t=p(i,j),k=((c.uv[1]+v+j)*this.tw+c.uv[0]+u+i)*4;if(!t)continue;const[r,g,b,gl]=t;this.tex.set([r,g,b,255],k);if(gl)this.glow.set([r,g,b,255*gl],k)}}return this}
 quads(){const out=[],T={w:this.tw,h:this.th,d:this.tex,g:this.glow};for(const b of this.bones){if(this.hide?.(b.name))continue;const M=this.matrix(b);for(const c of b.cubes){const m=mul(M,mul(mul(tr(c.pivot),turn(c.rotation)),tr(c.pivot.map(v=>-v))));
  for(const F of Object.values(FACES)){const[u,v,w,h]=this.rect(c,F);if(!w||!h)continue;const p=F.c.map(q=>app(m,q.map((t,i)=>c.from[i]+t*c.size[i]+(t*2-1)*c.inflate))),o=app(m,[0,0,0]),n=app(m,F.n).map((t,i)=>t-o[i]);out.push({p,n,uv:[c.uv[0]+u,c.uv[1]+v,w,h],T,b:b.name})}}}
  // lib.mjs lists the corners of some faces the wrong way round
  return out.map(f=>{const[a,b,c]=f.p,u=b.map((v,i)=>v-a[i]),w=c.map((v,i)=>v-a[i]),n=[u[1]*w[2]-u[2]*w[1],u[2]*w[0]-u[0]*w[2],u[0]*w[1]-u[1]*w[0]];return n.reduce((k,v,i)=>k+v*f.n[i],0)>0?{...f,p:[f.p[1],f.p[0],f.p[3],f.p[2]]}:f})}
 faceUv(c){return Object.fromEntries(Object.entries(FACES).map(([f,F])=>{const[x,y,w,h]=this.rect(c,F),X=c.uv[0]+x,Y=c.uv[1]+y;return[f,f=='up'?[X+w,Y+h,X,Y]:f=='down'?[X+w,Y,X,Y+h]:[X,Y,X+w,Y+h]]}))}
 // A bone may be scaled by one number or by one for each axis.
 matrix(b){const P=this.pose?.[b.name]||{},s=P.s??1,k=Array.isArray(s)?s:[s,s,s],m=mul(mul(mul(tr(b.pivot.map((v,i)=>v+(P.p?.[i]||0))),turn(b.rotation.map((v,i)=>v+(P.r?.[i]||0)))),[k[0],0,0,0,0,k[1],0,0,0,0,k[2],0]),tr(b.pivot.map(v=>-v)));return b.parent?mul(this.matrix(this.bones.find(q=>q.name==b.parent)),m):m}
 sample(name,t){const o={};for(const[b,ch]of Object.entries(this.anims[name].keys)){o[b]={};for(const[c,ks]of Object.entries(ch)){const i=ks.findIndex(k=>k[0]>t),a=i<0?ks.at(-1):ks[Math.max(0,i-1)],z=i<0?a:ks[i],f=a==z?0:Math.max(0,(t-a[0])/(z[0]-a[0]));o[b][c]=a[1].map((v,k)=>v+(z[1][k]-v)*f)}}return o}
 // GeckoLib counts x the other way round, as Blockbench's files do. It reads the keys in the order of the file, and JavaScript
 // would put whole numbers first, so every time has a point
 gecko(){const n=v=>+v.toFixed(3)+0,C={r:['rotation',v=>[n(-v[0]),n(-v[1]),n(v[2])]],p:['position',v=>[n(-v[0]),n(v[1]),n(v[2])]],s:['scale',v=>v.map(n)]};
  return{format_version:'1.8.0',animations:Object.fromEntries(Object.entries(this.anims).map(([k,A])=>[k,{...(A.loop=='once'?{}:{loop:A.loop=='loop'?true:'hold_on_last_frame'}),animation_length:A.length,bones:Object.fromEntries(Object.entries(A.keys).map(([b,ch])=>[b,Object.fromEntries(Object.entries(ch).map(([c,ks])=>[C[c][0],Object.fromEntries(ks.map(([t,v])=>[t.toFixed(4).replace(/0{1,3}$/,''),{vector:C[c][1](v)}]))]))]))}])),geckolib_format_version:2}}
 /** Every face has its own place on the picture, as the picture has 2 texels to the unit. */
 geo(){const n=v=>+v.toFixed(4)+0,R=r=>[n(-r[0]),n(-r[1]),n(r[2])],uv=c=>{const u=this.faceUv(c);return Object.fromEntries(Object.entries(u).filter(([,[a,b,x,y]])=>x!=a&&y!=b).map(([f,[a,b,x,y]])=>[f,{uv:[a,b],uv_size:[x-a,y-b]}]))};
  return{format_version:'1.12.0','minecraft:geometry':[{description:{identifier:'geometry.'+this.id,texture_width:this.tw,texture_height:this.th,visible_bounds_width:10,visible_bounds_height:6,visible_bounds_offset:[0,2,0]},
   bones:this.bones.map(b=>({name:b.name,...(b.parent&&{parent:b.parent}),pivot:[n(-b.pivot[0]),b.pivot[1],b.pivot[2]],...(b.rotation.some(Boolean)&&{rotation:R(b.rotation)}),...(b.cubes.length&&{cubes:b.cubes.map(c=>({origin:[n(-(c.from[0]+c.size[0])),n(c.from[1]),n(c.from[2])],size:c.size,...(c.inflate&&{inflate:c.inflate}),...(c.rotation.some(Boolean)&&{pivot:[n(-c.pivot[0]),n(c.pivot[1]),n(c.pivot[2])],rotation:R(c.rotation)}),uv:uv(c)}))})}))}]}}
 bbmodel(){this.anims??={};const m=super.bbmodel(),F=new Map(this.bones.flatMap(b=>b.cubes).map(c=>[c.uv,c]));m.meta.box_uv=false;for(const e of m.elements){const c=F.get(e.uv_offset);e.box_uv=false;const u=this.faceUv(c);for(const[k,f]of Object.entries(e.faces))f.uv=u[k]}for(const a of m.animations)for(const b of Object.values(a.animators))for(const k of b.keyframes)if(k.channel=='scale'&&Array.isArray(k.data_points[0].x)){const[x,y,z]=k.data_points[0].x;k.data_points=[{x,y,z}]}return m}
 get count(){return this.bones.reduce((n,b)=>n+b.cubes.length,0)}
 /** Mean step between texels beside each other on every face, glow left out: like detail.py, which only knows box UV. */
 contrast(){let s=0,n=0;for(const b of this.bones)for(const c of b.cubes)for(const F of Object.values(FACES)){const[u,v,w,h]=this.rect(c,F);for(let j=0;j<h;j++)for(let i=0;i+1<w;i++){const k=((c.uv[1]+v+j)*this.tw+c.uv[0]+u+i)*4;if(!this.tex[k+3]||!this.tex[k+7]||this.glow[k+3]||this.glow[k+7])continue;s+=(Math.abs(this.tex[k]-this.tex[k+4])+Math.abs(this.tex[k+1]-this.tex[k+5])+Math.abs(this.tex[k+2]-this.tex[k+6]))/3;n++}}return+(s/n).toFixed(1)}}
/** Quads moved, turned round y (degrees) and scaled. */
export const place=(Q,[x,y,z],yaw=0,k=1)=>{const c=Math.cos(yaw*D),s=Math.sin(yaw*D),R=v=>[c*v[0]+s*v[2],v[1],-s*v[0]+c*v[2]];return Q.map(q=>({...q,p:q.p.map(v=>{const r=R(v);return[r[0]*k+x,r[1]*k+y,r[2]*k+z]}),n:R(q.n)}))};
// ---------------------------------------------------------------- pictures
export const view=(yaw,pitch)=>{const c=Math.cos(yaw*D),s=Math.sin(yaw*D),C=Math.cos(pitch*D),S=Math.sin(pitch*D);return([x,y,z])=>{const X=c*x+s*z,Z=-s*x+c*z;return[X,C*y-S*Z,S*y+C*Z]}};
/** cam: {yaw,pitch} with {eye,fov} for perspective or {scale,ox,oy} (screen place of the origin) for true scale.
 * solids: model quads. trans: see-through quads {p, tex:{w,h,d}, add, light}. env: a picture of the world from world.mjs. */
export function render(W,H,{cam,solids=[],trans=[],ghosts=[],mode='day',env,bg=[214,214,210],floor=!env,amb,shadow=mode=='day'}){
 const q=2,w=W*q,h=H*q,im=new Float32Array(w*h*3),z=new Float32Array(w*h).fill(-1e9),V=view(cam.yaw,cam.pitch),eye=cam.eye,f=eye&&h/2/Math.tan(cam.fov/2*D),sc=(cam.scale||1)*q;
 const P=v=>{if(!eye){const r=V(v);return[cam.ox*q+r[0]*sc,cam.oy*q-r[1]*sc,r[2],1]}const r=V([v[0]-eye[0],v[1]-eye[1],v[2]-eye[2]]),k=-r[2]>1?1/-r[2]:0;return[w/2+r[0]*f*k,h/2-r[1]*f*k,k*1000,k]};
 const sun=env?view(env.sun[0],env.sun[1]):view(cam.yaw+38,52);
 if(env){im.set(env.im);z.set(env.z)}else for(let i=0;i<w*h;i++)im.set(bg,i*3);
 const tri=(a,b,c,ww,hh,fn)=>{const d=(b[0]-a[0])*(c[1]-a[1])-(c[0]-a[0])*(b[1]-a[1]);if(Math.abs(d)<1e-6)return;const x0=Math.max(0,fl(Math.min(a[0],b[0],c[0]))),x1=Math.min(ww-1,Math.max(a[0],b[0],c[0]));
  for(let y=Math.max(0,fl(Math.min(a[1],b[1],c[1])));y<=Math.min(hh-1,Math.max(a[1],b[1],c[1]));y++)for(let x=x0;x<=x1;x++){const X=x+.5,Y=y+.5,e1=((X-a[0])*(c[1]-a[1])-(c[0]-a[0])*(Y-a[1]))/d,e2=((b[0]-a[0])*(Y-a[1])-(X-a[0])*(b[1]-a[1]))/d,e0=1-e1-e2;if(e0<0||e1<0||e2<0)continue;fn(y*ww+x,e0,e1,e2)}};
 const U=[[0,0],[1,0],[1,1],[0,1]],T=[[0,1,2],[0,2,3]];
 // the sun's own depth picture
 const N=1600;let lit=()=>1;
 if(shadow&&solids.length){const all=solids.flatMap(s=>s.p.map(sun)),lo=[0,1].map(i=>Math.min(...all.map(p=>p[i]))),k0=Math.min(4,(N-4)/Math.max(...[0,1].map(i=>all.reduce((m,p)=>Math.max(m,p[i]),-1e9)-lo[i]))),sm=new Float32Array(N*N).fill(-1e9),sp=p=>{const r=sun(p);return[(r[0]-lo[0])*k0+2,(r[1]-lo[1])*k0+2,r[2]]};
  for(const{p,uv,T:m}of solids){const s=p.map(sp);for(const t of T){const[a,b,c]=t.map(i=>s[i]),u=t.map(i=>U[i]);tri(a,b,c,N,N,(k,e0,e1,e2)=>{const tx=uv[0]+Math.min(uv[2]-1,(e0*u[0][0]+e1*u[1][0]+e2*u[2][0])*uv[2]|0),ty=uv[1]+Math.min(uv[3]-1,(e0*u[0][1]+e1*u[1][1]+e2*u[2][1])*uv[3]|0);if(m.d[(ty*m.w+tx)*4+3]<128)return;const d=e0*a[2]+e1*b[2]+e2*c[2];if(d>sm[k])sm[k]=d})}}
  lit=P=>{const r=sp(P),x=r[0]|0,y=r[1]|0;let n=0;for(const[i,j]of[[0,0],[1,0],[0,1],[-1,0],[0,-1]]){const X=x+i,Y=y+j;if(X<0||Y<0||X>=N||Y>=N||sm[Y*N+X]<r[2]+1)n++}return n/5};
  if(env){for(let i=0;i<w*h;i++)if(z[i]>0&&env.up[i]){const l=lit([env.pos[i*3],env.pos[i*3+1]+.1,env.pos[i*3+2]]);if(l<1)for(let k=0;k<3;k++)im[i*3+k]*=.62+.38*l}}
  else if(floor){const C=Math.cos(cam.yaw*D),S=Math.sin(cam.yaw*D),SP=Math.sin(cam.pitch*D);for(let y=0;y<h;y++){const v=(cam.oy*q-y)/sc,Z=-v/SP;if(Math.abs(Z)>400)continue;for(let x=0;x<w;x++){const X=(x-cam.ox*q)/sc,l=lit([C*X-S*Z,.05,S*X+C*Z]);if(l<1){const k=(y*w+x)*3;for(let i=0;i<3;i++)im[k+i]*=.74+.26*l}}}}}
 const A=amb||(mode=='night'?[.2,.21,.27]:mode=='cave'?[.42,.37,.31]:[.62,.62,.63]);
 for(const{p,n,uv,T:m}of solids){const c0=V(n),toEye=eye?n[0]*(eye[0]-p[0][0])+n[1]*(eye[1]-p[0][1])+n[2]*(eye[2]-p[0][2]):c0[2];if(toEye<=0)continue;const s=p.map(P);if(s.some(v=>!v[3]))continue;const nv=sun(n)[2],side=1-.16*Math.abs(n[0]);
  for(const t of T){const[a,b,c]=t.map(i=>s[i]),u=t.map(i=>U[i]),W3=t.map(i=>p[i]);tri(a,b,c,w,h,(k,e0,e1,e2)=>{const d=e0*a[2]+e1*b[2]+e2*c[2];if(d<=z[k])return;if(eye){const iw=e0*a[3]+e1*b[3]+e2*c[3];e0=e0*a[3]/iw;e1=e1*b[3]/iw;e2=e2*c[3]/iw}
   const tx=uv[0]+Math.min(uv[2]-1,(e0*u[0][0]+e1*u[1][0]+e2*u[2][0])*uv[2]|0),ty=uv[1]+Math.min(uv[3]-1,(e0*u[0][1]+e1*u[1][1]+e2*u[2][1])*uv[3]|0),o=(ty*m.w+tx)*4;if(m.d[o+3]<128)return;z[k]=d;const G=m.g?m.g[o+3]/255:0;
   let L=side*(1+.2*n[1]),S=0;if(mode=='day'&&nv>0)S=.46*nv*(shadow?lit([0,1,2].map(i=>e0*W3[0][i]+e1*W3[1][i]+e2*W3[2][i]+n[i]*.4)):1);
   for(let i=0;i<3;i++)im[k*3+i]=m.d[o+i]*((A[i]*L+S)*(1-G)+G*1.04)})}}
 // ghosts: only the nearest surface of the whole figure is seen, blended with what is behind it
 for(const{quads,tone,alpha}of ghosts){const gz=new Map();for(const{p,n,uv,T:m}of quads){const toEye=eye?n[0]*(eye[0]-p[0][0])+n[1]*(eye[1]-p[0][1])+n[2]*(eye[2]-p[0][2]):V(n)[2];if(toEye<=0)continue;const s=p.map(P);if(s.some(v=>!v[3]))continue;const L=.84+.2*n[1]-.14*Math.abs(n[0]);
   for(const t of T){const[a,b,c]=t.map(i=>s[i]),u=t.map(i=>U[i]),W3=t.map(i=>p[i]);tri(a,b,c,w,h,(k,e0,e1,e2)=>{const d=e0*a[2]+e1*b[2]+e2*c[2];if(d<=z[k]||gz.has(k)&&gz.get(k)[0]>=d)return;if(eye){const iw=e0*a[3]+e1*b[3]+e2*c[3];e0=e0*a[3]/iw;e1=e1*b[3]/iw;e2=e2*c[3]/iw}
    const W=[0,1,2].map(i=>e0*W3[0][i]+e1*W3[1][i]+e2*W3[2][i]-n[i]*.2),al=alpha(W);if(al<=0)return;const tx=uv[0]+Math.min(uv[2]-1,(e0*u[0][0]+e1*u[1][0]+e2*u[2][0])*uv[2]|0),ty=uv[1]+Math.min(uv[3]-1,(e0*u[0][1]+e1*u[1][1]+e2*u[2][1])*uv[3]|0),o=(ty*m.w+tx)*4;if(m.d[o+3]<128)return;
    gz.set(k,[d,...tone([m.d[o],m.d[o+1],m.d[o+2]],W).map(v=>v*L),al])})}}
  for(const[k,[d,r,g,b,a]]of gz){const c=[r,g,b];for(let i=0;i<3;i++)im[k*3+i]=im[k*3+i]*(1-a)+c[i]*a;z[k]=d}}
 // see-through things, far ones first
 const mid=s=>s.p.reduce((k,v)=>{const r=V(eye?[v[0]-eye[0],v[1]-eye[1],v[2]-eye[2]]:v);return k+r[2]},0)/s.p.length-(s.back||0);
 for(const s of trans.map(s=>[mid(s),s]).sort((a,b)=>a[0]-b[0]).map(s=>s[1])){const S=s.p.map(P);if(S.some(v=>!v[3]))continue;const m=s.tex,g=s.light??1,al=s.a??1;
  for(const t of T){const[a,b,c]=t.map(i=>S[i]),u=t.map(i=>U[i]);tri(a,b,c,w,h,(k,e0,e1,e2)=>{if(e0*a[2]+e1*b[2]+e2*c[2]<=z[k])return;if(eye){const iw=e0*a[3]+e1*b[3]+e2*c[3];e0=e0*a[3]/iw;e1=e1*b[3]/iw;e2=e2*c[3]/iw}
   const uv=s.uv||[0,0,m.w,m.h],tx=uv[0]+Math.min(uv[2]-1,(e0*u[0][0]+e1*u[1][0]+e2*u[2][0])*uv[2]|0),ty=uv[1]+Math.min(uv[3]-1,(e0*u[0][1]+e1*u[1][1]+e2*u[2][1])*uv[3]|0),o=(ty*m.w+tx)*4,q=m.d[o+3]/255*al;if(q<=.004)return;
   // a number of its own for each texel says how far it shines by itself; the rest takes the light of the world
   const G=m.g?m.g[ty*m.w+tx]:1;for(let i=0;i<3;i++){const l=G+(1-G)*(A[i]*(mode=='day'?1.4:1));im[k*3+i]=s.add?Math.min(255,im[k*3+i]+m.d[o+i]*q*g):im[k*3+i]*(1-q)+m.d[o+i]*l*q}})}}
 const o=new Uint8ClampedArray(W*H*4);for(let y=0;y<H;y++)for(let x=0;x<W;x++){const k=(y*W+x)*4;for(let i=0;i<3;i++){let s=0;for(let a=0;a<q;a++)for(let b=0;b<q;b++)s+=Math.min(255,im[((y*q+a)*w+x*q+b)*3+i]);o[k+i]=s/4}o[k+3]=255}return o}
export const extent=(Q,yaw,pitch)=>{const v=view(yaw,pitch),e=[1e9,-1e9,1e9,-1e9];for(const q of Q)for(const p of q.p){const r=v(p);e[0]=Math.min(e[0],r[0]);e[1]=Math.max(e[1],r[0]);e[2]=Math.min(e[2],r[1]);e[3]=Math.max(e[3],r[1])}return e};
export const canvas=(W,H,c=[222,223,218])=>{const o=new Uint8ClampedArray(W*H*4);for(let i=0;i<W*H;i++)o.set([...c,255],i*4);return o};
export const blit=(o,W,p,w,X,Y)=>{const h=p.length/4/w;for(let y=0;y<h;y++)o.set(p.subarray(y*w*4,(y+1)*w*4),((Y+y)*W+X)*4)};
export const save=(f,W,o)=>{fs.writeFileSync(f,png(W,o.length/4/W,o));console.log(f,W,o.length/4/W)};
// ---------------------------------------------------------------- a player of our own, 1.8 blocks, with a face
const SK=[196,150,120],HR=[64,44,36],SH=[72,96,92],TR=[70,62,66],BT=[44,38,38];
const FACE8=['HHHHHHHH','HHHHHHHH','HsssssHH','ssssssss','sWBssBWs','sssnnsss','sshmmhss','ssshhsss'];
const FK={H:HR,s:SK,W:[226,222,214],B:[52,62,70],n:[172,124,98],m:[132,84,74],h:[158,114,90]};
const cloth=(c,extra)=>(f,w,h,r)=>(x,y)=>{const e=extra?.(f,x,y,w,h);return[...sh(e||c,(.86+r()*.26)*(y==h-1?.8:1)),0]};
export const playerFace=(f,w,h,r)=>(x,y)=>{if(f=='north')return[...sh(FK[FACE8[y][x]],.97+r()*.06),0];const hair=f=='up'||f=='south'&&y<7||(f=='east'||f=='west')&&(y<4||(f=='east'?x>3:x<4)&&y<6);return[...sh(hair?HR:SK,.9+r()*.16),0]};
export function playerModel(){const m=new Fig('player',128,64,5),o={px:1};m.bone('root',null,[0,0,0]);const b=(n,p,q)=>m.bone(n,p,q);b('body','root',[0,12,0]);b('head','body',[0,24,0]);b('arm_r','body',[5,22,0]);b('arm_l','body',[-5,22,0]);b('leg_r','root',[2,12,0]);b('leg_l','root',[-2,12,0]);
 const leg=cloth(TR,(f,x,y)=>y>=8?BT:0),arm=cloth(SH,(f,x,y)=>y>=9?SK:y==8?BT:0),shirt=cloth(SH,(f,x,y,w)=>y==9?[96,72,48]:f=='north'&&y<2&&x>2&&x<5?SK:f=='north'&&(x==3)&&y<9?[56,76,74]:0);
 m.cube('body',[-4,12,-2],[8,12,4],shirt,o);m.cube('head',[-4,24,-4],[8,8,8],playerFace,o);m.cube('arm_r',[4,12,-2],[4,12,4],arm,o);m.cube('arm_l',[-8,12,-2],[4,12,4],arm,o);m.cube('leg_r',[0,0,-2],[4,12,4],leg,o);m.cube('leg_l',[-4,0,-2],[4,12,4],leg,o);return m.pack()}
export const PK=.9375;
