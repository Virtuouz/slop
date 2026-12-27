// Model space throughout. The King's crossed legs have neither parallel knees nor equal links.
// Keep each bone's original length and bend its knee towards its own side of the bow.
const {hypot,sqrt,atan2,PI,max,min}=Math;
export const sub=(a,b)=>a.map((v,i)=>v-b[i]), sum=(a,b)=>a.map((v,i)=>v+b[i]);
export const mul=(v,s)=>v.map(x=>x*s), mix=(a,b,u)=>sum(a,mul(sub(b,a),u));
const dot=(a,b)=>a.reduce((n,v,i)=>n+v*b[i],0), unit=v=>mul(v,1/hypot(...v));
const cross=([x,y,z],[a,b,c])=>[y*c-z*b,z*a-x*c,x*b-y*a];
export const at=(M,p)=>[0,4,8].map(i=>M[i]*p[0]+M[i+1]*p[1]+M[i+2]*p[2]+M[i+3]);
// Inverse of a parent's rotation and uniform scale, for a displacement.
function local(M,v){
 const k=M[0]**2+M[1]**2+M[2]**2;
 return [0,1,2].map(i=>(M[i]*v[0]+M[i+4]*v[1]+M[i+8]*v[2])/k)
}
const axes=[[1,0,0],[0,1,0],[0,0,1]];
function angles([[a,b,c],[,e,f],[,h,i]]){
 return [atan2(f,i),atan2(-c,hypot(a,b)),atan2(b,a)].map(x=>x*180/PI)
}
function turn(from,to){
 const a=unit(from),b=unit(to),axis=cross(a,b);
 return axes.map(v=>sum(sum(v,cross(axis,v)),mul(cross(axis,cross(axis,v)),1/(1+dot(a,b)))))
}

export function skeletonRig(m){
 m.pose=null;
 const bones=Object.fromEntries(m.bones.map(b=>[b.name,b])),points={},centres={};
 for(const q of m.quads())(points[q.b]??=[]).push(...q.p);
 for(const [n,v] of Object.entries(points)){
  centres[n]=mul(v.reduce(sum),1/v.length);
  points[n]=[...new Map(v.map(p=>[p.join(),p])).values()]
 }
 const matrix=n=>m.matrix(bones[n]),pivot=n=>bones[n].pivot;
 const centre=n=>at(matrix(n),centres[n]);
 const lowest=n=>{
  const M=matrix(n);let y=Infinity;
  for(const [x,h,z] of points[n])y=min(y,M[4]*x+M[5]*h+M[6]*z+M[7]);
  return y
 };
 function shift(n,offset){
  const parent=bones[n].parent,b=m.pose[n]??={};
  b.p=sum(b.p??[0,0,0],parent?local(matrix(parent),offset):offset)
 }
 // Match a moving antler tip to the nock in the bow's own frame.
 function string(n,antler,pull){
  const tip=pivot(n),bow=matrix('bow'),a=sub(pivot('arrow'),tip);
  const p=local(bow,sub(at(matrix(antler),tip),at(bow,tip)));
  const b=sum(sub(a,p),pull);
  m.pose[n]={p,r:angles(turn(a,b)),s:hypot(...b)/hypot(...a)}
 }
 function leg(n,lift,stride){
  const thigh='leg_'+n,shin=thigh+'_lower',foot=thigh+'_foot';
  const H=pivot(thigh),K=pivot(shin),A=pivot(foot);
  const h=at(matrix('body_mass'),H),a=sum(A,[0,lift+.14,stride]),d=sub(a,h),axis=unit(d);
  const upper=sub(K,H),lower=sub(A,K),u=dot(upper,upper),v=dot(lower,lower);
  const pole=n=='left'?[-1,0,-.4]:[1,0,-.24];
  const bend=unit(sub(pole,mul(axis,dot(pole,axis))));
  const reach=hypot(...d),along=(u-v+reach**2)/(2*reach);
  const k=sum(h,sum(mul(axis,along),mul(bend,sqrt(max(.5,u-along**2)))));
  m.pose[thigh]={p:sub(h,H),r:angles(turn(upper,sub(k,h)))};
  const T=matrix(thigh);
  m.pose[shin]={r:angles(turn(lower,sub(a,k)).map(x=>local(T,x)))};
  const S=matrix(shin);
  // A long stride can just outstretch the last link. Keep the sole flat even then.
  m.pose[foot]={p:local(S,sub(a,at(S,A))),r:angles(axes.map(x=>local(S,x)))}
 }
 return {bones,points,centres,centre,matrix,pivot,lowest,shift,string,leg}
}
