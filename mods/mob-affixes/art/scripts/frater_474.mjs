// Frater 474, miniboss of Da'at, concept model. A silent ritual brother in a heavy dark robe; close up something in
// there is running. Under the hood a ring of light, over it a long wax-pale cloth whose eye holes are not where the
// light is; the robe is open and shows a corridor, not a body; one sleeve holds a hand too many; two shadow brothers
// repeat him late, and one of them is you. 16 units = 1 block, about 3.5 blocks to the hood tip. Facing -Z, +X is
// his right.
import fs from'node:fs';
import{Model,FACES,png,sh,mix,h2,strut,at}from'./frater_474_lib.mjs';

// ---- painters
const out=(c,f,g=0)=>[...sh(c,f=='down'?.6:f=='up'?1.12:1),g];
const seedOf=c=>Math.floor(Math.abs(c.from[0]*13.7+c.from[1]*3.1+c.from[2]*7.9+c.size[1]))%97;
const CLOTH=[35,30,42],WAX=[210,196,168],LIGHT=[150,238,255],DIM=[52,128,148],SICK=[128,120,46],GLASS=[60,82,84],VOID=[5,5,9];
/** Invented signs, 3 wide and 5 high: traces that end in points. */
const SIGNS=['101010111010010','010111010101101','110010011010110','101111000111101','010010111101010'];
/** His own numerals, 5 wide and 7 high, drawn as traces with a point at each loose end. */
const NUM={4:['...X.','..XX.','.X.X.','X..X.','XXXXX','...X.','...XX'],7:['XXXXX','....X','...X.','..X..','..X..','.X...','XX...']};
/** Heavy wool in deep folds, with thin lines of light run through it like embroidery or veins. */
const robe=({traces=1,hem=0,count=0,inner,k=1}={})=>(f,w,h,r,c)=>{const s=seedOf(c)+f.length,lane=Math.max(1,Math.floor(w*(.2+h2(s,4)*.6)));return(x,y)=>{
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
const linen=({holes,ring,torn,k=1}={})=>(f,w,h,r,c)=>{const s=seedOf(c);return(x,y)=>{
 if(torn&&y>h-1-Math.floor(h2(x+s,3)*4))return[0,0,0,-1];
 let v=k*[1.04,1,.93,.98,1.01,.89][(x+Math.floor(Math.sin(y*.17+x)*.8)+6)%6];if(h2(x+s,y*3)<.13)v*=.86;if(y>h*.75)v*=1-.3*h2(x,y>>1);
 if(x==0||x==w-1)return out(sh(y%3?SICK:WAX,.75*k),f);if((x==2||x==w-3)&&y%4<2)return out(sh(WAX,.55*k),f);
 if(f=='north'&&holes)for(const hx of[w*.28,w*.72-1]){const dx=x-Math.round(hx),dy=y-holes;
  if(dx>=0&&dx<2&&dy>=0&&dy<2)return[...VOID,0];if(dx>=-1&&dx<3&&dy>=-1&&dy<3)return out(sh(WAX,(x+y)%2?.45:.72),f)}
 if(f=='north'&&ring){ // eleven points in a ring, the eleventh missing
  const cx=(w-1)/2,cy=ring;for(let i=1;i<11;i++){const a=i/11*2*Math.PI,px=Math.round(cx-.5+Math.sin(a)*5.6),py=Math.round(cy-.5-Math.cos(a)*5.6);if(x>=px&&x<px+2&&y>=py&&y<py+2)return out(CLOTH,f)}
  }
 return out(sh(WAX,v),f,.04)}};
/** The light that shows through the weave, below and beside the eye holes. */
const shine=(f,w,h)=>(x,y)=>{if(f!='north')return[0,0,0,-1];const dx=x-(w-1)/2,dy=y-(h-1)/2,d=Math.hypot(dx,dy)/(w/2),a=(Math.atan2(dx,-dy)/(2*Math.PI)+1)%1,n=h2(x*3,y*7);
 if(d>.3&&a>.86&&a<.97)return[0,0,0,-1];if(d>.66&&d<.9)return[...LIGHT,1];if(d>.5&&d<1.08&&n<.4)return[...mix(LIGHT,WAX,.45),.7];if(d<.17)return[...LIGHT,1];return[0,0,0,-1]};
const light=(col=LIGHT,g=1)=>(f,w,h)=>(x,y)=>[...sh(col,(x+y)%3?1:.82),g];
/** Old glass with a thread of light in it. */
const glass=(fade=0)=>(f,w,h,r,c)=>{const s=seedOf(c);return(x,y)=>{if(fade&&h2(x+s,y+f.length)<fade*(1-y/h))return[0,0,0,-1];
 const mid=Math.floor(w/2);if(x==mid&&(y+s)%11<3)return[...((y+s)%11==0?LIGHT:DIM),(y+s)%11==0?1:.6];const ringy=(y+s)%7==0;return out(sh(GLASS,ringy?.55:x==0?1.45:x==w-1?.65:.95),f,.04)}};
const silk=(k=1)=>(f,w,h,r,c)=>(x,y)=>{const v=[1.2,1,.76,.94,1.06][(x+Math.floor(y*.2))%5]*(1-.4*y/Math.max(1,h))*k;return out(sh(SICK,v),f,.08)};
const flat=(col,g=0)=>(f,w,h,r)=>(x,y)=>out(sh(col,.9+r()*.2),f,g);
const wax=(k=1)=>(f,w,h,r,c)=>{const s=seedOf(c);return(x,y)=>{let v=k*[1.08,.96,.84][(x+s)%3];if(y%4==3)v*=.78;if(h2(x+s,y)<.1)v*=.8;return out(sh(WAX,v),f,.06)}};
const black=(f,w,h,r,c)=>{const s=seedOf(c);return(x,y)=>h2(x+s,y*5)<.015?[...LIGHT,1]:[...VOID,0]};
/** One lining for one face, the robe for the rest. */
const lined=(face,k)=>{const a=robe(),b=silk(k);return(f,w,h,r,c)=>f==face?b(f,w,h,r,c):a(f,w,h,r,c)};
const by=(face,A,B)=>(f,w,h,r,c)=>(f==face?A:B)(f,w,h,r,c);

const m=new Model('frater_474',512,512,474);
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
for(const s of[-1,1]){S('skirt'+(s<0?0:12),[-s*1.7,28,-5.2],[-s*3,14,-6.4],1,silk(.9),'lip');S('hem'+(s<0?0:12),[-s*3,14,-6.4],[-s*4.6,1,-8.6],1,silk(.9),'lip')}

// ---- inside: not a body, a corridor that goes further than the robe is deep
B('depth','hips',[0,14,0]);
for(let k=0;k<4;k++){B('frame'+k,'depth',[0,14,-4+2*k]);const hb=3.8-k*.8,ht=1.7-k*.33,y0=1+k*2.4,y1=26-k*4,z=-4+2*k,g=[1,.7,.48,.34][k],edge=(f,w,h)=>(x,y)=>[...sh(LIGHT,g*(f=='north'?((x+y)%7?.92:.6):.4)),[.9,.75,.6,.5][k]];
 for(const s of[-1,1])S('frame'+k,[s*hb,y0,z],[s*ht,y1,z],1,edge,'door');S('frame'+k,[-ht,y1,z],[ht,y1,z],1,edge,'door');S('frame'+k,[-hb,y0,z],[hb,y0,z],1,edge,'door')}
C('depth',[0,14,4.2],[11,28,1],black,{name:'far'});C('depth',[0,12,3.4],[1,2,1],light(),{name:'far_one'});

// ---- feet, bare and wax pale, with nothing above them
for(const s of[-1,1]){C('frater',[s*3.6,1,-6.5],[3,2,5],wax(.92),{rot:[0,s*-8,0],name:'foot'});B('toes'+(s<0?'l':'r')+'_fine','frater',[s*4,1,-9]);
 for(let i=0;i<3;i++)C('toes'+(s<0?'l':'r')+'_fine',[s*4+i-1,.6,-9.6+Math.abs(i-1)*.3],[1,1,2],wax(1-i*.06),{name:'toe'})}

// ---- torso: two halves that breathe round the slot
B('torso','hips',[0,27,0]);
for(const[s,n]of[[-1,'l'],[1,'r']]){B('chest_'+n,'torso',[s*5,33,1]);C('chest_'+n,[s*4,33,0],[5,13,8],by(s<0?'east':'west',black,robe()),{name:'chest'});
 S('chest_'+n,[s*5.6,39,-4.6],[s*1.7,27,-4.4],1,silk(.9),'lip');C('chest_'+n,[s*4.6,28,0],[5,2,9],robe({traces:0,k:.6}),{name:'girdle'});
 for(const[y,z]of[[31,-4.4],[35,-4.4]])C('chest_'+n,[s*3.2,y,z],[2,1,1],glass(),{name:'clasp'})}
C('torso',[0,33,2.5],[3,13,3],by('north',black,robe()));C('torso',[0,39,0],[13,2,8],robe({traces:0}));
// capelet, with his number across the shoulders
const number=(f,w,h,r,c)=>{const base=robe({traces:0,k:.5})(f,w,h,r,c);return(x,y)=>{if(f=='south'){const i=x-Math.floor((w-17)/2),j=y-2;if(i>=0&&i<17&&j>=0&&j<7&&i%6<5){const g=NUM['474'[Math.floor(i/6)]],px=i%6;
   if(g[j][px]=='X'){const n=[[1,0],[-1,0],[0,1],[0,-1]].filter(([a,b])=>g[j+b]?.[px+a]=='X').length;return n<2?[...LIGHT,1]:[...mix(DIM,LIGHT,.6),.9]}}}return base(x,y)}};
C('torso',[0,36.5,5],[19,9,2],number,{rot:[-6,0,0],name:'mantle'});
for(const s of[-1,1]){C('torso',[s*8.6,38,0],[5,2,10],robe(),{rot:[0,0,s*-28],name:'mantle'});C('torso',[s*10.4,35.4,0],[2,6,9],lined(s<0?'east':'west',.7),{rot:[0,0,s*18],name:'mantle'});
 C('torso',[s*6.4,37,-4.6],[6,5,1],robe({k:.9}),{rot:[0,0,s*-14],name:'mantle'});C('torso',[s*6.6,34.4,-4.9],[6,1,1],silk(),{rot:[0,0,s*-14],name:'mantle_edge'})}

// ---- head: a peaked hood round a dark hollow, and the ring where a face should be
B('head','torso',[0,41,0]);
C('head',[0,45.5,5],[12,13,2],robe());C('head',[0,45,3.6],[10,11,1],black,{name:'hollow'});
for(const s of[-1,1]){C('head',[s*5.8,45.5,0],[2,12,10],by(s<0?'east':'west',black,robe()),{rot:[0,0,s*4]});C('head',[s*3.4,52.2,0],[7,2,11],robe(),{rot:[0,0,s*-24]});
 C('head',[s*5.6,45.3,-5.3],[1,11,1],silk(),{rot:[0,0,s*4],name:'rim'});S('head',[s*5.3,50.8,-5.4],[0,53,-6],1,silk(),'rim')}
C('head',[0,51,.5],[9,1,9],black,{name:'hollow'});
S('head',[0,52,-1],[0,53,4],4,robe(),'peak',5);S('head',[0,53,4],[0,51,9],3,robe(),'peak',3);S('head',[0,51,9],[0,46,11],1,robe(),'peak',1);
B('halo','head',[1.4,44,-2.6]);
{const P=i=>[1.4+Math.cos(i/12*2*Math.PI)*4.8,44+Math.sin(i/12*2*Math.PI)*4.8,-2.6];for(let i=0;i<12;i++)S('halo',P(i),P(i+1),1,light(),'ring')}
C('halo',[1.4,44,-2.4],[2,2,1],light(),{rot:[0,0,45],name:'ring_eye'});
// the long cloth, in three lengths
B('cloth','head',[0,50,-5.8]);B('cloth_mid','cloth',[0,40,-6]);B('cloth_tip','cloth_mid',[0,32,-6.2]);
fine('cloth',[0,45,-5.8],[8,10,1],linen({holes:8}),{name:'veil'});
fine('cloth_mid',[0,36,-6],[8,8,1],linen({k:.97}),{name:'veil'});
fine('cloth_tip',[0,28,-6.2],[8,8,1],linen({ring:7,torn:1,k:.95}),{name:'veil'});
fine('cloth',[0,50,-6],[10,2,1],linen({k:.8}),{name:'band'});
B('gaze','cloth',[1.2,41,-6.6]);fine('gaze',[1.2,41,-6.6],[6,6,0],shine,{name:'gaze'});
// lappets of the same linen behind the cloth edges
for(const s of[-1,1])S('head',[s*4.6,50,-5],[s*6.6,40,-4.6],2,linen({k:.7}),'lappet',1);

// ---- arms: the right hand raised, the left held open below; wide sleeves lined in old yellow silk
const ARM={r:{Sh:[8,38,0],E:[14.5,30,-1],W:[13,35,-10]},l:{Sh:[-8,38,0],E:[-14,28.5,-2],W:[-11.5,27.5,-11]}};
function hand(bone,fbone,W,f,t,P,k=1,len=[6,7,6.5,5],curl=[.4,1,1.8,2.6]){
 const at3=(a,b,c=0)=>W.map((v,i)=>v+f[i]*a+t[i]*b+P[i]*c);
 S(bone,at3(-1,0),at3(3.5,0),4,wax(k),'palm',2);
 for(let i=0;i<4;i++){const b=1.8-i*1.25,a=at3(3.2,b),mid=at3(3.2+len[i]*.55,b*1.25,curl[i]*.4),end=at3(3.2+len[i],b*1.45,curl[i]*1.3);S(fbone,a,mid,1,wax(k*1.05),'finger');S(fbone,mid,end,1,wax(k*.92),'finger')}
 S(fbone,at3(1,1.8),at3(3.5,4,.8),1,wax(k),'thumb');S(fbone,at3(3.5,4,.8),at3(5.8,4.2,2),1,wax(k*.9),'thumb')}
const nz=v=>{const l=Math.hypot(...v);return v.map(x=>x/l)};
for(const[n,A]of Object.entries(ARM)){const s=n=='r'?1:-1,{Sh,E,W}=A,d=W.map((v,i)=>v-E[i]),yaw=Math.atan2(d[0],d[2])*180/Math.PI,pitch=-Math.atan2(d[1],Math.hypot(d[0],d[2]))*180/Math.PI;
 B('arm_'+n,'torso',Sh);B('forearm_'+n,'arm_'+n,E);B('sleeve_'+n,'forearm_'+n,E);B('hand_'+n,'forearm_'+n,W);B('fingers_'+n+'_fine','hand_'+n,W);
 S('arm_'+n,Sh,lerp(Sh,E,1.1),5,robe(),'upper',6);S('forearm_'+n,E,lerp(E,W,.95),3,robe({k:.7}),'fore',3);
 // the bell: two walls that deepen toward the wrist, lined inside, closed at the elbow
 const side=nz([d[2],0,-d[0]]);
 [[.16,7],[.42,11],[.68,16],[.9,21]].forEach(([t,D],i)=>{const p=lerp(E,W,t),off=2.2+i*.9;
  for(const q of[-1,1]){const x=p.map((v,k)=>v+side[k]*off*q);x[1]=p[1]+2-D/2;C('sleeve_'+n,x,[1,D,4],lined(q>0?'west':'east',1),{rot:[0,yaw,0],name:'sleeve'});
   C('sleeve_'+n,[x[0],p[1]+2-D,x[2]],[1,1,4],silk(1.15),{rot:[0,yaw,0],name:'sleeve_edge'})}
  C('sleeve_'+n,[p[0],p[1]+2.4,p[2]],[Math.round(off*2),1,4],robe(),{rot:[0,yaw,0],name:'sleeve_top'})});
 {const p=lerp(E,W,.14);C('sleeve_'+n,[p[0],p[1]-1.5,p[2]],[4,7,1],silk(.6),{rot:[0,yaw,0],name:'sleeve_back'})}
 // hands: the raised one points two fingers up, the lower one lies open
 if(n=='r')hand('hand_r','fingers_r_fine',W,nz([0,1,-.25]),[-1,0,0],[0,-.25,-1],1,[7,7.5,3,2.5],[0,0,3,3]);
 else hand('hand_l','fingers_l_fine',W,nz([.3,0,-1]),nz([1,0,.3]),[0,1,0],1,[6,7,6.5,5],[1,1.4,2,2.6]);
 A.d=d;A.side=side}
// one hand too many: it comes out of the right sleeve and holds the lining open from inside
{const{E,W}=ARM.r,wr=[W[0]+.8,22.5,-8.8];B('third','forearm_r',[wr[0]-3,wr[1],-4]);B('third_fingers_fine','third',wr);
 S('third',[wr[0]-3.6,wr[1]+3,-3],wr,2,wax(.6),'third_arm',2);
 hand('third','third_fingers_fine',wr,nz([1,-.05,-.55]),[0,1,0],nz([.45,0,.9]),.92,[3.6,4.6,4.4,3.4],[2,2.6,2.6,2.2])}
// ---- glass cords: they leave the robe like umbilicals and end in nothing
const CORDS=[[[8,28,5],[15,38,9],[20,35,8],[23,25,4],[20,16,0],[23,8,-4],[27,8,-6]],
 [[-8,28,5],[-14,40,8],[-18,48,5],[-23,47,1],[-26,40,-1],[-25,34,-3]],
 [[-6,22,6],[-14,16,9],[-19,7,7],[-18,2,1],[-23,1.5,-4],[-28,3,-6]],
 [[3,29,5],[9,31,14],[7,43,18],[2,52,16],[-3,55,10],[-3,54,4]]];
CORDS.forEach((p,k)=>{const n=p.length-1,half=Math.floor(n/2),a='cord'+k,b='cord'+k+'_tip';B(a,'torso',p[0]);B(b,a,p[half]);
 for(let i=0;i<n;i++)S(i<half?a:b,p[i],p[i+1],i<2?2:1,glass(i>=n-2?.55*(i-n+3)/1.5:0),'cord');
 C(a,p[0],[3,3,3],robe({traces:0,k:.7}),{rot:[45,45,0],name:'root_knot'});C(b,p[n],[1,1,1],light(),{rot:[45,45,0],name:'cord_end'})});
// eleven threads of glass drops at his girdle, the eleventh cut
for(let i=0;i<10;i++){const a=62+i*26.2,[dx,dz]=dirOf(a),p=[dx*7.6,27,dz*7.6*(dz>0?.95:.72)];B('drop'+i+'_fine','hips',p);const L=3+(i*7)%5;
 S('drop'+i+'_fine',p,[p[0]+dx*1.6,p[1]-L,p[2]+dz*1.6],1,glass(),'thread');C('drop'+i+'_fine',[p[0]+dx*1.6,p[1]-L-1,p[2]+dz*1.6],[1,2,1],light(LIGHT,.9),{name:'drop'})}

// ---- the brothers: shadows that stand behind him
const shade=(dissolve=0,col=[17,19,30])=>(f,w,h,r,c)=>{const s=seedOf(c);return(x,y)=>{const low=Math.max(0,1-(c.from[1]+c.size[1]*(1-y/h))/26);if(h2(x+s,y+f.length*7)<low*.9+.06)return[0,0,0,-1];
 const v=[1.3,1,.75][(x+s+(y>>3))%3];if(x==0&&y%2==0)return[...sh(DIM,.4),.4];return out(sh(col,v),f,.12)}};
const pale=(f,w,h)=>(x,y)=>{if(f=='north'&&(y==Math.floor(h*.3))&&(x==1||x==w-2))return[...VOID,0];return[...sh([60,66,82],x%3?1:.82),.2]};
// a copy of him
{const o=[21,0,26],P=(x,y,z)=>[o[0]+x,y,o[2]+z],b='brother';B(b,'root',P(0,0,0));
 for(const[y,w,h,d]of[[5,13,10,9],[15,11,10,8],[24,9,8,6]])C(b,P(0,y,0),[w,h,d],shade(1));C(b,P(0,34,0),[12,13,7],shade());C(b,P(0,45,0),[11,11,10],shade());S(b,P(0,50,0),P(0,54,5),4,shade(),'peak',4);
 C(b,P(0,40,-5.5),[7,17,1],pale,{name:'cloth'});
 for(const[n,A]of Object.entries(ARM)){const rel=v=>P(v[0]*.95,v[1]-1,v[2]*.9);B('brother_arm_'+n,b,rel(A.Sh));B('brother_fore_'+n,'brother_arm_'+n,rel(A.E));
  S('brother_arm_'+n,rel(A.Sh),rel(A.E),4,shade(),'b_upper',3);S('brother_fore_'+n,rel(A.E),rel(A.W),3,shade(),'b_fore',4);S('brother_fore_'+n,rel(A.W),rel(lerp(A.E,A.W,1.4)),2,pale,'b_hand',2)}}
// and one that is you: a player's build and face, hooded, holding his gesture
{const o=[-22,0,17],P=(x,y,z)=>[o[0]+x,y,o[2]+z],b='you';B(b,'root',P(0,0,0));
 for(const s of[-1,1])C(b,P(s*2,5.5,0),[4,11,4],shade(1,[24,30,58]));C(b,P(0,16.5,0),[8,11,4],shade(0,[30,56,66]));
 const face=(f,w,h)=>(x,y)=>{const u=x*8/w,v=y*8/h;if(f!='north')return[...sh([34,28,32],(x+y)%3?1:.7),.1];
  if(v>=4&&v<5&&((u>=1&&u<2)||(u>=6&&u<7)))return[...LIGHT,1];if(v>=4&&v<5&&((u>=2&&u<3)||(u>=5&&u<6)))return[...VOID,0];
  if(v<2||(v<3&&(u<1||u>=7)))return[...sh([52,36,28],x%2?1:.75),.2];if(v>=6&&v<7&&u>=2&&u<6)return[...[52,32,34],.2];return[...sh([132,110,100],(x*3+y)%4?1:.8),.25]};
 B('you_head',b,P(0,22,0));fine('you_head',P(0,26,0),[8,8,8],face,{name:'you_face'});
 C('you_head',P(0,30.6,.6),[10,2,10],shade());C('you_head',P(0,26,4.6),[10,10,1],shade());for(const s of[-1,1])C('you_head',P(s*4.6,26,.6),[1,9,9],shade());
 B('you_arm_r',b,P(5,21,0));B('you_fore_r','you_arm_r',P(7,16,0));S('you_arm_r',P(5,21,0),P(7.5,16,-.5),4,shade(0,[30,56,66]),'y_upper',4);S('you_fore_r',P(7.5,16,-.5),P(6.5,20,-5.5),3,wax(.45),'y_fore',3);
 B('you_arm_l',b,P(-5,21,0));B('you_fore_l','you_arm_l',P(-7,16,0));S('you_arm_l',P(-5,21,0),P(-7,15.5,-1),4,shade(0,[30,56,66]),'y_upper',4);S('you_fore_l',P(-7,15.5,-1),P(-5,15,-7),3,wax(.45),'y_fore',3)}

// ---- idle: he does not move, and everything about him does. Lights only swell slowly, nothing flashes.
const L=16,TAU=2*Math.PI,wave=(a,cycles=1,ph=0,n=12)=>[...Array(n*cycles+1)].map((_,i)=>[+(L*i/(n*cycles)).toFixed(4),a.map(v=>v*Math.sin((i/n+ph)*TAU))]);
/** A slow gesture at time t0, that others may copy d seconds late. */
const gest=(v,d=0)=>[[0,[0,0,0]],[3+d,[0,0,0]],[5+d,v],[8+d,v],[10.5+d,[0,0,0]],[L,[0,0,0]]];
const keys={};
ANG.forEach((a,i)=>{const[dx,dz]=dirOf(a);keys['skirt'+i]={r:wave([-dz*2.2,0,dx*2.2],3,i%2*.04)};keys['hem'+i]={r:wave([-dz*1.6,0,dx*1.6],3,-.12)}});
for(const[s,n]of[[-1,'l'],[1,'r']])keys['chest_'+n]={r:wave([0,s*-3.5,s*1.2],3)};
for(let k=0;k<4;k++)keys['frame'+k]={p:wave([0,.5*k,0],1,k*.2)};
keys.head={r:[[0,[0,0,0]],[6,[0,0,0]],[9,[2,0,9]],[13,[2,0,9]],[L,[0,0,0]]]};
keys.halo={r:[[0,[0,0,0]],[L,[0,0,360/12*4]]],s:[...Array(17)].map((_,i)=>[i,1+.05*Math.sin(i/8*TAU)])};
keys.gaze={p:[[0,[0,0,0]],[4,[-2,1,0]],[7,[-2,1,0]],[10,[.3,-3,0]],[13,[.3,-3,0]],[L,[0,0,0]]]};
keys.cloth={r:wave([1.2,0,0],3,.1)};keys.cloth_mid={r:wave([1.4,0,0],3,-.05)};keys.cloth_tip={r:wave([2,0,0],3,-.2)};
keys.arm_r={r:gest([-14,0,8])};keys.forearm_r={r:gest([-18,0,0])};keys.hand_r={r:gest([0,35,0])};keys.fingers_l_fine={r:wave([5,0,0],2)};
keys.brother_arm_r={r:gest([-14,0,8],1.6)};keys.brother_fore_r={r:gest([-18,0,0],1.6)};keys.you_arm_r={r:gest([-30,0,12],2.6)};keys.you_fore_r={r:gest([-30,0,0],2.6)};
keys.you_head={r:[[0,[0,0,0]],[11,[0,0,0]],[13,[2,0,9]],[15,[2,0,9]],[L,[0,0,0]]]};
keys.third={p:[[0,[0,0,0]],[7,[0,0,0]],[9,[.8,0,-.6]],[12,[.8,0,-.6]],[14,[0,0,0]],[L,[0,0,0]]]};keys.third_fingers_fine={r:wave([9,0,0],2,.3)};
CORDS.forEach((_,k)=>{keys['cord'+k]={r:wave([2,0,2.5],1,k*.23)};keys['cord'+k+'_tip']={r:wave([3,0,4],1,k*.23-.2)}});
for(let i=0;i<10;i++)keys['drop'+i+'_fine']={s:[[0,1],...[...Array(16)].map((_,j)=>[j+1,(j+1+10-i)%11<2?1.12:1])],r:wave([4,0,4],2,i*.1)};
// late phase: the cloth lifts and there is only the ring. 'behind': his head finds you while his back is turned
const hold=v=>[[0,[0,0,0]],[2,v],[3,v]];
m.anims={idle:{length:L,loop:'loop',keys},
 unveil:{length:3,loop:'hold',keys:{cloth:{r:hold([112,0,0])},cloth_mid:{r:hold([30,0,0])},cloth_tip:{r:hold([20,0,0])},halo:{p:hold([-1.4,0,-3]),s:[[0,1],[2,1.45],[3,1.45]]}}},
 behind:{length:3,loop:'hold',keys:{head:{r:hold([0,180,0])},gaze:{p:hold([-1,1,0])}}}};

for(const b of m.bones)for(const c of b.cubes)if(c.size.some(v=>Math.abs(v*(c.px||1)-Math.round(v*(c.px||1)))>1e-6))throw Error('broken size '+b.name+' '+c.size);
m.pack();
export default m;

const dir=new URL('../drafts/new_bosses/frater_474/',import.meta.url).pathname;fs.mkdirSync(dir,{recursive:true});
for(const A of Object.values(m.anims))for(const b of Object.keys(A.keys))if(!m.bones.some(x=>x.name==b))throw Error('no bone '+b);
fs.writeFileSync(dir+'frater_474.bbmodel',JSON.stringify(m.bbmodel()));fs.writeFileSync(dir+'frater_474.geo.json',JSON.stringify(m.geo()));fs.writeFileSync(dir+'frater_474.animation.json',JSON.stringify(m.gecko()));
fs.writeFileSync(dir+'frater_474.png',png(m.tw,m.th,m.tex));fs.writeFileSync(dir+'frater_474_glowmask.png',png(m.tw,m.th,m.glow));
console.log('bounds',JSON.stringify(m.bounds()),'boxes',m.bones.flatMap(b=>b.cubes).length,'bones',m.bones.length,'texture rows',m.used);
