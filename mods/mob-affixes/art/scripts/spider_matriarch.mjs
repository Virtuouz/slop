// The Crimson Matriarch (Netherite): flat and wide, close to the ground, legs folded high on both sides. One large pale
// face lies where the head should be, and behind it her brood moves under the skin of her back. Crimson only in the one
// seam that holds that skin shut.
import{Model,stone,sh,mix}from'./kit.mjs';
import{rng}from'./lib.mjs';
import*as L from'./spider_lib.mjs';
import{reach}from'./spider_star.mjs';

const sides=[[1,'right'],[-1,'left']];
const chit=L.rim(stone([116,106,108],[84,76,82],{streak:.3}),.42,.36),shin=L.rim(stone([150,140,136],[116,106,108],{streak:.2}),.34,.32),joint=L.rim(stone([52,46,54],[74,66,72]),.3,.26);
// her skin: thin and stretched, pale, a few grey veins, and dim shadows where something presses from inside
const skin=(base=[156,142,138],shadows=1)=>(f,w,h,r,c)=>{const b=L.hide(base,{veins:.7,vein:[112,90,100]})(f,w,h,r,c);
 const S=[...Array(Math.round(w*h/110*shadows))].map(()=>[r()*w,r()*h,2+r()*2.5]);
 return(x,y)=>{const v=b(x,y);let k=1;for(const[a,d,R]of S){const q=Math.hypot(x-a,(y-d)*1.2)/R;if(q<1)k=Math.min(k,.74+q*.2)}return[...sh(v.slice(0,3),k),v[3]]}};
// one of the brood seen through it: the dents of two eyes and a mouth, on whichever side looks out
const pressed=(f,w,h,r,c)=>{const b=skin([168,152,146],.3)(f,w,h,r,c);if(f!='up')return b;const ex=Math.round(w*.26),ey=Math.round(h*.34);
 return(x,y)=>{const v=b(x,y),eye=(Math.abs(x-ex)<1.2||Math.abs(x-(w-1-ex))<1.2)&&Math.abs(y-ey)<1,mouth=Math.abs(x-(w-1)/2)<1.6&&Math.abs(y-h*.72)<1.2;
  const edge=x==0||y==0||x==w-1||y==h-1;return[...sh(v.slice(0,3),eye?.6:mouth?.56:edge?.82:1.07),v[3]]}};
const crimson=(f,w,h,r)=>(x,y)=>[...sh([138,18,34],.8+r()*.4),.3];

// her face: real skin, asleep. X from 0 to 21 across, Y from 0 at the hairline to 25 at the chin. All of it is shading
const SKIN=[200,174,160],LASH=[92,62,66],LIP=[158,104,104];
const sleeper=(ox,oy,side=.8)=>(f,w,h,r)=>{const g=[...Array(w*h)].map(()=>r());return(x,y)=>{
 if(f!='north')return[...sh(SKIN,side+g[y*w+x]*.04),side>.9?.14:0];
 const X=x+ox,Y=y+oy,dx=Math.abs(X-10.5),right=X>10.5,e=Math.hypot(dx/11,(Y-12)/14),soft=(a,b,rx,ry)=>Math.max(0,1-Math.hypot((dx-a)/rx,(Y-b)/ry));
 let k=1.09-.36*e**2.6-.05*Y/25+(g[y*w+x]-.5)*.035,c=SKIN;const tint=(col,t)=>{c=mix(c,col,Math.min(1,t))};
 k+=.07*soft(0,4,8,4)+.09*soft(6,16,4,3)+.07*soft(0,24,3,2); // forehead, cheekbones, chin
 k-=.2*soft(4.5,10,4,2.4)+.1*soft(6.5,20,3,3); // eye sockets, the hollow of the cheek
 tint([196,128,120],.3*soft(6,17,3.5,3));
 // brows, thinning outward
 if(Y==(dx>5.5?9:8)&&dx>1.5&&dx<8)tint([112,82,74],dx>6.5?.35:.6);
 // closed lids: a round swelling, the lashes curving down in the middle
 k+=.13*soft(4.5,11.6,3.2,1.8);
 const lid=Math.abs(dx-4.5);
 if(lid<=2.5&&Y==(lid<1.5?13:12))tint(LASH,lid<1.5?.92:.7);else if(lid<=1.5&&Y==14)k*=.9;
 // the nose: a lit ridge, a shaded side, the tip and nostrils
 if(Y>=10&&Y<=17){if(dx<1)k*=1.09;else if(dx<2)k*=right?.83:.92;}
 if(dx<1&&(Y==16||Y==17))k*=1.07;
 if(Y==18){if(dx==1.5)tint(LASH,.7);else if(dx<1)k*=.93;else if(dx<3)k*=.9;}
 if(Y==19)k*=dx<2?.84:1;
 // the mouth, closed and soft
 if(Y==20&&dx<3&&dx>.5)tint(LIP,.55);
 if(Y==21&&dx<4)tint([106,64,70],dx>3?.5:.9);
 if(Y==22&&dx<3){tint(LIP,.6);k*=1.06;}
 if(Y==23&&dx<2.5)k*=.86;
 return[...sh(c,k),.22*(1-Math.min(1,e)*.5)]}};
// two of the brood can be made out: a small face with its mouth open, and a spread hand. Seen on the upper side only
export const QUARTERS=[['mask_upper_right',1,1],['mask_upper_left',-1,1],['mask_lower_right',1,-1],['mask_lower_left',-1,-1]];
const relief=(kind)=>(f,w,h,r)=>{const g=[...Array(w*h)].map(()=>r()),plain=k=>(x,y)=>[...sh([170,154,148],k+(g[y*w+x]-.5)*.07),0];
 if(f!='up')return plain(.86);
 const soft=(x,y,a,c,rx,ry)=>Math.max(0,1-Math.hypot((x-a)/rx,(y-c)/ry));
 const line=(x,y,p,q,t)=>{const vx=q[0]-p[0],vy=q[1]-p[1],u=Math.max(0,Math.min(1,((x-p[0])*vx+(y-p[1])*vy)/(vx*vx+vy*vy)));return Math.hypot(x-p[0]-u*vx,y-p[1]-u*vy)<t};
 return(x,y)=>{let k;const u=Math.abs(x-(w-1)/2);
  if(kind=='face'){const o=Math.hypot(u/(w*.44),(y-(h-1)/2)/(h*.48));
   k=o>1?.88:o>.84?.74:1.17-.2*o*o;                       // an oval standing out of a shadowed hollow
   if(o<=.84){if(y==4&&u>1&&u<5)k=1.34;                     // brow
    if(y>=5&&y<=6&&u>1&&u<4.5)k=.6;                          // shut eyes, deep set
    if(u<1&&y>=5&&y<=8)k=1.38;else if(u<2&&y>=6&&y<=8)k=.86; // nose
    if(y==9&&u<2)k=.72;
    if(y>=10&&y<=11&&u<2.5)k=y==10&&u<1.5?.44:.55;            // the mouth, open against the skin
    if(y==12&&u<2)k=1.18;}}
  else{const P=(a,c)=>[a*(w-1),c*(h-1)],F=[[[.34,.62],[.14,.3]],[[.46,.55],[.4,.08]],[[.6,.55],[.66,.08]],[[.72,.62],[.9,.22]],[[.34,.8],[.05,.62]]];
   const palm=(x,y)=>Math.hypot((x-(w-1)*.53)/(w*.24),(y-(h-1)*.72)/(h*.2))<1,hand=(x,y)=>palm(x,y)||F.some(([p,q])=>line(x,y,P(...p),P(...q),1.05));
   k=hand(x,y)?1.17:hand(x-1,y-1)||hand(x+1,y)||hand(x,y+1)?.66:.9;  // lit where it presses, shadow round it
   if(palm(x,y))k-=.22*soft(x,y,...P(.53,.7),w*.16,h*.12);}
  return[...sh([166,150,145],k+(g[y*w+x]-.5)*.05),k>1.1?.1:0]}};

/** The cocoon's height and half width at it, from the ground up: an egg about the size of her hitbox. */
const EGG=[[1,3],[5,11],[11,18],[19,21],[26,20],[33,16],[39,11],[45,6],[49,3],[51,1]],D=180/Math.PI,FACETS=16;
const wide=y=>{const i=Math.max(1,EGG.findIndex(e=>e[0]>=y)),[y0,r0]=EGG[i-1],[y1,r1]=EGG[i];return r0+(r1-r0)*(y-y0)/(y1-y0)};
/** A point on the egg, so far out from its skin. 0 degrees is her front. */
const at=(y,a,out=0)=>[Math.sin(a/D)*(wide(y)+out),y,-Math.cos(a/D)*(wide(y)+out)];
/** A thin plate lying on the egg, w by h, leaning as the egg does there. */
function patch(m,bone,y,a,w,h,out,mat,name,roll=0){const lean=Math.atan2(wide(y-h/2)-wide(y+h/2),h)*D,p=at(y,a,out);
 m.cube(bone,[p[0]-w/2,y-h/2,p[2]-.5],[w,h,1],mat,{name,rot:[+lean.toFixed(1),-a.toFixed(1),roll],pivot:p});}
/** A length of silk from a to b that lies flat against the egg. */
function strap(m,bone,a,b,w,mat,name='pod_wrap'){const unit=v=>{const n=Math.hypot(...v)||1;return v.map(t=>t/n)};
 const M=a.map((t,i)=>(t+b[i])/2),X=unit(b.map((t,i)=>t-a[i])),rad=Math.hypot(M[0],M[2])||1,out=unit([M[0]/rad,(wide(M[1]-1.5)-wide(M[1]+1.5))/3,M[2]/rad]);
 const dot=out.reduce((n,t,i)=>n+t*X[i],0),N=unit(out.map((t,i)=>t-X[i]*dot)),Y=[N[1]*X[2]-N[2]*X[1],N[2]*X[0]-N[0]*X[2],N[0]*X[1]-N[1]*X[0]];
 const len=Math.max(1,Math.ceil(Math.hypot(...b.map((t,i)=>t-a[i])))),rot=[Math.atan2(Y[2],N[2])*D,Math.asin(-X[2])*D,Math.atan2(X[1],X[0])*D].map(v=>+v.toFixed(2));
 m.cube(bone,[M[0]-len/2,M[1]-w/2,M[2]-.5],[len,w,1],mat,{name,rot,pivot:M});}
/** A band wound round the egg: from and to are [height, degrees]. */
function winding(m,bone,[y0,a0],[y1,a1],w,mat,out=1.2,n=Math.ceil(Math.abs(a1-a0)/30)){const p=t=>at(y0+(y1-y0)*t,a0+(a1-a0)*t,out);
 for(let i=0;i<n;i++)strap(m,bone,p(i/n),p((i+1)/n),w,mat);}
/** The weak state, a thing of its own: she is not drawn while it stands. */
/** Spun silk: fibres that run along its length, lit along the upper edge and shaded into the crease below. */
const spun=(tone,fibre=.14)=>(f,w,h,r)=>{const row=[...Array(h)].map(()=>(r()-.5)*fibre),g=[...Array(w*h)].map(()=>r());
 return(x,y)=>{const k=(1+row[y]+(g[y*(w>>0)+(x>>0)]>.86?.08:0))*(h<3?1:y==0?1.07:y==h-1?.8:1);return tone.map(v=>Math.min(255,v*k|0))}};
/** The weak state, a thing of its own: she is not drawn while it stands. */
function pod(m,{crimson}){
 const pale=spun([232,224,202]),grey=spun([212,200,176]),silk=spun([226,218,198],.3),dim=spun([188,176,152],.3),inside=spun([92,62,60]);
 m.bone('pod',null,[0,0,0]).bone('pod_skin','pod',[0,24,0]);
 // the body of it, smooth, and darker toward the ground
 for(let i=0;i+1<EGG.length;i++){const[y0,r0]=EGG[i],[y1,r1]=EGG[i+1],y=(y0+y1)/2,h=Math.ceil(Math.hypot(y1-y0,r1-r0))+1,w=Math.ceil((r0+r1)*Math.tan(Math.PI/FACETS))+1,k=.78+.22*Math.min(1,y/30);
  for(let j=0;j<FACETS;j++)patch(m,'pod_skin',y,j*360/FACETS,w,h,0,spun([214*k|0,203*k|0,178*k|0],.08),'pod');}
 // long wraps laid round it over one another, each a little askew
 m.bone('pod_hoops','pod',[0,24,0]);
 [[4,1,40],[8.5,2.5,190],[13,2,300],[17.5,3,90],[22,2,250],[26.5,3,10],[31,2.5,140],[35.5,3,320],[40,2,210],[44,2,60],[47.5,1,0]].forEach(([y,lean,turn],i)=>{const at_=a=>[Math.max(2,Math.min(50,y+lean*Math.sin((a+turn)/D))),a];
  for(let j=0;j<FACETS;j++){const a=(j+.5)*360/FACETS;if(y>17&&y<37&&(a<24||a>336))continue; // her face
   winding(m,'pod_hoops',at_(j*360/FACETS),at_((j+1)*360/FACETS),i%3==1?4:5,i%2?pale:grey,.5+(i%3)*.25,1);}});
 // her face, pushed out from under the silk: the same silk, drawn tight over brow, nose, cheeks and chin
 m.bone('pod_face','pod',[0,27,0]);
 {const bump=(x,y,cx,cy,rx,ry)=>Math.max(0,1-((x-cx)/rx)**2-((y-cy)/ry)**2);
  for(let y=19;y<=36;y++)for(let x=-6;x<=6;x++){const head=bump(x,y,0,27.5,7.4,9.6);if(!head)continue;
   const eye=Math.max(bump(x,y,-3,30,2.6,2.1),bump(x,y,3,30,2.6,2.1)),mouth=bump(x,y,0,22.5,2.4,3.2);
   const out=1.5+3.2*Math.sqrt(head)+1.6*bump(x,y,0,33,6.5,1.8)+2*bump(x,y,0,27,1.3,4.5)+.9*Math.max(bump(x,y,-3.5,25.5,2.4,2),bump(x,y,3.5,25.5,2.4,2))-2.4*eye-2.2*mouth;
   // shaded in the hollows and round the edge, lit on the ridges
   const k=eye>.5||mouth>.4?.34:eye>.05||mouth>.05?.6:head<.25?.74:Math.min(1.06,.8+.05*out);
   const front=-(Math.sqrt(Math.max(0,wide(y)**2-x*x))+out);
   m.cube('pod_face',[x-.5,y-.5,front],[1,1,4],spun([236*k|0,226*k|0,204*k|0],.05),{name:'pod_face',inflate:.05});}
  // strands that cross it
  strap(m,'pod_face',[-9,37,-wide(36)-1],[8,33,-wide(33)-3.4],2,pale);strap(m,'pod_face',[-10,20,-wide(21)-.6],[9,18,-wide(19)-1.2],2,grey);}
 // wrapped both ways over all, in three bands each
 for(const[bone,dir,mat,out]of[['pod_bands_a',1,pale,2],['pod_bands_b',-1,grey,2.4]]){m.bone(bone,'pod',[0,24,0]);
  for(let k=0;k<3;k++){const a=k*120+(dir<0?50:0)+62;winding(m,bone,[4,a],[47,a+dir*105],4,mat,out);}}
 // loose threads hold it to the ground, sagging, their ends frayed
 m.bone('pod_anchors','pod',[0,0,0]);
 [[14,34,40],[47,17,29],[71,41,47],[118,25,33],[152,44,42],[196,12,27],[228,37,50],[263,22,31],[291,43,37],[322,29,44],[348,15,30]].forEach(([a,y,far],i)=>{
  const from=at(y,a,1),b=a+(i%3-1)*14,foot=[Math.sin(b/D)*far,.3,-Math.cos(b/D)*far],mat=i%3==1?dim:silk;
  const p=t=>from.map((v,j)=>v+(foot[j]-v)*t-(j==1?Math.sin(Math.PI*t)*(3+i%4*1.4)*(1-t*.5):0));
  const thread=(a_,b_,thin)=>L.seg(m,'pod_anchors',a_,b_,1,1,mat,{name:'pod_thread',extra:0});
  for(let j=0;j<5;j++){const u=p(j/5),v=p((j+1)/5);v[1]=Math.max(.3,v[1]);u[1]=Math.max(.3,u[1]);thread(u,v);}
  for(const d of[-24,8,31]){const c=b+d,l=3+(i+d+30)%3;thread(p(.93),[foot[0]+Math.sin(c/D)*l,.2,foot[2]-Math.cos(c/D)*l]);}});
 for(const c of m.bones.find(b=>b.name=='pod_anchors').cubes)c.inflate=-.22;
 // broken in two steps: gashes with torn ends curling out, then her legs forcing their way through
 const gash=(bone,y,a,w,h,roll)=>{ // a ragged slit, widest in the middle
  const lean=Math.tan(roll/D),parts=Math.ceil(h/3);
  for(let i=0;i<parts;i++){const t=(i+.5)/parts-.5,wide_=Math.max(1,Math.round(w*(1-3.2*t*t))),dy=t*h,da=(dy*lean+(i%2?.7:-.7))/wide(y+dy)*D;
   patch(m,bone,y+dy,a+da,wide_,4,2.6+(i%2)*.1,inside,'pod_dark',roll/2);if(wide_>3&&i%3!=0)patch(m,bone,y+dy,a+da,wide_-3,3,3+(i%2)*.1,crimson,'pod_raw',roll/2);}
  for(const[i,[dy,da,dx,dz]]of[[h*.4,-6,-3,6],[h*.1,9,4,5],[-h*.3,-8,-4,4],[-h*.45,5,2,7],[h*.5,3,1,4]].entries()){const p=at(y+dy,a+da,3),o=at(y+dy,a+da+dx*3,3+dz);
   L.seg(m,bone,p,[o[0],o[1]+(i%2?3:-4),o[2]],2,1,i%2?dim:silk,{name:'pod_thread',extra:0});}};
 m.bone('pod_split_1','pod',[0,24,0]);gash('pod_split_1',30,-48,5,17,24);gash('pod_split_1',17,62,4,14,-30);gash('pod_split_1',26,165,4,13,12);
 m.bone('pod_split_2','pod',[0,24,0]);gash('pod_split_2',14,-12,8,15,-20);gash('pod_split_2',33,48,6,18,34);gash('pod_split_2',22,-118,7,20,-16);gash('pod_split_2',36,128,5,14,22);
 {const skin_=L.limb([150,132,128]),claw=L.limb([74,56,60]);
  for(const[y,a,bend]of[[28,-50,7],[17,60,-6],[33,48,5],[20,-116,-8]]){const b=at(y,a,0),k=at(y+bend,a+6,9),f=at(y+bend-9,a+10,13);
   L.seg(m,'pod_split_2',b,k,3,3,skin_,{name:'pod_leg'});L.seg(m,'pod_split_2',k,f,2,2,claw,{name:'pod_leg',extra:0});}}
 // silk drawing shut round her as she spins
 m.bone('wisps',null,[0,0,0]).bone('wisps_a','wisps',[0,24,0]).bone('wisps_b','wisps',[0,24,0]);
 for(const[bone,dir,mat]of[['wisps_a',1,silk],['wisps_b',-1,dim]])for(let k=0;k<5;k++){const a=k*72+(dir<0?36:0);winding(m,bone,[3,a],[47,a+dir*200],2,mat,3);}
 // the same wall again, closing over her row by row at the end of the spinning, so that the swap doesn't show
 const wall=m.bones.find(b=>b.name=='pod_skin').cubes;
 for(let i=0;i*FACETS<wall.length;i++){m.bone('wisps_row_'+i,'wisps',[0,(EGG[i][0]+EGG[i+1][0])/2,0]);
  m.bones.at(-1).cubes.push(...wall.slice(i*FACETS,(i+1)*FACETS).map(c=>({...c,name:'pod_row'})));}
 // what it falls to when it tears: eight ragged pieces of the wall
 m.bone('shreds',null,[0,0,0]);
 for(let k=0;k<8;k++){const b='shred_'+(k+1),a=k*45+10,y=k%2?33:17,p=at(y,a,1);m.bone(b,'shreds',p);
  patch(m,b,y,a,9,11,1,pale,'pod_shred',k%2?18:-22);patch(m,b,y-8,a+8,4,8,1.4,grey,'pod_shred',k%2?-30:26);
  L.seg(m,b,at(y+4,a-9,1),at(y-12,a-14,4),1,1,silk,{name:'pod_thread'});}}
export function matriarch(extra){
 const m=new Model('spider_netherite',512,512,71),r=rng(31),R=(a,b)=>a+r()*(b-a);
 const{seg,hide,flesh,silk,shroud,oldSilk,strand,bone,skull,fang,lock}=L;
 m.bone('root',null,[0,0,0]).bone('body','root',[0,12,0]);
 const B=(b,f,s,mat,name,o={})=>m.cube(b,f,s,mat,{name,...o});
 // ---- the front body: soft, ridged, sunk between the legs
 const dark=L.skinfold([112,96,102],{vein:[70,40,62],veins:.6,folds:1.1});
 L.blob(m,'body',[0,11.5,-11],[26,12,20],dark,r,'thorax');
 // ---- the back: a heavy sac that sags to the ground behind, its skin drawn in folds
 m.bone('abdomen','body',[0,12,-3]);
 const sac=L.skinfold([166,148,144],{vein:[112,70,96],veins:1,folds:.9});
 L.blob(m,'abdomen',[0,13,16],[40,15,32],sac,r,'sac');
 L.blob(m,'abdomen',[2,10,32],[28,10,11],L.skinfold([150,130,132],{vein:[104,58,84],veins:1.2,folds:1.3}),r,'sac_tail');
 L.blob(m,'abdomen',[0,13,0],[20,9,10],dark,r,'waist');
 for(const[s]of sides){L.blob(m,'abdomen',[s*18,9,14+s*3],[10,11,18],sac,r,'flank');
  L.sag(m,'abdomen',[s*13,21,6],[s*22,8,28+s*4],4,r,{name:'strand',hang:1});}
 // ---- the one crimson thing: the seam down her back, pulled tight across
 {let p=[0,23.2,3];for(const q of[[1.5,23.4,11],[-1.2,23.5,19],[1,23.2,27],[0,19.6,31],[-.6,17.4,35.5],[0,13,38.4]])p=seg(m,'abdomen',p,q,1,1,crimson,{name:'seam',extra:0});
  for(let i=0;i<7;i++){const z=5+i*3.6,x=Math.sin(i*1.7);B('abdomen',[x-3.5,23,z],[7,1,1],crimson,'stitch',{rot:[0,R(-24,24),0]});}}
 // ---- the brood: seven that press up through the skin, each moving by itself
 const BROOD=[[-10,21.5,10,13,6,15,-6,16,'face'],[10.5,22,15,14,5,15,6,-24,'hand'],[-8,22,23,8,5,8,4,-18],[11,18,26,8,6,9,-10,38],[-20,12,11,7,8,9,26,0],[20,11,19,7,8,8,-24,0],[4,15,34,8,6,7,0,12]];
 BROOD.forEach(([x,y,z,w,h,d,roll,yaw,kind],i)=>{const n='brood_'+(i+1),p=[x,y,z];m.bone(n,'abdomen',p);
  if(kind){B(n,[x-w/2,y-h/2,z-d/2],[w,h,d],relief(kind),'brood_'+kind,{rot:[4,yaw,roll]});return;}
  B(n,[x-w/2,y-h/2,z-d/2],[w,h,d],pressed,'brood',{rot:[i==6?30:R(-8,8),yaw,roll]});
  B(n,[x-w/2+1,y-h/2-1,z-d/2+1],[w-2,h,d-2],skin([150,136,134],.5),'brood_under',{rot:[R(-6,6),yaw+45,roll]});});
 // ---- the head is a face. Large, pale, tipped up a little at whoever stands before it
 const hz=-20;m.bone('look','body',[0,15,hz]).bone('head','look',[0,15,hz]);
 B('head',[-9,7,-27],[18,14,9],hide([138,126,128]),'neck');
 m.bone('mask','head',[0,15,-28]);
 // one soft oval, all of one depth: a box for each run of rows of the same width, sharing one painting
 const W=22,H=26,y0=3,z=-31,tilt=14,pv=[0,y0+4,z+3],turn={rot:[tilt,0,0],pivot:pv};
 const RUNS=[[0,1,10],[1,1,12],[2,1,14],[3,2,16],[5,2,18],[7,3,20],[10,9,22],[19,3,20],[22,1,18],[23,1,16],[24,1,14],[25,1,10]]; // [row from the chin, rows, width]
 // cut in four, so that it can open like a flower before she strikes: each quarter a bone hinged at its outer corner
 const raw=(f,w,h,r)=>{const g=[...Array(w*h)].map(()=>r());return(x,y)=>[...sh([112,26,40],.55+g[y*w+x]*.6),0]};
 const half=(px)=>(paint)=>(f,w,h,r,c)=>(f=='south'?raw:paint)(f,w,h,r,c);
 for(const[qn,sx,sy]of QUARTERS)m.bone(qn,'mask',[sx*9,y0+13+sy*10,z+3]);
 const quarter=(sx,sy)=>QUARTERS.find(q=>q[1]==sx&&q[2]==sy)[0];
 for(const[y,h,w]of RUNS)for(const[a,b,sy]of[[y,Math.min(y+h,13),-1],[Math.max(y,13),y+h,1]])if(b>a)for(const sx of[1,-1]){
  const ox=(W-w)/2+(sx>0?w/2:0),oy=H-b;B(quarter(sx,sy),[sx>0?0:-w/2,y0+a,z],[w/2,b-a,4],half()(L.stitched(W,H,ox,oy,sleeper(ox,oy),1)),'face',turn);}
 for(const sx of[1,-1])B(quarter(sx,-1),[sx>0?0:-1,y0+9,z-1],[1,5,1],sleeper(W/2-(sx>0?0:1),H-14,.98),'face_nose',turn);
 // it is not hers: sewn on round the rim, curling away, and it does not reach the edges of what wears it
 const under=L.skinfold([112,94,94],{vein:[84,56,70],folds:1.4,veins:.6});
 L.blob(m,'head',[0,15,-23.5],[18,20,5],under,r,'under');
 L.curl(m,'mask',[-11,y0+2,z],22,22,L.skinfold([188,160,148],{folds:1.5,veins:0}),r,{});
 // the hair of whoever wore it, long, in ropes over the brow and down both sides
 const hair=(p,w,len,yaw,roll,n)=>m.cube('head',[p[0]-w/2,p[1]-len,p[2]-.5],[w,len,1],L.lock(n*1.7,{end:true,n:Math.round(w*.8),tone:n%3?[66,50,46]:[126,114,102]}),{name:'hair',rot:[0,yaw,roll],pivot:p});
 [[-11,29,-27,8,30,18,7],[11,29,-27,8,27,-18,-6],[-7,32,-25,9,16,6,24],[7,32,-25,9,13,-6,-30],[-13,26,-24,7,28,60,3],[13,26,-24,7,23,-60,-4],[0,33,-24,10,7,0,12]].forEach(([x,y,z_,w,len,yaw,roll],i)=>hair([x,y,z_],w,len,yaw,roll,i));
 for(const[s]of sides)L.sag(m,'head',[s*8,28,-30],[s*18,14,-20],3,r,{name:'silk',hang:1});
 for(const[s,n]of sides){const p=[s*8,8,-24];m.bone('jaw_'+n,'head',p);const k=seg(m,'jaw_'+n,p,[s*11,4,-31],3,3,joint,{name:'mandible'});seg(m,'jaw_'+n,k,[s*4,1.5,-35],2,2,fang,{name:'fang'});}
 // ---- legs folded high on both sides: hip at the flank, knee far over the back, the foot out and down
 const rest={};
 const LEG=[['blade',[10,12,-18],[23,33,-28],[31,19,-37],[28,.8,-43]],['leg_1',[12,11,-11],[27,36,-15],[33,21,-18],[33,.8,-19]],
  ['leg_2',[13,11,-3],[28,37,4],[33,22,9],[33,.8,10]],['leg_3',[12,11,2],[25,35,21],[30,20,33],[30,.8,40]]];
 for(const[base,...pts]of LEG)for(const[s,n]of sides){const name=base=='blade'?'blade_'+n:`${base}_${n}`;
  const[hip,knee,joint_,foot]=pts.map(p=>[p[0]*s,p[1],p[2]]);
  const u=[foot[0]-hip[0],0,foot[2]-hip[2]],len=Math.hypot(...u),dir=u.map(v=>v/len);
  // the joints are moved into one upright plane through hip and foot, so that the leg can be solved
  const flatten=p=>{const d=(p[0]-hip[0])*dir[0]+(p[2]-hip[2])*dir[2];return[hip[0]+dir[0]*d,p[1],hip[2]+dir[2]*d]};
  const K=flatten(knee),J=flatten(joint_);
  const limbMat=L.limb([118,100,102]),farMat=L.limb([150,132,128]),fold=L.skinfold([104,84,90],{folds:1.8,veins:.4,vein:[78,40,60]}),fat=(rest.n=(rest.n||0)+1)%3==0?1:0;
  m.bone(name,'body',hip);L.living(m,name,hip,K,6+fat,4,limbMat,{r,bow:2.4,name:'thigh',hair:true});
  m.bone(name+'_lower',name,K);L.knuckled(m,name+'_lower',K,6+fat,fold,r,'knee');L.living(m,name+'_lower',K,J,4,3,limbMat,{r,name:'shin',hair:true});
  m.bone(name+'_foot',name+'_lower',J);L.knuckled(m,name+'_foot',J,4,fold,r,'ankle');
  {const mid=J.map((v,i)=>v+(foot[i]-v)*.62);mid[0]+=s*1.6;const c=seg(m,name+'_foot',J,mid,3,3,farMat,{name:'tarsus'});seg(m,name+'_foot',c,foot,2,2,L.limb([74,56,60]),{name:'claw',extra:0});}
  rest[name]={hip,knee:K,joint:J,foot,dir};}
 delete rest.n;
 // ---- silk: long locks off the edges of the sac, and the parcels she keeps
 for(const[x,y,z_,len,w,yaw,i]of[[-23,16,8,13,8,90,0],[23,15,14,13,8,-90,1],[-19,14,29,12,8,125,2],[18,14,31,12,8,-125,3],[0,13,39,11,9,180,4]]){
  B('abdomen',[x-w/2,y-len,z_-.5],[w,len,1],lock(i*2.3,{end:true,n:4}),'hair',{rot:[-8,yaw,R(-8,8)],pivot:[x,y,z_]});}
 const parcel=(b,p,w,h,d,rot)=>{m.bone(b,'abdomen',p);B(b,[p[0]-w/2,p[1]-h/2,p[2]-d/2],[w,h,d],shroud,'cocoon',{rot});B(b,[p[0]-w/2+1,p[1]-h/2+1,p[2]-d/2-2],[w-2,h-2,d+4],oldSilk,'cocoon_tail',{rot,pivot:p});};
 parcel('cocoon_a',[-19,19,29],7,6,9,[-16,28,18]);parcel('cocoon_b',[20,18,4],6,6,9,[10,-10,-22]);
 m.bone('cocoon_torn','abdomen',[14,19,31]);
 B('cocoon_torn',[10,16,27],[8,3,9],shroud,'shell_floor',{rot:[8,-20,-10]});B('cocoon_torn',[10,18,34],[8,4,2],oldSilk,'shell_end',{rot:[-14,-20,0]});
 B('cocoon_torn',[12,18,29],[4,4,4],skull,'trapped_skull',{rot:[-8,-18,14]});
 {const w=seg(m,'cocoon_torn',[16,20,31],[22,27,30],1,1,bone,{name:'arm'});m.bone('hand','cocoon_torn',w);B('hand',[w[0]-1.5,w[1]-.5,w[2]-1],[3,2,2],bone,'palm',{rot:[0,0,-30]});
  for(const[dx,l,a]of[[-1.5,3,26],[-.2,4,4],[1.2,3,-22]])B('hand',[w[0]+dx,w[1]+1,w[2]-.5],[1,l,1],bone,'finger',{rot:[-10,0,a]});}
 pod(m,{crimson});
 extra?.(m,{y0,z,turn,rest});
 L.fit(m);
 const dy=-Math.min(...m.quads().filter(q=>/_foot$/.test(q.b)).flatMap(q=>q.p.map(p=>p[1])));
 for(const b of m.bones){b.pivot=[b.pivot[0],b.pivot[1]+dy,b.pivot[2]];for(const c of b.cubes){c.from=[c.from[0],c.from[1]+dy,c.from[2]];c.pivot=[c.pivot[0],c.pivot[1]+dy,c.pivot[2]]}}
 for(const l of Object.values(rest))for(const k of['hip','knee','joint','foot'])l[k]=[l[k][0],l[k][1]+dy,l[k][2]];
 m.rest=rest;animate(m);return m;
}

// ---- moving. The face is never turned or shaken: the body glides level, and only the legs and the brood work.
const GROUP=[['blade_right','leg_2_right','leg_1_left','leg_3_left'],['blade_left','leg_2_left','leg_1_right','leg_3_right']];
function animate(m){
 const TAU=Math.PI*2,times=(len,n)=>[...Array(n+1)].map((_,i)=>+(len*i/n).toFixed(4));
 const legs=(keys,len,n,foot,body)=>{const ts=times(len,n);GROUP.forEach((g,gi)=>g.forEach(name=>{const A=ts.map(t=>{const b=body(t),f=foot(t,gi,name);return[t,reach(m.rest[name],f.map((v,i)=>v-b[i]))]});['','_lower','_foot'].forEach((s,i)=>keys[name+s]={r:A.map(([t,v])=>[t,v[i]])})}));keys.body={p:ts.map(t=>[t,body(t)])};};
 // the brood: each swells and shifts in its own time
 const brood=(keys,len,deep)=>{for(let i=1;i<=7;i++){const ts=times(len,24),f=i%3+1,ph=i*1.9,v=t=>Math.pow(Math.max(0,Math.sin(TAU*f*t/len+ph)),2);
   keys['brood_'+i]={s:ts.map(t=>[t,1+v(t)*.22*deep]),p:ts.map(t=>[t,[Math.sin(TAU*t/len+ph)*1.2*deep,v(t)*1.8*deep,Math.cos(TAU*t/len+ph)*1.2*deep]])}}};
 const idle={},il=6;
 legs(idle,il,24,()=>[0,0,0],t=>[0,-1+Math.cos(TAU*t/il),0]);brood(idle,il,1);idle.abdomen={s:times(il,12).map(t=>[t,1+.035*(1-Math.cos(TAU*t/il*2))/2])};
 for(const[s,n]of sides)idle['jaw_'+n]={r:[[0,[0,0,0]],[3,[0,0,0]],[3.3,[0,s*-8,s*10]],[3.6,[0,0,0]],[il,[0,0,0]]]};
 idle.hand={r:[[0,[0,0,0]],[3.8,[0,0,0]],[4.1,[18,0,10]],[4.4,[-4,0,0]],[4.7,[14,0,6]],[5.2,[0,0,0]],[il,[0,0,0]]]};
 const walk={},wl=2.4,S=14;
 legs(walk,wl,24,(t,g)=>{const u=(t/wl+g*.5)%1;if(u<.4){const x=u/.4;return[0,Math.sin(x*Math.PI)*8,S/2-S*(1-Math.cos(x*Math.PI))/2]}return[0,0,-S/2+S*(u-.4)/.6]},t=>[Math.sin(TAU*t/wl)*1.2,-1,0]);
 brood(walk,wl,.8);
 // up a wall: the body turns, the face stays upright and looks out from her back
 const mk=m.bones.find(b=>b.name=='mask'),climb={root:{r:[[0,[90,0,0]]],p:[[0,[0,48,0]]]},mask:{r:[[0,[90,180,0]]],p:[[0,[0,36-mk.pivot[1],6-mk.pivot[2]]]]}};
 m.anims={idle:{length:il,loop:'loop',keys:idle},walk:{length:wl,loop:'loop',keys:walk},climb:{length:1,loop:'hold',keys:climb}};
}

if(process.argv[1]?.endsWith('spider_matriarch.mjs')){
 const m=matriarch();L.write(m);
 const cocoon=/^(pod|wisps|shred)/,q=m.quads().filter(q=>!cocoon.test(q.b)),b=[0,1,2].map(i=>{const v=q.flatMap(q=>q.p.map(p=>p[i]));return((Math.max(...v)-Math.min(...v))/16).toFixed(2)});
 console.log('w h d',b.join(' x '),'boxes without cocoon',m.bones.filter(b=>!cocoon.test(b.name)).reduce((n,b)=>n+b.cubes.length,0));
}
