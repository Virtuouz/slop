// Frater 474, miniboss of Da'at. A silent ritual brother in a heavy dark robe; close up something in
// there is running. Under the hood a ring of light, over it a long wax-pale cloth whose eye holes are not where the
// light is; the robe is open and shows a corridor, not a body; one sleeve holds a hand too many; two shadow brothers
// repeat him late, and one of them is you. The brothers are models of their own
// (frater_474_brother.mjs, frater_474_mirror.mjs) with the same animation names. 16 units = 1 block, about 3.5 blocks to the hood tip. Facing -Z, +X is
// his right. node frater_474.mjs writes the game files (name: frater).
import{Model,sh,mix,h2,strut,at,ship}from'./frater_474_lib.mjs';
import{realpathSync}from'node:fs';
import{fileURLToPath}from'node:url';

// ---- painters
export const out=(c,f,g=0)=>[...sh(c,f=='down'?.6:f=='up'?1.12:1),g];
export const seedOf=c=>Math.floor(Math.abs(c.from[0]*13.7+c.from[1]*3.1+c.from[2]*7.9+c.size[1]))%97;
export const CLOTH=[35,30,42],WAX=[210,196,168],LIGHT=[150,238,255],DIM=[52,128,148],SICK=[128,120,46],GLASS=[60,82,84],VOID=[5,5,9];
/** Invented signs, 3 wide and 5 high: traces that end in points. */
const SIGNS=['101010111010010','010111010101101','110010011010110','101111000111101','010010111101010'];
/** His own numerals, 5 wide and 7 high, drawn as traces with a point at each loose end. */
const NUM={4:['...X.','..XX.','.X.X.','X..X.','XXXXX','...X.','...XX'],7:['XXXXX','....X','...X.','..X..','..X..','.X...','XX...']};
/** Heavy wool in deep folds, with thin lines of light run through it like embroidery or veins. */
export const robe=({traces=1,hem=0,count=0,inner,k=1}={})=>(f,w,h,r,c)=>{const s=seedOf(c)+f.length,lane=Math.max(1,Math.floor(w*(.2+h2(s,4)*.6)));return(x,y)=>{
 if(f==inner)return[...(h2(x+s,y)<.012?DIM:VOID),h2(x+s,y)<.012?1:0];
 const wob=Math.floor(Math.sin(y*.21+s)*1.2+.5),p=((x+wob+s)%4+4)%4;let col=sh(CLOTH,[1.48,1.08,.66,.94][p]*k);
 if(h2(x*3+s,y>>1)<.14)col=sh(col,.78);if(y==0)col=sh(col,1.3);
 if(hem&&y>=h-7){if(y==h-7||y==h-1)return out(sh(SICK,y==h-1?.7:1),f);if(y==h-2)return out(sh(CLOTH,.5),f);
  const col2=sh(CLOTH,.55);if(count&&(f=='north')){const n=count,cx=x-Math.floor((w-5)/2),cy=y-(h-6);
    // the hem counts: one to eleven points, three to a row
    if(cy>=0&&cy<4&&cx>=0&&cx<5&&cx%2==0&&(3-cy)*3+cx/2<n)return[...mix(DIM,LIGHT,.45),.7]}return out(col2,f)}
 if(traces&&w>2&&h2(s,9)<.62){const t=x-lane-(Math.floor((y+s*3)/9)%2),seg=(y+s*5)%23;
  if(t==0&&seg<16)return seg==0||seg==15?[...mix(DIM,LIGHT,.7),.8]:[...sh(DIM,.72),.4];
  if(seg==8&&t>0&&t<3)return t==2?[...mix(DIM,LIGHT,.7),.8]:[...sh(DIM,.72),.4]}
 return out(col,f)}};
/** Wax-pale linen: creases, a stitched edge, a torn lower rim. */
export const linen=({holes,ring,torn,k=1,from=0,fade=0,seed}={})=>(f,w,h,r,c)=>{const s=seed??seedOf(c);return(x,y)=>{
 if(torn&&y>h-1-Math.floor(h2(x+s,3)*4))return[0,0,0,-1];
 const Y=y+from;let v=k*[1.04,1,.93,.98,1.01,.89][(x+Math.floor(Math.sin(Y*.17+x)*.8)+6)%6];if(h2(x+s,Y*3)<.13)v*=.86;if(fade&&y>h*.55)v*=1-.3*h2(x,Y>>1);
 if(x==0||x==w-1)return out(sh(y%3?SICK:WAX,.75*k),f);if((x==2||x==w-3)&&y%4<2)return out(sh(WAX,.55*k),f);
 if(f=='north'&&holes)for(const hx of[w*.28,w*.72-1]){const dx=x-Math.round(hx),dy=y-holes;
  if(dx>=0&&dx<2&&dy>=0&&dy<2)return[...VOID,0];if(dx>=-1&&dx<3&&dy>=-1&&dy<3)return out(sh(WAX,(x+y)%2?.45:.72),f)}
 if(f=='north'&&ring){ // eleven points in a ring, the eleventh missing: single points, so that they never make a face
  const cx=(w-1)/2,cy=ring;for(let i=0;i<11;i++){const a=i/11*2*Math.PI;if(i!=2&&x==Math.round(cx+Math.sin(a)*4.6)&&y==Math.round(cy-Math.cos(a)*4.6))return out(CLOTH,f)}
  }
 return out(sh(WAX,f=='up'||f=='down'?.9*v:v),'side')}};
/** The light that shows through the weave, below and beside the eye holes. */
const shine=(f,w,h)=>(x,y)=>{if(f!='north')return[0,0,0,-1];const dx=x-(w-1)/2,dy=y-(h-1)/2,d=Math.hypot(dx,dy)/(w/2),a=(Math.atan2(dx,-dy)/(2*Math.PI)+1)%1,n=h2(x*3,y*7);
 if(d>.3&&a>.86&&a<.97)return[0,0,0,-1];if(d>.66&&d<.9)return[...LIGHT,1];if(d>.5&&d<1.08&&n<.4)return[...mix(LIGHT,WAX,.45),.7];if(d<.17)return[...LIGHT,1];return[0,0,0,-1]};
export const light=(col=LIGHT,g=1)=>(f,w,h)=>(x,y)=>[...sh(col,(x+y)%3?1:.82),g];
/** Old glass with a thread of light in it. */
const glass=(fade=0)=>(f,w,h,r,c)=>{const s=seedOf(c);return(x,y)=>{if(fade&&h2(x+s,y+f.length)<fade*(1-y/h))return[0,0,0,-1];
 const mid=Math.floor(w/2);if(x==mid&&(y+s)%11<3)return[...((y+s)%11==0?LIGHT:DIM),(y+s)%11==0?1:.6];const ringy=(y+s)%7==0;return out(sh(GLASS,ringy?.55:x==0?1.45:x==w-1?.65:.95),f,.04)}};
export const silk=(k=1)=>(f,w,h,r,c)=>(x,y)=>{const v=[1.2,1,.76,.94,1.06][(x+Math.floor(y*.2))%5]*(1-.4*y/Math.max(1,h))*k;return out(sh(SICK,v),f,.08)};
const flat=(col,g=0)=>(f,w,h,r)=>(x,y)=>out(sh(col,.9+r()*.2),f,g);
export const wax=(k=1)=>(f,w,h,r,c)=>{const s=seedOf(c);return(x,y)=>{let v=k*[1.08,.96,.84][(x+s)%3];if(y%4==3)v*=.78;if(h2(x+s,y)<.1)v*=.8;return out(sh(WAX,v),f,.06)}};
export const black=(f,w,h,r,c)=>{const s=seedOf(c);return(x,y)=>h2(x+s,y*5)<.015?[...LIGHT,1]:[...VOID,0]};
/** One lining for one face, the robe for the rest. */
export const lined=(face,k)=>{const a=robe(),b=silk(k);return(f,w,h,r,c)=>f==face?b(f,w,h,r,c):a(f,w,h,r,c)};
export const by=(face,A,B)=>(f,w,h,r,c)=>(f==face?A:B)(f,w,h,r,c);

const m=new Model('frater_474',512,128,474);
const B=(n,p,v,r)=>m.bone(n,p,v,r),C=(b,p,s,mat,o)=>at(m,b,p,s,mat,o),S=(b,a,z,th,mat,name,dz)=>strut(m,b,a,z,th,mat,name,dz);
const fine=(b,p,s,mat,o={})=>{C(b,p,s,mat,o);m.bones.find(q=>q.name==b).cubes.at(-1).px=2};
const lerp=(a,b,t)=>a.map((v,i)=>v+(b[i]-v)*t);
B('root',null,[0,0,0]);B('frater','root',[0,0,0]);B('hips','frater',[0,27,0]);

// ---- skirt: thirteen folds in two lengths round an open front
const ANG=[36,61,86,111,136,161,180,199,224,249,274,299,324];
const dirOf=a=>[-Math.sin(a*Math.PI/180),-Math.cos(a*Math.PI/180)];
ANG.forEach((a,i)=>{const[dx,dz]=dirOf(a),sq=dz>0?.95:.72,P=(rad,y)=>[dx*rad,y,dz*rad*sq],top=P(6.5,28),knee=P(8.6,14),hem=P(12+(i%2)*1.2+(dz>.5?2:0),.3+(i%3)*.4);
 const slab=(b,p,q,w,mat,out=0)=>{const l=Math.hypot(...q.map((v,k)=>v-p[k])),h=Math.round(l)+1,mid=lerp(p,q,.5),rad=Math.hypot(q[0],q[2])-Math.hypot(p[0],p[2]);
  C(b,[mid[0]+dx*out,mid[1],mid[2]+dz*out],[w,h,1],mat,{rot:[Math.atan2(rad,p[1]-q[1])*180/Math.PI,a,0],name:'fold'})};
 B('skirt'+i,'hips',top);B('hem'+i,'skirt'+i,knee);
 slab('skirt'+i,top,knee,5,robe({inner:'south',k:i%2?.86:1}),(i%2)*.3);
 slab('hem'+i,knee,hem,6,robe({inner:'south',hem:1,count:((i+6)%13)%11+1,k:i%2?.86:1}),(i%2)*.4)});
// the two lips of the opening: a sick yellow seam
for(const s of[-1,1]){S('skirt'+(s<0?0:12),[-s*3,28,-4.8],[-s*3.6,14,-6.2],1,silk(.9),'lip');S('hem'+(s<0?0:12),[-s*3.6,14,-6.2],[-s*4.8,1,-8.6],1,silk(.9),'lip')}

// ---- inside: not a body, a corridor that goes further than the robe is deep
B('depth','frater',[0,14,0]);
for(let k=0;k<4;k++){B('frame'+k,'depth',[0,14,-4+2*k]);const hb=3.8-k*.8,ht=1.7-k*.33,y0=1+k*2.4,y1=26-k*4,z=-4+2*k,g=[1,.7,.48,.34][k],edge=(f,w,h)=>(x,y)=>[...sh(LIGHT,g*(f=='north'?((x+y)%7?.92:.6):.4)),[.9,.75,.6,.5][k]];
 for(const s of[-1,1])S('frame'+k,[s*hb,y0,z],[s*ht,y1,z],1,edge,'door');S('frame'+k,[-ht,y1,z],[ht,y1,z],1,edge,'door');S('frame'+k,[-hb,y0,z],[hb,y0,z],1,edge,'door')}
C('depth',[0,14,4.2],[11,28,1],black,{name:'far'});C('depth',[0,12,3.4],[1,2,1],light(),{name:'far_one'});

// ---- feet, bare and wax pale, with nothing above them
const side=s=>s<0?'left':'right';
for(const s of[-1,1]){const n='foot_'+side(s),toes='toes_'+side(s)+'_fine';B(n,'frater',[s*3.6,2,-4]);C(n,[s*3.6,1,-6.5],[3,2,5],wax(.92),{rot:[0,s*-8,0],name:'foot'});B(toes,n,[s*4,1,-9]);
 for(let i=0;i<3;i++)C(toes,[s*4+i-1,.6,-9.6+Math.abs(i-1)*.3],[1,1,2],wax(1-i*.06),{name:'toe'})}

// ---- torso: two halves that breathe round the slot
B('torso','frater',[0,27,0]);
for(const[s,n]of[[-1,'left'],[1,'right']]){B('chest_'+n,'torso',[s*5,33,1]);C('chest_'+n,[s*4,33,0],[5,13,8],by(s<0?'east':'west',black,robe()),{name:'chest'});
 S('chest_'+n,[s*5.6,39,-4.6],[s*3.2,27,-4.4],1,silk(.9),'lip');C('chest_'+n,[s*4.6,28,0],[5,2,9],robe({traces:0,k:.6}),{name:'girdle'});
 for(const[y,z]of[[31,-4.4],[35,-4.4]])C('chest_'+n,[s*3.2,y,z],[2,1,1],glass(),{name:'clasp'})}
B('mantle','torso',[0,39,0]);
C('mantle',[0,33,2.5],[3,13,3],by('north',black,robe()));C('mantle',[0,39,0],[13,2,8],robe({traces:0}));
// capelet, with his number across the shoulders
const number=(f,w,h,r,c)=>{const base=robe({traces:0,k:.5})(f,w,h,r,c);return(x,y)=>{if(f=='south'){const i=x-Math.floor((w-17)/2),j=y-2;if(i>=0&&i<17&&j>=0&&j<7&&i%6<5){const g=NUM['474'[Math.floor(i/6)]],px=i%6;
   if(g[j][px]=='X'){const n=[[1,0],[-1,0],[0,1],[0,-1]].filter(([a,b])=>g[j+b]?.[px+a]=='X').length;return n<2?[...LIGHT,1]:[...mix(DIM,LIGHT,.6),.9]}}}return base(x,y)}};
C('mantle',[0,36.5,5],[19,9,2],number,{rot:[-6,0,0],name:'mantle'});
for(const s of[-1,1]){C('mantle',[s*8.6,38,0],[5,2,10],robe(),{rot:[0,0,s*-28],name:'mantle'});C('mantle',[s*10.4,35.4,0],[2,6,9],lined(s<0?'east':'west',.7),{rot:[0,0,s*18],name:'mantle'});
 C('mantle',[s*6.4,37,-4.6],[6,5,1],robe({k:.9}),{rot:[0,0,s*-14],name:'mantle'});C('mantle',[s*6.6,34.4,-4.9],[6,1,1],silk(),{rot:[0,0,s*-14],name:'mantle_edge'})}

// ---- head: a peaked hood round a dark hollow, and the ring where a face should be
B('look','torso',[0,41,0]);B('head','look',[0,41,0]);B('hood','head',[0,45,3]);
C('hood',[0,45.5,5],[12,13,2],robe());C('hood',[0,45,3.6],[10,11,1],black,{name:'hollow'});
for(const s of[-1,1]){C('hood',[s*5.8,45.5,0],[2,12,10],by(s<0?'east':'west',black,robe()),{rot:[0,0,s*4]});C('hood',[s*3.4,52.2,0],[7,2,11],robe(),{rot:[0,0,s*-24]});
 C('hood',[s*5.6,45.3,-5.3],[1,11,1],silk(),{rot:[0,0,s*4],name:'rim'});S('hood',[s*5.3,50.8,-5.4],[0,53,-6],1,silk(),'rim')}
C('hood',[0,51,.5],[9,1,9],black,{name:'hollow'});
S('hood',[0,52,-1],[0,53,4],4,robe(),'peak',5);S('hood',[0,53,4],[0,50,8.5],3,robe(),'peak',5);S('hood',[0,50.5,8],[0,45,8],2,robe(),'peak',3);S('hood',[0,46,8],[0,40,7],1,robe({k:.8}),'peak',2);
B('halo','head',[1.4,44,-2.6]);
{const P=i=>[1.4+Math.cos(i/12*2*Math.PI)*4.8,44+Math.sin(i/12*2*Math.PI)*4.8,-2.6];for(let i=0;i<12;i++)S('halo',P(i),P(i+1),1,light(),'ring')}
B('halo_eye','head',[1.4,44,-2.4]);C('halo_eye',[1.4,44,-2.4],[2,2,1],light(),{rot:[0,0,45],name:'ring_eye'});
// the long cloth, in three lengths
B('cloth','head',[0,50,-5.8]);B('cloth_mid','cloth',[0,40,-6]);B('cloth_tip','cloth_mid',[0,32,-6.4]);
fine('cloth',[0,45,-5.8],[8,10,1],linen({holes:8,seed:5}),{name:'veil'});
fine('cloth_mid',[0,36,-6],[8,8,1],linen({from:20,seed:5}),{name:'veil'});
fine('cloth_tip',[0,28,-6.6],[8,8,1],linen({ring:7,torn:1,from:36,fade:1,seed:5}),{name:'veil'});
fine('cloth',[0,50,-6],[10,2,1],linen({k:.8}),{name:'band'});
B('gaze','cloth',[1.2,41,-6.6]);fine('gaze',[1.2,41,-6.6],[6,6,0],shine,{name:'gaze'});
// lappets of the same linen behind the cloth edges
for(const s of[-1,1])S('hood',[s*4.6,50,-5],[s*6.6,40,-4.6],2,linen({k:.7}),'lappet',1);

// ---- arms: the right hand raised, the left held open below; wide sleeves lined in old yellow silk
const ARM={right:{Sh:[8,38,0],E:[14.5,30,-1],W:[13,35,-10]},left:{Sh:[-8,38,0],E:[-14,28.5,-2],W:[-11.5,27.5,-11]}};
function hand(bone,fbone,W,f,t,P,k=1,len=[6,7,6.5,5],curl=[.4,1,1.8,2.6]){
 const at3=(a,b,c=0)=>W.map((v,i)=>v+f[i]*a+t[i]*b+P[i]*c);
 S(bone,at3(-1,0),at3(3.5,0),4,wax(k),'palm',2);
 for(let i=0;i<4;i++){const b=1.8-i*1.25,a=at3(3.2,b),mid=at3(3.2+len[i]*.55,b*1.25,curl[i]*.4),end=at3(3.2+len[i],b*1.45,curl[i]*1.3);S(fbone,a,mid,1,wax(k*1.05),'finger');S(fbone,mid,end,1,wax(k*.92),'finger')}
 S(fbone,at3(1,1.8),at3(3.5,4,.8),1,wax(k),'thumb');S(fbone,at3(3.5,4,.8),at3(5.8,4.2,2),1,wax(k*.9),'thumb')}
const nz=v=>{const l=Math.hypot(...v);return v.map(x=>x/l)};
for(const[n,A]of Object.entries(ARM)){const s=n=='right'?1:-1,{Sh,E,W}=A,d=W.map((v,i)=>v-E[i]),yaw=Math.atan2(d[0],d[2])*180/Math.PI,pitch=-Math.atan2(d[1],Math.hypot(d[0],d[2]))*180/Math.PI;
 B('arm_'+n,'torso',Sh);B('forearm_'+n,'arm_'+n,E);B('sleeve_'+n,'forearm_'+n,E);B('hand_'+n,'forearm_'+n,W);B('fingers_'+n+'_fine','hand_'+n,W);
 // on bones of their own, so that in death they can go without the third hand going with them
 B('upper_'+n,'arm_'+n,Sh);B('fore_'+n,'forearm_'+n,E);
 S('upper_'+n,Sh,lerp(Sh,E,1.1),5,robe(),'upper',6);S('fore_'+n,E,lerp(E,W,n=='right'?.78:.95),3,robe({k:.7}),'fore',3);
 // the bell: two walls that deepen toward the wrist, lined inside, closed at the elbow
 const side=nz([d[2],0,-d[0]]);
 [[.16,7],[.42,11],[.68,16],[.9,21]].forEach(([t,D],i)=>{
  const bell='sleeve_'+n+'_'+i;B(bell,'sleeve_'+n,[lerp(E,W,t)[0],lerp(E,W,t)[1]+2,lerp(E,W,t)[2]]);
  // the roof of the raised sleeve stops short of the wrist, where it would cut through the palm
  const roof=lerp(E,W,n=='right'&&i==3?.8:t);const p=lerp(E,W,t),off=2.2+i*.9;
  for(const q of[-1,1]){const x=p.map((v,k)=>v+side[k]*off*q);x[1]=p[1]+2-D/2;C(bell,x,[1,D,4],lined(q>0?'west':'east',1),{rot:[0,yaw,0],name:'sleeve'});
   C(bell,[x[0],p[1]+2-D,x[2]],[1,1,4],silk(1.15),{rot:[0,yaw,0],name:'sleeve_edge'})}
  C(bell,[roof[0],roof[1]+2.4,roof[2]],[Math.round(off*2),1,4],robe(),{rot:[0,yaw,0],name:'sleeve_top'})});
 // the dark of the sleeve, so that the mouth has a depth to hide things in
 {const p=lerp(E,W,.55);C('sleeve_'+n+'_2',[p[0],p[1]-5.5,p[2]],[7,15,1],silk(.3),{rot:[0,yaw,0],name:'sleeve_dark'})}
 {const p=lerp(E,W,.14);C('sleeve_'+n+'_0',[p[0],p[1]-1.5,p[2]],[4,7,1],silk(.6),{rot:[0,yaw,0],name:'sleeve_back'})}
 // hands: the raised one points two fingers up, the lower one lies open
 if(n=='right')hand('hand_right','fingers_right_fine',W,nz([0,1,-.25]),[-1,0,0],[0,-.25,-1],1,[7,7.5,3,2.5],[0,0,3,3]);
 else hand('hand_left','fingers_left_fine',W,nz([.3,0,-1]),nz([1,0,.3]),[0,1,0],1,[6,7,6.5,5],[1,1.4,2,2.6]);
 A.d=d;A.side=side}
// one hand too many: it comes out of the right sleeve and holds the lining open from inside
// (the hem of each bell, so that there is something to hold)
for(const[n,A]of Object.entries(ARM)){const p=lerp(A.E,A.W,.9),dd=nz([A.d[0],0,A.d[2]]);for(const q of[-1,1]){const x=[p[0]+A.side[0]*4.9*q+dd[0]*2.1,p[1]-8.5,p[2]+A.side[2]*4.9*q+dd[2]*2.1];
 C('sleeve_'+n+'_3',x,[1,21,1],silk(.8),{rot:[0,Math.atan2(A.d[0],A.d[2])*180/Math.PI,0],name:'hem'})}}
{const{E,W}=ARM.right,p=lerp(E,W,.9),dd=nz([ARM.right.d[0],0,ARM.right.d[2]]),sd=ARM.right.side,
  /** A point by the inner hem: q in from the wall toward the middle of the sleeve, f out of the mouth. */
  H=(q,y,f)=>[p[0]+sd[0]*(4.9-q)+dd[0]*(2.1+f),y,p[2]+sd[2]*(4.9-q)+dd[2]*(2.1+f)];
 B('third','forearm_right',H(2,23,-3));B('third_fingers_fine','third',H(1.2,23,0));
 // one smooth skin for the whole hand, the fingers close together with a soft crease under each
 const skin=(f,w,h)=>(x,y)=>out(sh(WAX,y==h-1&&h>1?.56:.66),f,.06);
 S('third',H(2.8,22.3,-1.6),H(1.5,22.3,0),1,skin,'palm',4);
 [23.9,22.8,21.7,20.6].forEach((y,i)=>{S('third_fingers_fine',H(1.7,y,0),H(.7,y,.9),1,skin,'finger');S('third_fingers_fine',H(.7,y,.9),H(-(i==1||i==2?.3:0),y-.2,.7),1,skin,'finger')})}

// ---- glass cords: they leave the robe like umbilicals and end in nothing
const CORDS=[[[8,28,5],[14,38,7],[20,36,7],[23,26,6],[21,17,5],[24,9,4],[28,9,3]],
 [[-8,28,5],[-13,40,7],[-18,48,6],[-23,47,5],[-26,40,4],[-25,34,3]],
 [[-6,23,6],[-7,17,8],[-9,11,10],[-10,5,11],[-12,1,12],[-16,1,11],[-18,3,9]],
 [[5,41.5,6],[7,44,8],[6,47,9],[4,49,9],[1,51,9],[-1,52,9]]];
CORDS.forEach((p,k)=>{const n=p.length-1,half=Math.floor(n/2),a='cord'+k,b='cord'+k+'_tip';B(a,'torso',p[0]);B(b,a,p[half]);
 for(let i=0;i<n;i++)S(i<half?a:b,p[i],p[i+1],i<2?2:1,glass(i>=n-2?.55*(i-n+3)/1.5:0),'cord');
 C(a,p[0],[3,3,3],robe({traces:0,k:.7}),{rot:[45,45,0],name:'root_knot'});C(b,p[n],[1,1,1],light(),{rot:[45,45,0],name:'cord_end'})});
// eleven threads of glass drops at his girdle, the eleventh cut
for(let i=0;i<10;i++){const a=62+i*26.2,[dx,dz]=dirOf(a),p=[dx*7.6,27,dz*7.6*(dz>0?.95:.72)];B('drop'+i+'_fine','hips',p);const L=3+(i*7)%5;
 S('drop'+i+'_fine',p,[p[0]+dx*1.6,p[1]-L,p[2]+dz*1.6],1,glass(),'thread');C('drop'+i+'_fine',[p[0]+dx*1.6,p[1]-L-1,p[2]+dz*1.6],[1,2,1],light(LIGHT,.9),{name:'drop'})}

// ---- animations. Attacks come with the fight. The head carries no keys except in `behind`, and `look` none at all,
// so that the game keeps him facing the viewer. Lights only swell and move slowly, nothing flashes.
const TAU=2*Math.PI,round=v=>+v.toFixed(4);
/** A sine over a loop of len seconds. */
export const wave=(len,a,cycles=1,ph=0,n=8)=>[...Array(n*cycles+1)].map((_,i)=>[round(len*i/(n*cycles)),a.map(v=>v*Math.sin((i/n+ph)*TAU))]);
/** Keys at [time, value] that rest at `rest` before and after. */
export const once=(len,rest,...ks)=>[[0,rest],...ks,[len,rest]];
/** A pose that is wound up to, struck, held from 1.4 s to 2.9 s and let go. */
export const strike=(wind,held)=>[[0,[0,0,0]],[.8,wind],[1.1,wind],[1.4,held],[2.9,held],[4,[0,0,0]]];
export const L=12,V=.7,A_=.9,ONE=[1,1,1],NONE=[0,0,0],SLIT=[.05,1.04,.3];
/** Scale keys that draw a part away between a and b, through a thin upright slit. */
export const away=(a,b,slit=SLIT,len=V)=>({s:[[0,ONE],...(a?[[a,ONE]]:[]),[round((a+b)/2+(b-a)/4),slit],[b,NONE],...(b<len?[[len,NONE]]:[])]});
/** And that let it be there again: from nothing at a to whole at b. */
export const back=(a,b,slit=SLIT)=>({s:[[0,NONE],...(a?[[a,NONE]]:[]),[round((a+b)/2),slit],[b,ONE],...(b<A_?[[A_,ONE]]:[])]});
/** His attack, also used by the brother in the robe. */
export const GESTURE={arm_right:{r:strike([-18,0,-8],[34,0,34])},forearm_right:{r:strike([12,0,0],[30,0,6])},hand_right:{r:strike([20,0,0],[-25,0,0])},
 arm_left:{r:strike([-18,0,8],[46,0,-16])},forearm_left:{r:strike([20,0,0],[6,0,0])},hand_left:{r:strike([0,0,0],[68,0,0])},
 torso:{r:strike([7,0,0],[-6,0,0])},fingers_left_fine:{r:strike([-30,0,0],[10,0,0])}};
/** What all of them do while he moves: he hangs a finger's breadth over the ground and doesn't step. */
export const GLIDE={len:4,up:1.3};

// Idle: nearly nothing. Each wrong thing happens once in twelve seconds, at its own time.
const idle={};
for(const[s,n]of[[-1,'left'],[1,'right']])idle['chest_'+n]={r:wave(L,[0,s*-2,s*.7],3)};
for(let k=1;k<4;k++)idle['frame'+k]={p:wave(L,[0,0,.45*k],1,k*.2)};
// the ring turns a quarter, which brings it onto itself
idle.halo={r:[[0,[0,0,0]],[L,[0,0,90]]]};
// the light behind the cloth goes to look somewhere, stays, and comes back
idle.gaze={p:once(L,[0,0,0],[2,[0,0,0]],[2.6,[-2,1,0]],[5.6,[-2,1,0]],[6.2,[0,0,0]])};
// he stands still and the cloth is breathed in
idle.cloth_mid={r:once(L,[0,0,0],[7,[0,0,0]],[8.1,[-6,0,0]],[8.6,[-6,0,0]],[9.3,[0,0,0]])};
idle.cloth_tip={r:once(L,[0,0,0],[7.2,[0,0,0]],[8.3,[4,0,0]],[8.6,[4,0,0]],[9.5,[0,0,0]])};
idle.fingers_left_fine={r:once(L,[0,0,0],[3.4,[0,0,0]],[4.4,[16,0,0]],[4.6,[16,0,0]],[5.4,[0,0,0]])};
// the third hand takes a better grip
idle.third={p:once(L,[0,0,0],[10,[0,0,0]],[10.35,[0,.3,0]],[10.7,[0,-.9,0]])};
idle.third_fingers_fine={s:once(L,ONE,[10,ONE],[10.35,[1.25,1,1.25]],[10.7,ONE])};
CORDS.forEach((_,k)=>{idle['cord'+k]={r:wave(L,[.8,0,.9],1,k*.23)};idle['cord'+k+'_tip']={r:wave(L,[1.2,0,1.6],1,k*.23-.2)}});
for(let i=0;i<10;i++)idle['drop'+i+'_fine']={r:wave(L,[2,0,2],2,i*.1)};

// Moving: the robe and the cords trail, the feet hang, and the cloth alone stays upright, as if it were not moving.
const walk={frater:{p:wave(GLIDE.len,[0,.3,0],1).map(([t,v])=>[t,[0,GLIDE.up+v[1],0]])},torso:{r:wave(GLIDE.len,[.5,0,0],1,.25).map(([t,v])=>[t,[v[0]-3,0,0]])},
 cloth:{r:wave(GLIDE.len,[.5,0,0],1,.25).map(([t,v])=>[t,[3-v[0],0,0]])},halo:{r:[[0,[0,0,0]],[GLIDE.len,[0,0,30]]]}};
ANG.forEach((a,i)=>{const[dx,dz]=dirOf(a),w=(amp,ph)=>wave(GLIDE.len,[amp,0,amp*.3],1,ph);
 walk['skirt'+i]={r:w(.6,i*.08).map(([t,v])=>[t,[v[0]-3,0,v[2]]])};walk['hem'+i]={r:w(1.2,i*.08-.2).map(([t,v])=>[t,[v[0]-4-(dz<0?1:0),0,v[2]]])}});
for(const n of['left','right'])walk['foot_'+n]={r:[[0,[-16,0,0]],[GLIDE.len,[-16,0,0]]]};
CORDS.forEach((_,k)=>{walk['cord'+k]={r:wave(GLIDE.len,[1,0,1],1,k*.23).map(([t,v])=>[t,[v[0]+6,0,v[2]]])};walk['cord'+k+'_tip']={r:wave(GLIDE.len,[2,0,2],1,k*.23-.2).map(([t,v])=>[t,[v[0]+8,0,v[2]]])}});

// Seen for long: nothing moves at all.
const watched={frater:{p:[[0,[0,0,0]],[1,[0,0,0]]]}};

// Gone: the small things first, then the robe draws into the line of its own opening. The corridor is left standing,
// then the hood, the cloth a moment longer, and last of all the ring.
const vanish={};
CORDS.forEach((_,k)=>vanish['cord'+k]=away(0,.16,[.6,.6,.6]));
for(let i=0;i<10;i++)vanish['drop'+i+'_fine']=away(0,.12,[.5,.5,.5]);
vanish.third={...away(0,.12,[.3,.3,.3]),p:[[0,[0,0,0]],[.12,[2,0,0]],[V,[2,0,0]]]};
for(const n of['left','right']){vanish['foot_'+n]=away(.08,.22);vanish['arm_'+n]=away(.1,.34);vanish['chest_'+n]=away(.16,.4)}
vanish.hips=away(.14,.4);vanish.mantle=away(.2,.42);vanish.depth=away(.34,.5,[.15,1,1]);vanish.hood=away(.36,.5);
vanish.cloth=away(.48,.6);vanish.halo_eye=away(.6,V,[1.4,1.4,1]);vanish.halo=away(.56,.68,[1.2,1.2,1]);
// There again: the ring, then the face, then all of him at once. The third hand is late.
const appear={};
appear.halo=back(0,.14,[.6,.6,1]);appear.halo_eye=back(0,.08,[.6,.6,1]);appear.cloth=back(.16,.24);appear.hood=back(.22,.3);
for(const b of['hips','mantle','depth','chest_left','chest_right','arm_left','arm_right','foot_left','foot_right'])appear[b]=back(.24,.34);
CORDS.forEach((_,k)=>appear['cord'+k]=back(.34+k*.04,.6+k*.04,[.5,.5,.5]));
for(let i=0;i<10;i++)appear['drop'+i+'_fine']=back(.34,.5,[.5,.5,.5]);
appear.third={s:[[0,NONE],[.66,NONE],[.9,ONE]],p:[[0,[2,0,0]],[.66,[2,0,0]],[.9,[0,0,0]]]};

const gesture={...GESTURE,halo:{s:[[0,1],[1.1,.85],[2,1.3],[2.9,1.3],[4,1]]},cloth:{r:strike([-3,0,0],[14,0,0])},cloth_mid:{r:strike([-3,0,0],[10,0,0])},cloth_tip:{r:strike([-3,0,0],[14,0,0])}};
CORDS.forEach((p,k)=>{const q=Math.sign(p.at(-1)[0]||1);gesture['cord'+k]={r:strike([0,0,q*6],[0,0,q*(k<2?-9:-3)])}});
ANG.forEach((a,i)=>{const[dx,dz]=dirOf(a);gesture['skirt'+i]={r:strike([dz*3,0,-dx*3],[-dz*6,0,dx*6])}});
m.anims={idle:{length:L,loop:'loop',keys:idle},watched:{length:1,loop:'loop',keys:watched},walk:{length:GLIDE.len,loop:'loop',keys:walk},
 vanish:{length:V,loop:'hold',keys:vanish},appear:{length:A_,loop:'once',keys:appear},gesture:{length:4,loop:'once',keys:gesture},
 behind:{length:3,loop:'hold',keys:{head:{r:[[0,[0,0,0]],[2,[0,180,0]],[3,[0,180,0]]]},gaze:{p:[[0,[0,0,0]],[2,[-1,1,0]]]}}}};


// ---- arrival, hurt, weak, change of phase and death. #161 plays them as spawn, hurt, weak, phase and death.
export const SPAWN=2.5,HURT=.45,WEAK=6,PHASE=1.5,FALL=.9,DEATH=3;
// Deaths are laid out over FALL seconds and then drawn out: the robe empties slowly, there is a long stillness, and only
// then the hand takes hold. From where the last pose is reached it holds. Each stretch eases in and out.
const WARP=[[0,0],[.1,.25],[.5,1.4],[.66,1.85],[.76,2.45],[FALL,2.85]];
const later=t=>{const i=Math.max(1,WARP.findIndex(w=>w[0]>=t-1e-9)),[a,x]=WARP[i-1],[b,y]=WARP[i];return x+(y-x)*(t-a)/(b-a)};
export const slow=keys=>Object.fromEntries(Object.entries(keys).map(([bone,ch])=>[bone,Object.fromEntries(Object.entries(ch).map(([c,ks])=>{const out=[];
 ks.forEach(([t,v],i)=>{const at=later(t);if(i){const[u,w]=ks[i-1],from=later(u),same=JSON.stringify(w)==JSON.stringify(v),A=[w].flat(),B=[v].flat(),n=Math.max(A.length,B.length);
   if(!same&&at-from>.25)for(const q of[.25,.5,.75]){const e=q*q*(3-2*q),m=[...Array(n)].map((_,k)=>(A[k]??A[0])+((B[k]??B[0])-(A[k]??A[0]))*e);out.push([+(from+(at-from)*q).toFixed(3),n==1?m[0]:m])}}
  out.push([+at.toFixed(3),v])});
 if(out.at(-1)[0]<DEATH)out.push([DEATH,out.at(-1)[1]]);return[c,out]}))]));
/** Scale keys for a part that isn't there until a and is whole at b. */
export const come=(len,a,b,from=SLIT)=>({s:[[0,NONE],...(a?[[a,NONE]]:[]),[round((a+b)/2),from],[b,ONE],...(b<len?[[len,ONE]]:[])]});
const hold=(len,v)=>[[0,v],[len,v]];

// Arrival: a doorway where there was none, a ring far inside it that comes out, the cloth let down, and only then a man.
const spawn={};
spawn.depth=come(SPAWN,.15,.8,[.05,1,1]);
spawn.halo={...come(SPAWN,.6,.9,[.3,.3,1]),p:[[0,[-1.4,-14,9]],[.9,[-1.4,-14,9]],[1.6,[0,0,0]],[SPAWN,[0,0,0]]]};
spawn.halo_eye={...come(SPAWN,.55,.8,[.3,.3,1]),p:spawn.halo.p};
// let down from under the hood, at its own width
spawn.cloth={s:[[0,NONE],[1.45,NONE],[1.46,[1,.02,1]],[1.95,ONE],[SPAWN,ONE]]};
spawn.hips=come(SPAWN,1.85,2.15);spawn.chest_left=come(SPAWN,1.9,2.18);spawn.chest_right=come(SPAWN,1.9,2.18);spawn.mantle=come(SPAWN,1.95,2.2);spawn.hood=come(SPAWN,1.98,2.22);
for(const n of['left','right']){spawn['arm_'+n]=come(SPAWN,2,2.25);spawn['foot_'+n]=come(SPAWN,2.05,2.2)}
CORDS.forEach((_,k)=>spawn['cord'+k]=come(SPAWN,2.05+k*.04,2.3+k*.05,[.5,.5,.5]));
for(let i=0;i<10;i++)spawn['drop'+i+'_fine']=come(SPAWN,2.15,2.35,[.5,.5,.5]);
spawn.third=come(SPAWN,2.36,SPAWN,[.3,.3,.3]);

// Hurt: the body does not flinch. Something behind the cloth looks at where it came from, and the third hand slips.
const knock=(k,at)=>[[0,at],[.04,k],[.22,k],[.28,at],[HURT,at]];
const hurt={gaze:{p:[[0,[0,0,0]],[.05,[2.4,.8,0]],[.3,[2.4,.8,0]],[HURT,[0,0,0]]]},
 halo:{s:[[0,ONE],[.04,[2.3,.7,1]],[.22,[2.15,.75,1]],[.28,[.85,1.15,1]],[.36,ONE],[HURT,ONE]],p:knock([-1.4,0,-2.6],[0,0,0])},halo_eye:{p:knock([-1.4,0,-2.6],[0,0,0])},
 cloth_mid:{r:[[0,[0,0,0]],[.1,[-9,0,0]],[.25,[4,0,0]],[HURT,[0,0,0]]]},cloth_tip:{r:[[0,[0,0,0]],[.15,[-6,0,0]],[.3,[6,0,0]],[HURT,[0,0,0]]]},
 third:{p:[[0,[0,0,0]],[.08,[0,-2,0]],[.28,[0,-2,0]],[HURT,[0,0,0]]]}};

// Weak: he has come down to the ground and hangs there. The cloth is askew and the ring stands bare beside it.
const W6=WEAK,breathe=(v,a=1,ph=0)=>wave(W6,a===1?[1,0,0]:a,1,ph).map(([t,w])=>[t,v.map((x,i)=>x+w[i])]);
const weak={torso:{r:breathe([-9,0,0]),p:hold(W6,[0,-2,0])},head:{r:breathe([-16,0,7],[1,0,0],.2)},
 cloth:{r:breathe([9,0,26],[1.5,0,0],.3),p:hold(W6,[2.5,-1,0])},cloth_mid:{r:breathe([0,0,-6],[2,0,0],.45)},
 halo:{p:hold(W6,[-2.4,-1,-4.5]),s:hold(W6,1.25)},halo_eye:{p:hold(W6,[-2.4,-1,-4.5])},
 arm_right:{r:hold(W6,[-6,0,-6])},forearm_right:{r:hold(W6,[-46,0,0])},hand_right:{r:hold(W6,[-70,0,0])},
 arm_left:{r:hold(W6,[-12,0,4])},forearm_left:{r:hold(W6,[-30,0,0])},hand_left:{r:hold(W6,[-40,0,0])},
 fingers_left_fine:{r:hold(W6,[-22,0,0])},gaze:{p:hold(W6,[0,-3,0])}};
for(let k=1;k<4;k++)weak['frame'+k]={p:hold(W6,[0,0,-1.6*k])};
ANG.forEach((a,i)=>{const[dx,dz]=dirOf(a);weak['skirt'+i]={r:hold(W6,[-dz*5,0,dx*5])}});
CORDS.forEach((_,k)=>{const[x,z]=[[8,-40],[6,86],[20,6],[6,0]][k];weak['cord'+k]={r:breathe([x,0,z],[.6,0,0],k*.2)};weak['cord'+k+'_tip']={r:breathe([[8,12,14,6][k],0,[40,0,0,0][k]],[1,0,0],k*.2-.2)}});
// each length of a sleeve hangs straight down from the lowered arm, the middle ones deepest, so that its edge is round
for(const n of['left','right']){const up=-(weak['arm_'+n].r[0][1][0]+weak['forearm_'+n].r[0][1][0]-9);
 [1.35,1.3,1.02,.68].forEach((deep,i)=>{weak['sleeve_'+n+'_'+i]={r:hold(W6,[up,0,0]),s:hold(W6,[1,deep,1])}})}
// the third hand goes with the hem it holds
{const bone=b=>m.bones.find(q=>q.name==b),at=bone('third').pivot,apply=(M,v)=>[0,1,2].map(i=>M[i*4]*v[0]+M[i*4+1]*v[1]+M[i*4+2]*v[2]+M[i*4+3]);
 m.pose=Object.fromEntries(Object.entries(weak).map(([b,c])=>[b,Object.fromEntries(Object.entries(c).map(([k,v])=>[k,v[0][1]]))]));
 const to=apply(m.matrix(bone('sleeve_right_3')),at),F=m.matrix(bone('forearm_right')),d=to.map((v,i)=>v-F[i*4+3]),local=[0,1,2].map(j=>F[j]*d[0]+F[4+j]*d[1]+F[8+j]*d[2]);
 m.pose=null;weak.third={p:hold(W6,local.map((v,i)=>+(v-at[i]).toFixed(2))),r:hold(W6,[-(weak.arm_right.r[0][1][0]+weak.forearm_right.r[0][1][0]-9),0,0])}}

// Change of phase: all stops, the cloth is drawn in once, then lifts, and there is only the ring. It ends as stage 1 begins.
export const LIFT={cloth:[270,0,0],cloth_mid:[50,0,0],cloth_tip:[38,0,0]},OVER=[0,4.6,0],RING=1.45,OUT=[-1.4,0,-3];
// up past his face, over the peak, and down his back
const rise=(b,drawn,up)=>({r:[[0,[0,0,0]],[.2,[0,0,0]],[.45,drawn],[.65,drawn],[.95,up],[1.3,LIFT[b]],[PHASE,LIFT[b]]]});
const ring={p:[[0,[0,0,0]],[.8,[0,0,0]],[1.3,OUT],[PHASE,OUT]]};
const phase={cloth:{...rise('cloth',[-4,0,0],[140,0,0]),p:[[0,[0,0,0]],[.65,[0,0,0]],[.95,[0,4,-2]],[1.3,OVER],[PHASE,OVER]]},cloth_mid:rise('cloth_mid',[-6,0,0],[24,0,0]),cloth_tip:rise('cloth_tip',[-7,0,0],[20,0,0]),
 halo:{...ring,s:[[0,1],[.65,.85],[1.3,RING],[PHASE,RING]]},halo_eye:ring,
 arm_right:{r:[[0,[0,0,0]],[.7,[0,0,0]],[1.1,[-8,0,14]],[PHASE,[0,0,0]]]},arm_left:{r:[[0,[0,0,0]],[.7,[0,0,0]],[1.1,[-4,0,-14]],[PHASE,[0,0,0]]]}};

// Death: he does not fall. The robe is simply empty, and lies down; the cloth lands face up. All is still.
// Then the third hand, which lay beside it, takes hold.
const third=m.bones.find(b=>b.name=='third').pivot,lie=[8,1.8,-24].map((v,i)=>+(v-third[i]).toFixed(2));
const drop=(len,a,b,dy,k,r)=>({p:[[0,[0,0,0]],[a,[0,0,0]],[b,[0,dy,0]],[len,[0,dy,0]]],s:[[0,ONE],[a,ONE],[b,k],[len,k]],...(r&&{r:[[0,[0,0,0]],[a,[0,0,0]],[b,r],[len,r]]})});
const fall=(from)=>{const d={};
 const c0=from?LIFT.cloth:[0,0,0],p0=from?OVER:[0,0,0];
 d.cloth={r:[[0,c0],[.2,c0],[.42,from?[160,0,0]:[34,0,0]],[.6,[90,0,0]],[FALL,[90,0,0]]],p:[[0,p0],[.2,p0],[.42,from?[0,-12,-9]:[0,-24,-7]],[.6,[0,-49,-12]],[FALL,[0,-49,-12]]]};
 for(const b of['cloth_mid','cloth_tip'])d[b]={r:[[0,from?LIFT[b]:[0,0,0]],[.2,from?LIFT[b]:[0,0,0]],[.6,[0,0,0]],[FALL,[0,0,0]]]};
 d.gaze={s:[[0,ONE],[.15,ONE],[.4,NONE],[FALL,NONE]]};
 d.halo={s:[[0,from?[RING,RING,RING]:ONE],[.3,from?[RING,RING,RING]:ONE],[.62,NONE],[FALL,NONE]],...(from&&{p:hold(FALL,OUT)})};
 d.halo_eye={s:[[0,ONE],[.45,ONE],[.66,NONE],[FALL,NONE]],...(from&&{p:hold(FALL,OUT)})};
 // the robe: the folds spread and sink into a low heap, the hood and shoulders come down on it
 d.hips=drop(FALL,.12,.52,-24.3,[1.12,.1,1.12]);
 ANG.forEach((a,i)=>{const[dx,dz]=dirOf(a);d['skirt'+i]={r:[[0,[0,0,0]],[.12,[0,0,0]],[.5,[-dz*16,0,dx*16]],[FALL,[-dz*16,0,dx*16]]]}});
 d.hood=drop(FALL,.18,.52,-41.5,[1,.3,1],[-12,0,0]);d.mantle=drop(FALL,.14,.5,-36,[1.05,.2,1]);
 for(const n of['left','right']){d['chest_'+n]=drop(FALL,.14,.48,-28,[1.2,.15,1]);for(const b of['upper_','fore_','sleeve_','hand_'])d[b+n]={s:[[0,ONE],[.14,ONE],[.36,[.4,.6,.4]],[.46,NONE],[FALL,NONE]]};d['foot_'+n]=away(.3,.5,[.6,.6,.6],FALL)}
 d.depth=away(.14,.46,[.05,1,1],FALL);
 CORDS.forEach((_,k)=>d['cord'+k]={r:[[0,[0,0,0]],[.1,[0,0,0]],[.4,[30,0,0]],[FALL,[30,0,0]]],s:[[0,ONE],[.3,ONE],[.55,NONE],[FALL,NONE]]});
 for(let i=0;i<10;i++)d['drop'+i+'_fine']=away(.1,.4,[.5,.5,.5],FALL);
 d.third={p:[[0,[0,0,0]],[.14,[0,0,0]],[.44,lie],[.76,lie],[FALL,[lie[0]-3.8,lie[1],lie[2]]]],r:[[0,[0,0,0]],[.14,[0,0,0]],[.44,[0,0,90]],[FALL,[0,0,90]]]};
 d.third_fingers_fine={r:[[0,[0,0,0]],[.76,[0,0,0]],[FALL,[0,-24,0]]],s:[[0,ONE],[.76,ONE],[FALL,[.75,1,1]]]};
 return slow(d)};
Object.assign(m.anims,{spawn:{length:SPAWN,loop:'once',keys:spawn},hurt:{length:HURT,loop:'once',keys:hurt},weak:{length:WEAK,loop:'loop',keys:weak},
 phase:{length:PHASE,loop:'hold',keys:phase},death:{length:DEATH,loop:'hold',keys:fall(false)}});

// Stage 1 is the late phase: the same animations with the cloth lifted and the ring out. #161 takes <name>_1 by itself.
const all3=k=>Array.isArray(k)?k:[k,k,k];
for(const name of['idle','watched','walk','weak','vanish','appear','gesture','hurt']){const A=m.anims[name],keys={...A.keys},set=(b,c,ks)=>keys[b]={...keys[b],[c]:ks};
 for(const[b,v]of Object.entries(LIFT))set(b,'r',(keys[b]?.r??hold(A.length,[0,0,0])).map(([t,r])=>[t,r.map((x,i)=>v[i]+x*.4)]));
 set('cloth','p',hold(A.length,OVER));
 for(const b of['halo','halo_eye'])set(b,'p',(keys[b]?.p??hold(A.length,[0,0,0])).map(([t,p])=>[t,p.map((x,i)=>x+OUT[i])]));
 set('halo','s',(keys.halo?.s??hold(A.length,1)).map(([t,k])=>[t,all3(k).map(x=>x*RING)]));
 m.anims[name+'_1']={...A,keys}}
// his ring is already bare and large there, so it is knocked less far out, where it is
Object.assign(m.anims.hurt_1.keys,{halo:{p:hold(HURT,OUT),s:[[0,[1,1,1]],[.04,[1.65,.6,1]],[.22,[1.55,.65,1]],[.28,[.85,1.15,1]],[.36,ONE],[HURT,ONE]].map(([t,k])=>[t,k.map(x=>x*RING)])},halo_eye:{p:hold(HURT,OUT)}});
m.anims.death_1={length:DEATH,loop:'hold',keys:fall(true)};
const rest=c=>c=='s'?[1,1,1]:[0,0,0];
for(const end of['','_1']){const W=m.anims['weak'+end].keys,S=m.anims['idle'+end].keys,start={},up={},hit={};
 // from how he stands into the weak pose over a second, and back
 for(const[b,ch]of Object.entries(W))for(const[c,ks]of Object.entries(ch)){const a=all3(S[b]?.[c]?.[0][1]??rest(c)),z=all3(ks[0][1]),ramp=[0,.25,.5,.75,1].map(t=>{const e=t*t*(3-2*t);return[t,a.map((v,i)=>+(v+(z[i]-v)*e).toFixed(3))]});
  (start[b]??={})[c]=ramp;(up[b]??={})[c]=ramp.map(([t],i)=>[t,ramp[4-i][1]])}
 // the usual flinch would stand him up again: the same knocks, laid over the weak pose
 for(const[b,ch]of Object.entries(hurt))for(const[c,ks]of Object.entries(ch)){const base=all3(W[b]?.[c]?.[0][1]??S[b]?.[c]?.[0][1]??rest(c));
  (hit[b]??={})[c]=ks.map(([t,v])=>[t,all3(v).map((x,i)=>+(c=='s'?base[i]*(1+(x-1)*.5):base[i]+x).toFixed(3))])}
 Object.assign(m.anims,{['weak_start'+end]:{length:1,loop:'once',keys:start},['weak_end'+end]:{length:1,loop:'once',keys:up},['weak_hurt'+end]:{length:HURT,loop:'once',keys:hit}})}
m.pack();m.id='frater';
export default m;
if(process.argv[1]&&realpathSync(process.argv[1])==fileURLToPath(import.meta.url))ship(m);
