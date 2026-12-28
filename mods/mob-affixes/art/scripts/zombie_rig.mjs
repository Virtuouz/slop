// The zombie bosses face -Z. Solve at the hand or toe, including the part of the
// stride where the mob moves over it. The game lays seg_4 onwards along a trail.
export const sides = [['right',1],['left',-1]];
export const add = (a,b,k=1) => a.map((x,i)=>x+k*b[i]);
export const sub = (a,b) => add(a,b,-1);
const dot = (a,b) => a.reduce((s,x,i)=>s+x*b[i],0);
const unit = a => a.map(x=>x/Math.hypot(...a));
const cross = ([x,y,z],[u,v,w]) => [y*w-z*v,z*u-x*w,x*v-y*u];
const axes = [[1,0,0],[0,1,0],[0,0,1]];
const column = (M,i) => [M[i],M[i+4],M[i+8]];
const inv = (M,v) => [0,1,2].map(i=>dot(column(M,i),v));
export const point = (M,p) => [0,4,8].map(i=>M[i]*p[0]+M[i+1]*p[1]+M[i+2]*p[2]+M[i+3]);
const angles = ([x,y,z]) => [Math.atan2(y[2],z[2]),Math.asin(Math.max(-1,Math.min(1,-x[2]))),
 Math.atan2(x[1],x[0])].map(v=>v*180/Math.PI);

// Minimum rotation that takes one direction to another (Rodrigues).
function swing(a,b) {
 const u=unit(a),v=unit(b),w=cross(u,v);
 return angles(axes.map(e=>add(add(e,cross(w,e)),cross(w,cross(w,e)),1/(1+dot(u,v)))));
}

// Cache the actual corners, including each cube's own rotation about its pivot.
export function rig(m) {
 const bones=new Map(m.bones.map(b=>[b.name,b]));
 const matrix=n=>m.matrix(bones.get(n)),pivot=n=>bones.get(n).pivot;
 const corners=new Map();
 for(const b of m.bones) {
  const obj=Object.create(m);
  obj.pose=null;
  obj.bones=[{...b,rotation:[0,0,0],parent:null}];
  const pts=obj.quads().flatMap(q=>q.p);
  corners.set(b.name,[...new Map(pts.map(p=>[p.join(),p])).values()]);
 }
 function bottom(n) {
  const M=matrix(n);
  let y=Infinity;
  for(const p of corners.get(n)) y=Math.min(y,M[4]*p[0]+M[5]*p[1]+M[6]*p[2]+M[7]);
  return y;
 }
 function shift(n,delta) {
  const ch=m.pose[n]??={};
  ch.p=add(ch.p??[0,0,0],inv(matrix(bones.get(n).parent),delta));
 }
 // Solve the triangle in the frame of the shoulder. The pole is on the
 // outside of the body so an elbow never takes a shortcut across the chest.
 function reach(up,low,tip,target,pole) {
  const a=pivot(up),b=pivot(low),M=matrix(bones.get(up).parent);
  const d=inv(M,sub(target,point(M,a))),u=unit(d);
  const l=Math.hypot(...sub(b,a)),r=Math.hypot(...sub(tip,b));
  const h=Math.max(Math.abs(l-r)+.1,Math.min(l+r-.1,Math.hypot(...d)));
  const along=(l*l+h*h-r*r)/(2*h),height=Math.sqrt(Math.max(0,l*l-along*along));
  const p=inv(M,pole),out=unit(add(p,u,-dot(p,u)));
  const elbow=add(out.map(x=>x*height),u,along);
  m.pose[up]={r:swing(sub(b,a),elbow)};
  const F=matrix(up);
  m.pose[low]={r:swing(sub(tip,b),inv(F,sub(target,point(F,b))))};
 }
 // A palm or a link can stay level as its forearm turns.
 function world(n,pitch=0,yaw=0) {
  const M=matrix(bones.get(n).parent);
  const a=pitch*Math.PI/180,b=yaw*Math.PI/180;
  const x=[Math.cos(b),0,-Math.sin(b)],z=[Math.sin(b)*Math.cos(a),-Math.sin(a),Math.cos(b)*Math.cos(a)];
  m.pose[n]={r:angles([x,cross(z,x),z].map(v=>inv(M,v)))};
 }
 return {m,bones,matrix,pivot,corners,bottom,shift,reach,world};
}

export function straight(m,fn) {
 const path=m.bones.filter(b=>/^seg_([4-9]|1[01])$/.test(b.name));
 const rest=path.map(b=>b.rotation);
 for(const b of path)b.rotation=[0,0,0];
 try{return fn()}finally{path.forEach((b,i)=>b.rotation=rest[i]);m.pose=null}
}

export function supports(r,grave) {
 if(!grave)return sides.map(([n,s])=>({name:'palm_'+n,tip:r.pivot('palm_'+n),s,i:0}));
 const feet=[];
 for(const b of r.m.bones){
  const q=b.name.match(/^seg_(\d+)_(arm|leg)_(left|right)$/)||b.name.match(/^()(leg)_(left|right)$/);
  if(!q)continue;
  const name=r.m.bones.find(c=>c.parent==b.name).name;
  const points=r.corners.get(name),M=r.matrix(name),min=r.bottom(name);
  const sole=points.filter(p=>point(M,p)[1]<min+.4);
  const tip=[0,1,2].map(i=>sole.reduce((x,p)=>x+p[i],0)/sole.length);
  feet.push({name,up:b.name,tip,rest:point(M,tip),s:q[3]=='right'?1:-1,i:+q[1]||3});
 }
 return feet;
}
