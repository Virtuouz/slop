// Three rough body plans for the fever moth: few boxes, flat colors.
import{Cut,stone}from'./fever_moth_lib.mjs';
const flat=c=>stone(c,c.map(v=>v*.92),{edge:.85});
const BODY=flat([96,58,108]),FUR=flat([170,156,170]),WING=flat([122,74,128]),WING2=flat([112,118,56]),TAIL=flat([70,44,84]),MAW=flat([168,188,60]),PALE=flat([214,204,168]);
function kit(id){const m=new Cut(id,512,512,5);m.bone('root',null,[0,0,0]);
 const c=(f,s,mat,rot,pivot)=>m.cube('root',f,s,mat,{rot,pivot}),bar=(a,b,t,mat)=>{const d=b.map((v,i)=>v-a[i]),l=Math.hypot(...d),h=Math.max(1,Math.round(l)),mid=a.map((v,i)=>(v+b[i])/2);
  c([mid[0]-t/2,mid[1]-h/2,mid[2]-t/2],[t,h,t],mat,[Math.asin(d[2]/l)*180/Math.PI,0,Math.atan2(-d[0],d[1])*180/Math.PI])},
  chain=(pts,t0,t1,mat)=>{for(let i=1;i<pts.length;i++)bar(pts[i-1],pts[i],Math.round(t0+(t1-t0)*i/pts.length),mat)},
  // a flat wing from an outline, in the plane facing the player
  wing=(out,sx,sy,z,s,mat,ry=0)=>{const us=out.map(p=>p[0]),vs=out.map(p=>p[1]),u1=Math.max(...us),v0=Math.min(...vs),h=Math.max(...vs)-v0;
   const inside=(x,y)=>{let k=false;for(let i=0,j=out.length-1;i<out.length;j=i++){const[a,b]=out[i],[e,d]=out[j];if(b>y!=d>y&&x<(e-a)*(y-b)/(d-b)+a)k=!k}return k};
   c([s>0?sx:sx-u1,sy+v0,z],[u1,h,0],(f,W,H,r,q)=>{const p=mat(f,W,H,r,q);return(x,y)=>{const X=f=='north'?q.from[0]+W-x-.5:q.from[0]+x+.5;return inside(s*(X-sx),q.from[1]+H-y-.5-sy)?p(x,y):null}},[0,-s*ry,0],[sx,sy,z])};
 const woman=(x,y,z,lean=0)=>{c([x-5,y,z-3],[10,9,7],BODY,[lean,0,0],[x,y,z]);c([x-7,y+7,z-4],[14,5,9],FUR,[lean,0,0],[x,y,z]);c([x-4,y+12,z-4-lean*.2],[8,8,8],BODY);
  for(const s of[-1,1]){bar([x+s*3,y+19,z-lean*.2],[x+s*9,y+32,z-lean*.2],2,PALE);bar([x+s*7,y+9,z],[x+s*11,y,z-2],3,BODY);bar([x+s*11,y,z-2],[x+s*12,y-9,z-9],3,PALE)}
  c([x-5,y-8,z-3],[10,8,7],BODY);for(const s of[-1,1]){bar([x+s*3,y-7,z],[x+s*4,y-18,z-7],4,BODY);bar([x+s*4,y-18,z-7],[x+s*4,y-32,z],3,PALE)}};
 const head=(a,dir)=>{const b=a.map((v,i)=>v+dir[i]*13);bar(a,b,14,TAIL);const u=dir[1]*dir[1]>.8?[0,0,1]:[0,1,0];for(const[s,t]of[[1,0],[-1,0],[0,1],[0,-1]]){const off=[s*7,u[1]*t*7,u[2]*t*7];bar(b.map((v,i)=>v+off[i]),b.map((v,i)=>v+off[i]*1.35+dir[i]*11),4,TAIL)}
  c(b.map((v,i)=>v+dir[i]*1-5),[10,10,10],MAW)};
 return{m,c,bar,chain,wing,woman,head}}
const FORE=[[0,-3],[15,16],[45,31],[54,32],[50,10],[31,-7],[3,-8]],HIND=[[0,3],[26,3],[34,-6],[23,-19],[34,-46],[29,-47],[14,-21],[0,-10]];
export function ideas(){
 // A: upright, the grub tail arches over her shoulder
 const a=kit('a');a.woman(0,42,0);for(const s of[-1,1]){a.wing(FORE,s*4,49,6,s,WING,10);a.wing(HIND,s*4,44,7,s,WING2,10)}
 const at=[[0,35,4],[5,31,15],[12,35,26],[18,46,29],[20,58,26],[20,70,19],[19,77,8],[18,77,-4]];a.chain(at,9,10,TAIL);a.head(at.at(-1),[0,-.5,-.87]);
 // B: she hangs from four tall narrow blades of wing, and the tail trails on the ground before her like a serpent
 const b=kit('b');b.woman(-10,58,4);for(const s of[-1,1]){b.wing([[0,0],[10,20],[20,50],[28,54],[24,30],[12,2]],-10+s*4,64,10,s,WING,14);b.wing([[0,0],[24,-8],[42,-30],[36,-32],[16,-18],[0,-8]],-10+s*4,60,11,s,WING2,14)}
 const bt=[[-10,50,8],[-6,32,18],[4,14,20],[18,8,12],[26,8,0],[24,14,-12]];b.chain(bt,9,11,TAIL);b.head(bt.at(-1),[-.25,.35,-.9]);
 // C: she rides low in the coil of her own tail, wings spread flat behind as a wall, the maw reared taller than she is
 const c=kit('c');c.woman(-8,36,2,8);for(const s of[-1,1]){c.wing([[0,-4],[18,10],[46,12],[50,-4],[40,-20],[20,-14]],-8+s*4,44,10,s,WING,6);c.wing([[0,0],[26,-8],[34,-26],[22,-34],[8,-20]],-8+s*4,40,11,s,WING2,6)}
 const ct=[[-8,30,6],[-14,10,10],[-2,6,-12],[18,6,-10],[24,12,8],[18,28,16],[16,52,14],[18,70,4]];c.chain(ct,9,11,TAIL);c.head(ct.at(-1),[0,-.25,-.97]);
 return[['A: OVER THE SHOULDER',a.m.pack()],['B: HANGING SERPENT',b.m.pack()],['C: THE COIL SEAT',c.m.pack()]]}
