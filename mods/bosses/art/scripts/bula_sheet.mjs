// Pictures of Bula: node bula_sheet.mjs <out folder> [sides night face globe sizes lineup ground]
// Further pictures: hands, lineup, ground, fine. For lineup: BULA_OTHERS=name=path.bbmodel,... (the other bosses to
// stand him beside).
import fs from'node:fs';import zlib from'node:zlib';
import{Bula,FACES,png,text,stack,row,add,sub,mul,dot,cross,unit}from'./bula_lib.mjs';
import{player}from'./ondine_lib.mjs';
import{bula}from'./bula.mjs';

/** Quads of one of our models: corners, normal and the picture's two corners. */
const own=m=>({quads:m.quads().map(q=>({p:q.p,n:q.n,t:[q.uv[0],q.uv[1],q.uv[0]+q.uv[2],q.uv[1]+q.uv[3]]})),tex:m.tex,glow:m.glow,tw:m.tw});
const unpng=b=>{let w,h,c=4,d=[];for(let i=8;i<b.length;){const n=b.readUInt32BE(i),t=b.toString('latin1',i+4,i+8),x=b.subarray(i+8,i+8+n);if(t=='IHDR'){w=x.readUInt32BE(0);h=x.readUInt32BE(4);c=x[9]==6?4:3}if(t=='IDAT')d.push(x);i+=n+12}
 const r=zlib.inflateSync(Buffer.concat(d)),s=w*c,o=Buffer.alloc(s*h);for(let y=0;y<h;y++){const f=r[y*(s+1)];for(let x=0;x<s;x++){const a=x>=c?o[y*s+x-c]:0,u=y?o[(y-1)*s+x]:0,q=x>=c&&y?o[(y-1)*s+x-c]:0;let v=r[y*(s+1)+1+x];if(f==1)v+=a;else if(f==2)v+=u;else if(f==3)v+=(a+u)>>1;else if(f==4){const P=a+u-q,A=Math.abs(P-a),B=Math.abs(P-u),C=Math.abs(P-q);v+=A<=B&&A<=C?a:B<=C?u:q}o[y*s+x]=v}}
 const out=new Uint8ClampedArray(w*h*4).fill(255);for(let i=0;i<w*h;i++)for(let j=0;j<c;j++)out[i*4+j]=o[i*c+j];return{w,h,out}};
/** A finished model from its .bbmodel file. */
function load(file){const d=JSON.parse(fs.readFileSync(file)),E=new Map(d.elements.map(e=>[e.uuid,e])),G=new Map((d.groups||[]).map(g=>[g.uuid,g])),m=new Bula('x',1,1,1),T=d.textures.map(t=>unpng(Buffer.from(t.source.split(',')[1],'base64')));
 const list=[],go=(node,parent)=>{if(typeof node=='string'){const e=E.get(node);if(e)list.push([e,parent]);return}const g={...G.get(node.uuid),...node},name=(g.name||'b')+m.bones.length;m.bone(name,parent,g.origin||[0,0,0],g.rotation||[0,0,0]);for(const c of g.children||[])go(c,name)};d.outliner.forEach(n=>go(n,null));
 const quads=[],kx=T[0].w/(d.resolution?.width||T[0].w),ky=T[0].h/(d.resolution?.height||T[0].h);
 for(const[e,parent]of list){if(e.visibility===false)continue;const M=m.matrix({name:' ',parent,pivot:e.origin||[0,0,0],rotation:e.rotation||[0,0,0]}),at=v=>[0,1,2].map(i=>M[i*4]*v[0]+M[i*4+1]*v[1]+M[i*4+2]*v[2]+M[i*4+3]),o=at([0,0,0]),I=e.inflate||0,size=e.to.map((v,i)=>v-e.from[i]);
  for(const[f,F]of Object.entries(FACES)){const face=e.faces?.[f];if(!face||!face.uv)continue;let[a,b,c,h]=face.uv;if(a==c||b==h)continue;if(f=='up')[a,b,c,h]=[c,h,a,b];else if(f=='down')[a,c]=[c,a];
   quads.push({p:F.c.map(q=>at(q.map((t,i)=>e.from[i]+t*size[i]+(t*2-1)*I))),n:sub(at(F.n),o),t:[a*kx,b*ky,c*kx,h*ky]})}}
 return{quads,tex:T[0].out,glow:T[1]?.out||new Uint8ClampedArray(T[0].w*T[0].h*4),tw:T[0].w}}

const DAY={sky:[[150,176,208],[96,132,190]],floor:[[82,104,62],[74,96,56]]},STUDIO={sky:[[98,104,116],[86,92,104]],floor:[[70,72,70],[66,68,66]]},NIGHT={sky:[[16,17,28],[7,8,16]],floor:[[12,14,12],[10,12,10]],dark:true};
/** items: {o, at: [x,y,z], k: size, turn}. view: {yaw, pitch, target, scale} flat, or {eye, look, fov} with depth. */
function render(items,W,H,view,env=STUDIO){const q=2,w=W*q,h=H*q,z=new Float32Array(w*h).fill(-1e30),im=new Float32Array(w*h*3);
 let eye,fwd,f=0,scale=0;const R=Math.PI/180;
 if(view.eye){eye=view.eye;fwd=unit(sub(view.look,eye));f=h/2/Math.tan((view.fov||70)*R/2)}else{const a=view.yaw*R,p=(view.pitch||0)*R,d=[Math.sin(a)*Math.cos(p),Math.sin(p),-Math.cos(a)*Math.cos(p)];eye=add(view.target,mul(d,2000));fwd=mul(d,-1);scale=view.scale*q}
 const right=unit(cross(fwd,[0,1,0])),up=cross(right,fwd);
 for(let y=0;y<h;y++)for(let x=0;x<w;x++){const sx=(x+.5-w/2),sy=(h/2-y-.5);let col=env.sky[0].map((v,i)=>v+(env.sky[1][i]-v)*(1-y/h));
  const dir=f?add(add(mul(fwd,f),mul(right,sx)),mul(up,sy)):fwd,from=f?eye:add(add(eye,mul(right,sx/scale)),mul(up,sy/scale));
  if(dir[1]<-1e-6){const t=-from[1]/dir[1];if(t>0){const X=from[0]+dir[0]*t,Z=from[2]+dir[2]*t,d=dot(sub([X,0,Z],eye),fwd);col=env.floor[(Math.floor(X/16)+Math.floor(Z/16))&1];z[y*w+x]=f?1/d:-d}}
  im.set(col,(y*w+x)*3)}
 const L=unit([-.35,.75,-.55]);
 for(const{o,at=[0,0,0],k=1,turn=0}of items){const c=Math.cos(turn*R),s=Math.sin(turn*R),rot=v=>[c*v[0]+s*v[2],v[1],-s*v[0]+c*v[2]];
  for(const Q of o.quads){const P=Q.p.map(v=>add(mul(rot(v),k),at)),n=unit(rot(Q.n));const toEye=f?sub(eye,P[0]):mul(fwd,-1);if(dot(n,toEye)<=0)continue;
   const S=P.map(v=>{const r=sub(v,eye),d=dot(r,fwd);if(f){if(d<2)return null;return[w/2+dot(r,right)*f/d,h/2-dot(r,up)*f/d,1/d]}return[w/2+dot(r,right)*scale,h/2-dot(r,up)*scale,-d]});if(S.includes(null))continue;
   const li=env.dark?.2+.14*Math.max(0,dot(n,L)):.56+.6*Math.max(0,dot(n,L)),t=Q.t,umin=Math.min(t[0],t[2]),umax=Math.max(t[0],t[2])-1,vmin=Math.min(t[1],t[3]),vmax=Math.max(t[1],t[3])-1,U=[[0,0],[1,0],[1,1],[0,1]];
   for(const tri of[[0,1,2],[0,2,3]]){const[a,b,cc]=tri.map(i=>S[i]),[ua,ub,uc]=tri.map(i=>U[i]),D=(b[0]-a[0])*(cc[1]-a[1])-(cc[0]-a[0])*(b[1]-a[1]);if(Math.abs(D)<1e-6)continue;
    for(let y=Math.max(0,Math.floor(Math.min(a[1],b[1],cc[1])));y<=Math.min(h-1,Math.max(a[1],b[1],cc[1]));y++)for(let x=Math.max(0,Math.floor(Math.min(a[0],b[0],cc[0])));x<=Math.min(w-1,Math.max(a[0],b[0],cc[0]));x++){
     const X=x+.5,Y=y+.5,e1=((X-a[0])*(cc[1]-a[1])-(cc[0]-a[0])*(Y-a[1]))/D,e2=((b[0]-a[0])*(Y-a[1])-(X-a[0])*(b[1]-a[1]))/D,e0=1-e1-e2;if(e0<-1e-6||e1<-1e-6||e2<-1e-6)continue;
     const d=e0*a[2]+e1*b[2]+e2*cc[2],i=y*w+x;if(d<=z[i])continue;
     const g0=f?e0*a[2]/d:e0,g1=f?e1*b[2]/d:e1,g2=f?e2*cc[2]/d:e2,gu=g0*ua[0]+g1*ub[0]+g2*uc[0],gv=g0*ua[1]+g1*ub[1]+g2*uc[1];
     const tx=Math.max(umin,Math.min(umax,Math.floor(t[0]+gu*(t[2]-t[0])))),ty=Math.max(vmin,Math.min(vmax,Math.floor(t[1]+gv*(t[3]-t[1])))),u=(Math.floor(ty)*o.tw+Math.floor(tx))*4;if(o.tex[u+3]<128)continue;z[i]=d;const lit=o.glow[u+3]>127;
     for(let j=0;j<3;j++)im[i*3+j]=lit?o.glow[u+j]*1.04:o.tex[u+j]*li}}}}
 const out=new Uint8ClampedArray(W*H*4);for(let y=0;y<H;y++)for(let x=0;x<W;x++){const k=(y*W+x)*4;for(let i=0;i<3;i++){let s=0;for(let a=0;a<q;a++)for(let b=0;b<q;b++)s+=im[((y*q+a)*w+x*q+b)*3+i];out[k+i]=s/(q*q)}out[k+3]=255}return out}

const dir=(process.argv[2]||'.')+'/',only=process.argv.slice(3),want=n=>!only.length||only.includes(n);
const M=bula(),B=own(M),man=own(player());
const label=(o,W,H,s,size=2)=>{if(s)text(o,W,s,W/2,H-6-size*6,size);return{o,W}};
const flat=(yaw,title,{W=760,H=860,pitch=0,scale=4.5,target=[0,81,0],env=STUDIO,items=[{o:B}]}={})=>label(render(items,W,H,{yaw,pitch,scale,target},env),W,H,title);
const save=(n,W,rows)=>{stack(dir+'bula_'+n+'.png',W,rows);console.log(n)};
const beside=[{o:B},{o:man,at:[70,0,-40]}];

if(want('front'))save('front',1100,[flat(0,'FRONT. THE SMALL FIGURE IS A PLAYER.',{W:1100,H:1300,scale:7,target:[0,80,0],items:beside}).o]);
if(want('sides'))save('sides',2280,[row([flat(0,'FRONT'),flat(90,'HIS RIGHT SIDE'),flat(-90,'HIS LEFT SIDE')]),row([flat(180,'BACK'),flat(35,'THREE QUARTER',{pitch:6}),flat(-35,'THREE QUARTER',{pitch:6})])]);
if(want('night'))save('night',2280,[row([flat(0,'FRONT, AT NIGHT',{env:NIGHT}),flat(35,'THREE QUARTER, AT NIGHT',{env:NIGHT,pitch:6}),flat(180,'BACK, AT NIGHT',{env:NIGHT})])]);
const close=(cx,cy,z,yaw,scale,title,W,H,env=STUDIO,pitch=0)=>flat(yaw,title,{W,H,scale,target:[cx,cy,z],env,pitch});
const at=(x,y)=>[(370-x)/6.575,(1058-y)/6.575];
if(want('face'))save('face',2100,[row([close(...at(370,170),-5,0,19,'FRONT',700,800),close(...at(370,170),-5,32,19,'THREE QUARTER',700,800),close(...at(370,190),-5,0,19,'AT NIGHT',700,800,NIGHT)]),
 row([close(...at(370,150),0,0,8.5,'HEAD, HORNS AND ANTLERS',1050,720),close(...at(370,150),0,75,8.5,'FROM THE SIDE',1050,720)])]);
if(want('globe'))save('globe',2100,[row([close(...at(368,628),-22,0,30,'THE STOLEN SPIRIT',700,700),close(...at(368,628),-22,30,30,'THREE QUARTER',700,700),close(...at(368,628),-22,0,30,'AT NIGHT',700,700,NIGHT)]),
 row([close(...at(372,460),-14,0,10.5,'BOOK, FISH, SKULLS, GLOBE',1050,900),close(...at(372,460),-14,-30,10.5,'THREE QUARTER',1050,900)])]);
if(want('hands'))save('hands',2100,[row([close(...at(150,300),-4,0,13,'HIS RIGHT: STONE, MOON, BLOSSOM',700,1050),close(...at(610,300),-7,0,13,'HIS LEFT: SHELL, STAFF, SUN',700,1050),close(...at(370,800),-25,0,9,'HORSES, CLOUD AND FEET',700,1050)])]);
const others=(process.env.BULA_OTHERS||'').split(',').filter(Boolean).map(s=>{const[name,p]=s.split('=');return{name,o:load(p)}});
const span=o=>{const X=o.quads.flatMap(q=>q.p.map(p=>p[0])),Y=o.quads.flatMap(q=>q.p.map(p=>p[1]));return{x0:Math.min(...X),x1:Math.max(...X),h:Math.max(...Y)}};
/** Models side by side on one ground line, each named with its height. */
function line(list,W,H,scale,env=STUDIO,yaw=0){let x=30/scale;const items=[],tags=[];for(const e of list){const s=span(e.o),k=e.k||1,wd=(s.x1-s.x0)*k;
  // seen from the front his +x is on the left
  items.push({o:e.o,k,at:[W/scale/2-x-s.x1*k,0,0]});tags.push([e.name+(e.o==man?'':' '+(s.h*k/16).toFixed(1)),(x+wd/2)*scale]);x+=wd+(e.gap??14)}
 const o=render(items,W,H,{yaw,pitch:0,scale,target:[0,(H/2-44)/scale,0]},env);for(const[n,c]of tags)text(o,W,n,c,H-22,2);return{o,W}}
if(want('sizes'))save('sizes',2600,[line([7,10,14,20].flatMap(n=>[{name:'PLAYER',o:man,gap:6},{name:'BULA',o:B,k:n/10,gap:30}]),2600,1180,3.2).o,line([7,10,14,20].flatMap(n=>[{name:'PLAYER',o:man,gap:6},{name:'BULA',o:B,k:n/10,gap:30}]),2600,1180,3.2,NIGHT).o]);
if(want('lineup')&&others.length){const all=[{name:'PLAYER',o:man},...others.map(e=>({name:e.name,o:e.o})),{name:'BULA',o:B}];
 const total=all.reduce((n,e)=>n+span(e.o).x1-span(e.o).x0+14,0),top=Math.max(...all.map(e=>span(e.o).h)),W=2400,scale=(W-60)/total,H=Math.ceil(top*scale+80);
 save('lineup',W,[line(all,W,H,scale).o,line(all,W,H,scale,NIGHT).o])}
// from a standing player's eyes; distances are from the nearest part of him
const front=Math.max(...B.quads.flatMap(q=>q.p.map(p=>-p[2])));
function ground(k,d,env,title,o=B,lookY=.55){const W=1280,H=720,z=-(front*k+d*16),top=161*k,y=Math.min(26+(d*16+front*k)*1.1,top*lookY);
 return label(render([{o,k},{o:man,at:[62*k+10,0,-22*k]}],W,H,{eye:[0,26,z],look:[0,y,-8*k],fov:70},env),W,H,title)}
if(want('ground'))for(const n of[10,20]){const k=n/10;
 save('ground_'+n+'_tall',2560,[[5,15],[40,80]].map(ds=>row(ds.map(d=>ground(k,d,DAY,'BULA '+n+' TALL, '+d+' BLOCKS AWAY')))).concat([row([ground(k,15,NIGHT,'15 BLOCKS, AT NIGHT'),ground(k,40,NIGHT,'40 BLOCKS, AT NIGHT')])]))}
if(want('fine')){const F=own(bula({fine:2}));
 save('fine_at_20',2560,[[[B,'AS IT IS'],[F,'TWICE AS FINE']],[[B,'AS IT IS, FROM THE GROUND'],[F,'TWICE AS FINE, FROM THE GROUND']]].map((pair,i)=>row(pair.map(([o,t])=>i?ground(2,3,DAY,t,o,.3):flat(0,t,{W:1280,H:900,scale:9,target:[0,108,0],items:[{o,k:2}]})))))}
