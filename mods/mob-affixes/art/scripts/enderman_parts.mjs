// What all six enderman looks are made of. No outline round any face: the only edge light falls from above.
// In these scripts +X is the mob's right, as in the game files.
import{sh,mix}from'./kit.mjs';
import{FACES}from'./lib.mjs';
import{V,VD,tear,solid}from'./enderman_lib.mjs';
export const HOT=[232,196,255];

const D=180/Math.PI;
/** Tight black skin over cords of sinew: ridges and grooves that wander down it, creased across, lit from above. */
const hide=(tone,ridge,groove,edge=1)=>(f,w,h,r)=>{const g=[...Array(w*h)].map(()=>r()),o=Math.floor(r()*4),bend=[...Array(h)].map((_,y)=>Math.floor((y+o*2)/5)),
  crease=[...Array(h)].map((_,y)=>y>0&&y<h-1&&(y+o*3)%7==0);
 return(x,y)=>{const c=(x+bend[y]+o)%4;let v=c==0?ridge:c==2?groove:tone;if(w<3)v=(x+(bend[y]&1))%2?tone:ridge;
  if(g[y*w+x]>.93)v=ridge;let k=.94+g[y*w+x]*.12;if(crease[y])k*=.55;else if(y>0&&crease[y-1])k*=1.35;if(y==h-1&&h>2)k*=.7;if(f=='down')k*=.6;
  const col=sh(v,k),lit=edge*(f=='up'?.5:y==0?.34:y==1&&h>4?.14:0);return lit?[...mix(col,[140,152,204],lit),Math.min(1,lit*1.3)]:[...col,0]}};
export const skin=hide([32,28,40],[54,47,66],[17,14,23]);
/** Cloth: folds of uneven width with deep shadows between, a loose violet thread here and there. */
const weave=(tone,edge=1)=>(f,w,h,r)=>{const g=[...Array(w*h)].map(()=>r()),o=Math.floor(r()*5),fold=[1.22,1,.7,.92,1.08],threads=[...Array(w)].map(()=>r()<.16);
 return(x,y)=>{const c=(x+o+(y>h*.55&&x%3==0?1:0))%5;let k=fold[c]*(.9+g[y*w+x]*.2);if(f=='down')k*=.6;
  if(threads[x]&&g[y*w+x]>.55&&y>h*.35)return[...VD,.55];const col=sh(tone,k),lit=edge*(f=='up'?.5:y==0?.34:y==1&&h>4?.14:0);
  return lit?[...mix(col,[140,152,204],lit),Math.min(1,lit*1.3)]:[...col,0]}};
export const cloth=weave([56,42,77]),lining=weave([28,20,45]);
/** The hanging ends of cloth: no edge light, or a strip reads as a row of slats. */
export const hem=weave([52,38,71],0),hemDeep=weave([27,19,43],0);
/** A faint cold sheen down one edge of shoulders, forearms and shins: hardly there by day, it gives the height away at night. */
export const sheen=(f,w,h,r)=>{const b=skin(f,w,h,r);return(x,y)=>f!='down'&&f!='up'&&x==0?[52,60,96,.55]:b(x,y)};
/** Ribs under the skin of the chest and flanks, the spine down the back. */
export const ribs=(f,w,h,r)=>{const b=skin(f,w,h,r);return(x,y)=>{const m=(w-1)/2,d=Math.abs(x-m);
 if(f=='north'){const yy=y-(d>2?1:0);if(d<.6)return y%2?b(x,y):[84,74,92,0];if(yy%3==1&&yy<h-1)return[100,88,104,0];if(yy%3==2)return[12,10,18,0]}
 if(f=='south'){if(d<1.1)return y%3==2?[16,13,21,0]:[112,100,110,0];if((y+(d>2?1:0))%3==1)return[68,60,77,0]}
 if((f=='east'||f=='west')&&(y+Math.floor(x/2))%3==1)return[82,72,90,0];return b(x,y)}};
/** Old bone, darker in its hollows. */
export const bonem=(f,w,h,r)=>{const g=[...Array(w*h)].map(()=>r());return(x,y)=>{let k=1-.3*((x+y*2)%3==2)+g[y*w+x]*.14;if(f=='down')k*=.6;return[...sh([128,116,112],k),.06]}};
/** Pale skin keeps a little light of its own, so it is seen at night. k: how pale. Tendons run along it, creased at the joints. */
export const pale=(k=1,glow=.4)=>(f,w,h,r)=>{const g=[...Array(w*h)].map(()=>r()),o=Math.floor(r()*3);return(x,y)=>{let s=(1.02-.16*y/Math.max(1,h)+g[y*w+x]*.06)*k;
 if(w>1)s*=[1.1,.98,.86][(x+o)%3];if(h>5&&y==2+o*2&&x<w-1)s*=.76;if(g[y*w+x]<.07)s*=.82;if(y==0)s*=1.1;
 if(f=='east'||f=='west')s*=.82;if(f=='down')s*=.6;return[...sh([184,176,192],s),glow*s]}};
/** A claw: dark at the root, bone at the point. */
export const tip=(f,w,h,r)=>(x,y)=>{const t=y/Math.max(1,h-1),c=mix([52,40,60],[206,192,178],t);return[...sh(c,w>1&&x==w-1?.7:1),.05+.18*t]};

// ---- what is painted on afterwards, on the packed texture
const put=(m,c,[u,v],x,y,col,glow)=>{const k=((c.uv[1]+v+y)*m.tw+c.uv[0]+u+x)*4;if(!m.tex[k+3])return false;m.tex.set([...col,255],k);m.glow.set(glow?[...col,255*glow]:[0,0,0,0],k);return true};
const cubesOf=(m,names)=>m.bones.flatMap(b=>b.cubes).filter(c=>names.test(c.name));
/** Cracks that run down and branch. share: of the faces that get one. col: [core, hot, deep] glows; dark cracks don't. */
export function veins(m,names,{share=.5,faces=['north'],glow=1,col=[V,HOT,VD],min=4,branch=.3,hot=.1}={}){
 for(const c of cubesOf(m,names))for(const f of faces){const[u,v,w,h]=FACES[f].r(...c.size);if(h<min||m.r()>share)continue;
  const run=(x,y,len,dir)=>{for(let i=0;i<len&&y<h;i++,y++){x=Math.max(0,Math.min(w-1,x));const k=(y+i)%5;
    // a crack is mostly deep in the wound; it only flares here and there
    const lit=m.r()<hot?1:k<2?0:2;put(m,c,[u,v],x,y,lit==1?col[1]:lit?col[2]:col[0],glow*(lit==2?.45:lit?1:.8));
    if(m.r()<.42){x+=dir;if(x>=0&&x<w)put(m,c,[u,v],x,y,col[2],glow*.6);if(m.r()<.4)dir=-dir}
    if(len>3&&m.r()<branch/2)run(x-dir,y+1,len>>1,-dir)}};
  run(Math.floor(m.r()*w),Math.floor(m.r()*h*.45),Math.floor(h*(.25+m.r()*.4)),m.r()<.5?-1:1)}}
/** The torn edge of the cloth glows where it has burnt: the lowest pixel left of each column, and sometimes the one above. */
export function burn(m,names,share=.5){for(const c of cubesOf(m,names))for(const f of['north','south','east','west']){const[u,v,w,h]=FACES[f].r(...c.size);
 for(let x=0;x<w;x++){if(m.r()>share)continue;let y=h-1;while(y>=0&&!m.tex[((c.uv[1]+v+y)*m.tw+c.uv[0]+u+x)*4+3])y--;if(y<0)continue;
  const hot=m.r()<.25;put(m,c,[u,v],x,y,hot?HOT:V,1);if(y>0&&m.r()<.55)put(m,c,[u,v],x,y-1,hot?V:VD,.8)}}}
/** A small piece that hangs in the air beside the body. */
export const shard=(m,bone,[x,y,z],size,rot,mat=skin)=>m.cube(bone,[x-size[0]/2,y-size[1]/2,z-size[2]/2],size,mat,{name:'shard',rot,pivot:[x,y,z]});

/** A piece of body from point a to point b, so that limbs, ribs and cloth can run any way. */
export function strut(m,bone,a,b,w,d,mat,name,over=.6){const v=b.map((q,i)=>q-a[i]),L=Math.hypot(...v),rx=Math.asin(-v[2]/L)*D,rz=Math.atan2(v[0],-v[1])*D,len=Math.max(1,Math.round(L+over));
 m.cube(bone,[a[0]-w/2,a[1]-len+over/2,a[2]-d/2],[w,len,d],mat,{name,pivot:a,rot:[rx,0,rz],inflate:(m.n=(m.n||0)+1)%5*.012})}
export const chain=(m,bone,points,widths,mat,name,depth,over)=>points.slice(1).forEach((p,i)=>strut(m,bone,points[i],p,widths[i],depth?depth[i]:widths[i],mat,name+'_'+i,over));

export const HERALD_CLOTH={ // name: [parent bone, which way it faces]
 mantle_front_right:['torso','front'],mantle_front_left:['torso','front'],mantle_back_right:['torso','back'],mantle_back_mid:['torso','back'],mantle_back_left:['torso','back'],
 mantle_side_right:['torso','side'],mantle_side_left:['torso','side'],waist_front_right:['body','front'],waist_front_left:['body','front'],
 waist_back_right:['body','back'],waist_back_left:['body','back'],waist_side_right:['body','side'],waist_side_left:['body','side']};
/** A torn strip of the shroud on its own bone: it swells out, hangs back in and drifts, narrowing as it goes.
 * len: its length, w: its width at the top, flare: how far it swells, drift: sideways at the end. */
export function drape(m,name,at,len,w,{flare=2,drift=0,mat=cloth}={}){const[par,dir]=HERALD_CLOTH[name],s=Math.sign(at[0])||1,[x,y,z]=at;
 m.bone(name,par,at);if(!len)return;
 const pts=[[0,0,0],[.52,.85,.3],[1,1,1]].map(([t,o,dr])=>dir=='side'?[x+s*flare*o,y-len*t,z+drift*dr]:[x+drift*dr,y-len*t,z+(dir=='front'?-1:1)*flare*o]);
 for(let i=0;i<2;i++){const wide=Math.round(w*(1-i*.08))-0,n='drape_'+name+(i?'_end':'_top');
  strut(m,name,pts[i],pts[i+1],dir=='side'?1:wide,dir=='side'?wide:1,i?(mat==lining?hemDeep:hem):mat,n,i?1.4:.4)}}
/** Tears the ends of the shroud. Call after pack(). */
export const fray=(m,depth=9)=>tear(m,/^drape_\w+_end$/,depth);

/** A face painted on the front of a head: soft shade only, no mouth, and black hollows with soft edges.
 * cx: the middle, y0: the chin, height: of the face. holes: [x, y above the chin, half width, half height]. */
export const face=({cx,y0,height,tone=[182,174,190],glow=.3,holes=[],cheeks=1,under=skin})=>(f,w,h,r,c)=>{const b=under(f,w,h,r,c),g=[...Array(w*h)].map(()=>r());
 const soft=(X,Y,x,y,rx,ry)=>Math.exp(-(((X-x)/rx)**2+((Y-y)/ry)**2));
 return(i,j)=>{if(f!='north'){const v=b(i,j);return f=='down'||f=='south'?v:[...mix(v.slice(0,3),sh(tone,.34),.6),v[3]]}
  const X=c.from[0]+w-i-.5-cx,Y=c.from[1]+h-j-.5-y0,t=Y/height;
  let k=1.02+g[j*w+i]*.03-.34*Math.min(1,(Math.abs(X)/4.8)**3)+.08*soft(X,Y,0,height*.86,3,2)-.12*Math.max(0,.3-t);
  k-=cheeks*(.34*soft(X,Y,-2.4,height*.27,1.1,height*.13)+.38*soft(X,Y,2.4,height*.25,1.1,height*.14));
  // how much of this pixel lies in a hollow, taken at nine places, so that the edges are uneven and soft
  let cover=0;for(const[x,y,rx,ry]of holes)for(const dx of[-.33,0,.33])for(const dy of[-.33,0,.33]){const n=Math.hypot((X+dx-x)/rx,(Y+dy-y)/ry);if(n<1)cover+=1/9;else k-=.035*Math.max(0,1.8-n)}
  cover=Math.min(1,cover);return[...mix(sh(tone,k),[8,5,14],cover),glow*Math.max(0,k)*(1-cover)]}};
/** A tiny pale point, far inside a hollow or looking over an edge. */
export const point=(m,bone,[x,y,z],c=[222,214,246],g=.9)=>m.cube(bone,[x-.5,y-.5,z-.5],[1,1,1],solid(c,g),{name:'point',inflate:-.2});
