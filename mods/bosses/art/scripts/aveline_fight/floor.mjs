// What her blows leave on the floor.
import {add,mul,mix} from './math.mjs';
import {turn} from './actor.mjs';

const hash=n=>{const s=Math.sin(n*127.1+11.7)*43758.547;return s-Math.floor(s)};
/** A tear along a line, narrow at both ends: rows of [x, z, when, half width]. */
export const slit=(a,b,when,takes,wide,parts=9)=>Array.from({length:parts+1},(_,i)=>{
 const k=i/parts,p=mix(a,b,k);
 return [p[0]+(hash(i+wide)-.5)*wide*.8,p[1],when+takes*k,Math.max(.15,wide*Math.sin(Math.PI*Math.min(1,.12+.88*k))**.7)]});
/** Loose stones round a place: [x, z, when, right, up, back, size]. */
export const chips=(n,[x,z],when,speed,size,seed)=>Array.from({length:n},(_,i)=>{
 const h=k=>hash(seed+i*7.3+k),a=(i+h(1))/n*2*Math.PI,v=speed*(.5+.7*h(2));
 return [x+4*Math.sin(a),z+4*Math.cos(a),when+.5*h(3),v*Math.sin(a),1.6+2.2*h(4),v*Math.cos(a),size*(.5+.8*h(5))]});

export function placed([x,y,z,a,b,c,d],p){
 const v=[a,b,c],cross=([a,b,c],[x,y,z])=>[b*z-c*y,c*x-a*z,a*y-b*x],t=mul(cross(v,p),2);
 return add([x,y,z],add(p,add(mul(t,d),cross(v,t))))}

/** The furrow where the blade really was in the floor, and the stones it throws out ahead. */
export function ploughed(take,corners,[from,to],yaw=0){
 const round=([x,z,when,right,up,back,size],[X,Z])=>{const a=turn([x-X,0,z-Z],yaw),v=turn([right,0,back],yaw);return [X+a[0],Z+a[2],when,v[0],up,v[2],size]};
 const line=[],stones=[];let last;
 for(let i=Math.round(from*12);i<=to*12;i++){
  const low=corners.map(p=>placed(take.blade[i].pose,p)).reduce((a,q)=>q[1]<a[1]?q:a);
  if(low[1]>.4||last&&Math.hypot(low[0]-last[0],low[2]-last[2])<2.6)continue;
  last=low;const n=line.length;
  line.push([low[0]+(hash(n+77)-.5)*1.6,low[2],i/12,3+1.5*hash(n+50)]);
  for(let k=0;k<2;k++){const h=j=>hash(n*9.1+k*3.7+j),side=k?1:-1;
   stones.push(round([low[0]+side*3,low[2],i/12+.3*h(1),side*(.5+1.6*h(2)),1.8+2.6*h(3),-1.2-2.6*h(4),1.4+2.4*h(5)],[low[0],low[2]]))}}
 const end=line.at(-1);end[3]=.4;
 // It comes out: the last of the floor goes on without it, along the same line.
 for(let k=0;k<12;k++){const h=j=>hash(k*5.3+j+200);
  stones.push(round([end[0]+(h(1)-.5)*7,end[1]+3*h(6),end[2]-.3+.7*h(2),(h(3)-.5)*2.4,2.8+3*h(4),-3-4.5*h(5),1.8+3*h(7)**2],end))}
 return {line,stones}}

/** A shallow groove where the blade only grinds; `steady` keeps to one point of it on a long way. */
export function groove(take,corners,[from,to,steady]){
 const line=[];let same;
 for(let i=Math.round(from*12);i<=to*12;i+=4){
  const all=corners.map(p=>placed(take.blade[i].pose,p));
  same??=all.reduce((a,q,k)=>q[1]<all[a][1]?k:a,0);
  const low=steady?all[same]:all.reduce((a,q)=>q[1]<a[1]?q:a);
  if(line.length&&Math.hypot(low[0]-line.at(-1)[0],low[2]-line.at(-1)[1])<2)continue;
  line.push([low[0],low[2],i/12,.5+.5*hash(line.length+9)])}
 line.at(-1)[3]=.1;return line}
/** Chips off the floor along the blade's way, thrown on the way it goes. */
export function sprayed(take,corners,[from,to]){
 const stones=[];let last;
 for(let i=Math.round(from*12);i<=to*12;i+=5){
  const low=corners.map(p=>placed(take.blade[i].pose,p)).reduce((a,q)=>q[1]<a[1]?q:a);
  if(last){const way=mul(add(low,mul(last,-1)),12/5),h=j=>hash(i*3.1+j),v=.16+.16*h(1);
   stones.push([low[0],low[2],i/12,way[0]*v+(h(2)-.5)*1.4,1+1.8*h(3),way[2]*v+(h(4)-.5)*1.4,.9+1.5*h(5)**2])}
  last=low}
 return stones}
/** What the talons tear: each its own line towards her. */
export const scratched=(take,at,yaw=0)=>take.talons.map((track,k)=>{
 const [x,,z]=track[Math.round(at*12)].pose;
 const a=turn([-.6,0,-5],yaw),b=turn([(k-1.5)*.7,0,9+3*hash(k+at)],yaw);
 return slit([x+a[0],z+a[2]],[x+b[0],z+b[2]],at-.1,.5,1.1,6)});

