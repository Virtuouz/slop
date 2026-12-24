// Leather to Diamond: a woman who gives more of herself to the spirits with each tier. An own dress, made up for
// this world. Built in world space with today's bone names, so that today's animations still drive her.
// Green is for her magic only.
import{Model,sh,mix,wave}from'./kit.mjs';
import{soften}from'./witch_detail.mjs';
import{strut,limb,flame,light,jar,ground,GRN,PALE,DGRN}from'./witch_lib.mjs';

// ---- painters. Each material is drawn: folds, threads, cracks, rings. Light ridges, dark hollows.
const h2=(a,b)=>{const s=Math.sin(a*127.1+b*311.7)*43758.5453;return s-Math.floor(s)};
const out=(c,f,g=0)=>[...sh(c,f=='down'?.55:f=='up'?1.08:1),g];
/** Hanging cloth: folds that drift as they fall, loose threads, a torn hem with pale ends. */
export const shred=(base,{thread,torn=1,band}={})=>(f,w,h,r)=>{const seq=[1.55,1.05,.55,.85,1.3,.62,1.0],o=Math.floor(r()*7),drift=[...Array(h)].map(()=>r()<.16?(r()<.5?1:-1):0).map((s=>v=>s+=v)(0)),
 cut=[...Array(w)].map(()=>h>4&&torn?Math.floor(r()*Math.min(7,h*.45)):0),loose=[...Array(w)].map(()=>r()<.14);
 return(x,y)=>{let k=seq[((x+o+drift[y])%7+7)%7]*(y%2?.93:1.05),c=base;
  if(loose[x]&&thread&&(y+x)%5<3)c=thread,k=1.05;
  if(band&&h>7&&f!='up'&&f!='down'&&(y==h-6||y==h-5))c=band,k=(x+y)%2?1.2:.6;
  if(f!='up'&&f!='down'&&cut[x]){if(y>=h-cut[x])k*=.34;else if(y==h-cut[x]-1)c=thread||base,k=1.35}
  if(y==0)k*=1.25;return out(sh(c,k),f)}};
/** Coarse sackcloth: weave, holes, a stitched patch. */
export const sack=(base,patch)=>(f,w,h,r)=>{const g=[...Array(w*h)].map(()=>r()),px=Math.floor(r()*Math.max(1,w-4)),py=Math.floor(r()*Math.max(1,h-4));
 return(x,y)=>{let k=(y%2?1.16:.84)*(x%4==3?.66:x%4==0?1.22:1),c=base;const i=y*w+x;
  if(patch&&w>4&&h>4&&x>=px&&x<px+4&&y>=py&&y<py+4){c=patch;if(x==px||y==py||x==px+3||y==py+3){if((x+y)%2)return out([104,92,76],f)}}
  if(g[i]>.94)k=.3;if(y==0)k*=1.25;return out(sh(c,k),f)}};
const IVORY=[190,176,144];
/** Old bone: sutures that wander, cracks, a light upper edge and a shaded lower one. */
export const bonep=(base=IVORY)=>(f,w,h,r)=>{const cr=new Set();for(let k=0;k<Math.ceil(w*h/18);k++){let x=Math.floor(r()*w),y=Math.floor(r()*h);for(let n=2+r()*5;n>0&&y<h&&x>=0&&x<w;n--){cr.add(y*w+x);if(r()<.6)y++;else x+=r()<.5?-1:1}}
 const g=[...Array(w*h)].map(()=>r());return(x,y)=>{const i=y*w+x;let k=.86+g[i]*.24;if(cr.has(i))k*=.48;else if(cr.has(i-1)&&x)k*=1.18;if(y==0&&h>1)k*=1.15;if(y==h-1&&h>1)k*=.68;if(x==w-1&&w>2)k*=.8;return out(sh(base,k),f)}};
const bone=bonep(),oldbone=bonep([160,140,104]);
/** The front of a skull: two hollows under a brow, a nose slit, a row of teeth. */
const skullF=(base=IVORY)=>(f,w,h,r,c)=>{const b=bonep(base)(f,w,h,r,c);if(f!='north')return b;return(x,y)=>{const u=Math.min(x,w-1-x),m=(w-1)/2,dk=[20,12,14,0];
 if(h>2&&y==0)return[...sh(base,1.2),0];
 if(y>=1&&y<=Math.max(1,Math.floor(h*.5))&&u>=(w>4?1:0)&&u<=(w>4?2:0))return dk;
 if(h>3&&y==h-2&&Math.abs(x-m)<.8)return[46,32,28,0];
 if(h>2&&y==h-1)return x%2?[60,44,36,0]:[...sh(base,1.05),0];return b(x,y)}};
/** Horn: rings of uneven width, dark toward the root, a lit ridge along one side. */
export const horn=(base=[112,94,72])=>(f,w,h,r)=>{let y0=0;const ring=[...Array(h)].map(()=>{if(y0--<=0){y0=1+Math.floor(r()*3);return .5}return .95+r()*.35});
 return(x,y)=>{let k=ring[y]*(x==0?1.4:x==w-1?.66:1)*(.9+h2(x,y)*.2);return out(sh(base,k),f)}};
const wood=(f,w,h,r)=>{const col=[...Array(w)].map((_,i)=>(i%2?1.35:.7)*(.9+r()*.2));return(x,y)=>out(sh([84,60,42],col[x]*(h2(x,Math.floor(y/3))>.8?.6:1)),f)};
const cord=(f,w,h,r)=>(x,y)=>out((x+y)%3==0?[92,74,58]:(x+y)%3==1?[58,44,36]:[32,25,22],f);
/** Feathers: a pale shaft and barbs that slant away from it. */
const plume=(tip)=>(f,w,h,r)=>(x,y)=>{const m=Math.floor(w/2);let c=x<m?[54,50,66]:x>m?[24,22,32]:[54,50,66];if(y%5==4&&x!=m)c=sh(c,.62);if(tip&&y<h*.28)c=x<m?tip:sh(tip,.75);if(w>1&&x==m)c=[132,122,108];return out(c,f)};
const feather=plume(),feather2=plume([124,112,96]);
/** Dull brass: hammered pits and a bright rim. */
const brass=(f,w,h,r)=>(x,y)=>{let k=h2(x*3,y*7)>.7?.55:((x+y)%2?1.12:.9);if(y==0||x==0)k*=1.35;if(y==h-1&&h>1)k*=.6;return out(sh([160,122,52],k),f)};
const hide=(f,w,h,r)=>(x,y)=>{const cx=(w-1)/2,cy=(h-1)/2,d=Math.hypot(x-cx,y-cy)/(w/2);if(f!='north'&&f!='south')return out(sh([104,66,42],(x+y)%2?1.25:.7),f);
 let c=sh([178,150,108],.85+h2(x,y)*.3);if(d>.82)c=(Math.floor(Math.atan2(y-cy,x-cx)*5)%2)?[86,52,34]:[206,188,150];else if(Math.abs(d-.45)<.11)c=[128,52,36];else if(d<.18)c=[36,22,20];else if((x==Math.round(cx)||y==Math.round(cy))&&d>.45)c=[74,44,34];return out(c,f)};
/** A drum head: smooth stretched skin, darker where the hand strikes, laced at the edge. */
const drumHide=(f,w,h,r)=>(x,y)=>{if(f!='north'&&f!='south')return out((x+y)%3==0?[120,104,82]:[62,42,30],f);const cx=(w-1)/2,cy=(h-1)/2,d=Math.hypot(x-cx,y-cy)/(w/2);let c=sh([112,88,66],1.08-d*.3+(h2(x,y)>.85?-.12:0));
 if(x==0||y==0||x==w-1||y==h-1)c=(x+y)%4==0?[150,132,104]:[56,40,30];else if(x==1&&y%3==1||x==w-2&&y%3==2||y==1&&x%3==1||y==h-2&&x%3==2)c=[46,32,26];return out(c,f)};
/** A drilled bead string: every other bead another colour. */
const beads=cols=>(f,w,h,r)=>{const o=Math.floor(r()*cols.length);return(x,y)=>out(sh(cols[(Math.floor(y/1)+o+x)%cols.length],y%2?1.1:.85),f)};
const BEAD=beads([IVORY,[52,36,34],[140,58,40],[160,122,52]]);
const nail=(f,w,h,r)=>(x,y)=>out(y>h-2?[36,28,28]:sh([134,126,112],x?.8:1.15),f);
const ochre=shred([108,42,32],{thread:[188,150,104],torn:1});
/** An eye of the spirits: a ring of bone about a dark pupil. Some of them see. */
const eye=lit=>(f,w,h,r)=>(x,y)=>{if(f!='north')return out(sh([96,42,32],(x+y)%2?1.3:.7),f);const d=Math.hypot(x-(w-1)/2,y-(h-1)/2)/(w/2);
 if(d>1.05)return[64,30,28,0];if(d>.62)return[...sh(IVORY,y<h/2?1.1:.72),0];if(lit)return x==Math.floor(w/2)&&y==Math.floor(h/2)?[14,26,10,0]:[...(y<h/2?PALE:GRN),lit];return d<.3||w<4?[18,10,12,0]:[96,116,112,0]};
/** Her painted face. rows: w white clay, s clay in shade, k black paint, o ochre, e eye, m lips, d dot. */
const PAINT={w:[212,204,186],s:[158,146,130],k:[30,20,24],o:[142,50,34],e:[236,232,214],m:[96,44,40],d:[54,38,36]};
const face=rows=>(f,w,h,r,c)=>(x,y)=>{if(f!='north')return out(sh([54,40,38],(x+y)%2?1.2:.75),f);const ch=rows[y]?.[x]||'s';return[...PAINT[ch],ch=='e'?.12:ch=='w'?.05:0]};

// ---- the rig: today's bones, by today's names
const PARENT={root:null,body:'root',leg_left:'root',leg_right:'root',skirt_front:'body',skirt_back:'body',skirt_left:'body',skirt_right:'body',torso:'body',neck:'torso',look:'neck',head:'look',veil:'head',hood_tip:'head',hood_tip2:'hood_tip',hood_tip3:'hood_tip2',
 arm_left:'torso',forearm_left:'arm_left',hand_left:'forearm_left',arm_right:'torso',forearm_right:'arm_right',hand_right:'forearm_right',vial:'hand_right',staff:'hand_left',lantern:'staff',charm_bones:'body',charm_bottle:'body',charm_doll:'head',charm_horn:'head',charm_phial:'torso'};
function rig(id,P,seed){const m=new Model(id,512,512,seed);for(const[n,p]of Object.entries(PARENT))m.bone(n,p,P[n]||(p?m.bones.find(b=>b.name==p).pivot:[0,0,0]));return m}
const C=(m,b)=>(from,size,mat,o={})=>m.cube(b,from,size,/face|spirit_eye|flame|vial|animal|feather/.test(o.name||'')?mat:soften(mat,/skull|bone|tooth|fringe|tusk|spine|horn/.test(o.name||'')?.6:.62),{name:o.name||b,...o});
/** A box given by its middle. */
const at=(m,b,[x,y,z],[w,h,d],mat,o)=>C(m,b)([x-w/2,y-h/2,z-d/2],[w,h,d],mat,o);

/** A robe of hanging strips round an oval. Each strip has its own length, flare and cloth. */
function robe(m,{y,bottom,r0,r1,n,mats,cz=1,sq=.8,uneven=3,name='robe'}){for(let i=0;i<n;i++){const th=i*360/n+(h2(i,n)-.5)*14,a=th*Math.PI/180,s=Math.sin(a),c=Math.cos(a),low=bottom+h2(i,3)*uneven,flare=r1*(1+(h2(i,7)-.5)*.16);
  const top=[-r0*s,y,cz-r0*sq*c],end=[-flare*s,low,cz-flare*sq*c],l=Math.hypot(flare-r0,y-low),rx=Math.asin((flare-r0)*(1+(sq-1)*c*c)/l)*180/Math.PI,w=Math.round(2*Math.PI*(r0+flare)/2/n*1.25)+(i%3==0?1:0);
  const bone=c>.7?'skirt_front':c<-.7?'skirt_back':s>0?'skirt_left':'skirt_right',mid=top.map((v,k)=>(v+end[k])/2);
  at(m,bone,mid,[Math.max(2,w),Math.round(l)+1,1+(i%2)],mats[i%mats.length],{name,rot:[rx,th,(h2(i,11)-.5)*7]})}}
/** Long torn strips that hang loose over a robe, none as long as its neighbour. */
function tatters(m,{y,bottom,r0,r1,n,mats,cz=1,sq=.75}){for(let i=0;i<n;i++){const a=(i*360/n+h2(i,21)*20)*Math.PI/180,x=-Math.sin(a),z=-Math.cos(a)*sq,end=bottom+h2(i,22)*(y-bottom)*.55,top=y-h2(i,23)*3,t=(y-end)/(y-bottom),r=r0+(r1-r0)*t+.6;
  if(Math.cos(a)>.93)continue;const bone=Math.cos(a)>.7?'skirt_front':Math.cos(a)<-.7?'skirt_back':x<0?'skirt_left':'skirt_right';
  limb(m,bone,[[x*r0,top,cz+z*r0],[x*(r0+r)/2,(top+end)/2,cz+z*(r0+r)/2],[x*r,end,cz+z*r]],2,1,soften(mats[i%mats.length],.7),'torn_strip')}}
/** A human skull the size of a fist or more, turned by rot about its middle. */
function skull(m,b,[x,y,z],k,rot=[0,0,0],base){const s=v=>Math.max(1,Math.round(v*k)),o={name:'skull',rot,pivot:[x,y,z]},W=s(5),H=s(4);
 C(m,b)([x-W/2,y-H/2+.5,z-W/2],[W,H,W],skullF(base),o);C(m,b)([x-s(3)/2,y-H/2-s(1)+.5,z-W/2],[s(3),s(1),s(3)],skullF(base),o);C(m,b)([x-s(4)/2,y+H/2+.3,z-s(3)/2],[s(4),1,s(3)],bonep(base||IVORY),o);}
/** A beast's long skull, its nose downward. */
function beast(m,b,[x,y,z],k,rot=[0,0,0],{horns,base=IVORY}={}){const s=v=>Math.max(1,Math.round(v*k)),o={name:'beast_skull',rot,pivot:[x,y,z]},M=bonep(base),put=(f,sz,mat)=>C(m,b)([x+f[0]*k-s(sz[0])/2,y+f[1]*k-s(sz[1])/2,z+f[2]*k-s(sz[2])/2],sz.map(s),mat,o);
 put([0,1.5,0],[8,5,5],skullF(base));put([0,-3,-.5],[5,5,4],M);put([0,-7,-1],[3,4,3],M);put([0,-9.6,-1.2],[2,2,2],skullF(base));
 for(const q of[-1,1]){put([q*3.6,-.8,0],[2,3,3],M);put([q*1.6,-8.5,-2],[1,3,1],nail);
  if(horns){const R=rot[2]*Math.PI/180,go=([a,b2,c])=>[x+(a*q*Math.cos(R)-b2*Math.sin(R))*k,y+(a*q*Math.sin(R)+b2*Math.cos(R))*k,z+c*k];limb(m,b,horns(q).map(go),Math.max(2,3*k),1,horn([150,128,96]),'skull_horn')}}}
const smooth=(base)=>(f,w,h,r)=>{const cr=new Set();if(w>2&&h>2){let x=1+Math.floor(r()*(w-2)),y=Math.floor(r()*h*.5);for(let n=2+r()*4;n>0&&y<h;n--,y++){cr.add(y*w+x);if(r()<.45)x+=r()<.5?-1:1}}
 return(x,y)=>{let k=1.04-.14*(y/h)+(h2(x+w,y+h)-.5)*.07;if(y==0&&h>1)k*=1.1;if(x==w-1&&w>2)k*=.72;if(y==h-1&&h>2)k*=.74;if(cr.has(y*w+x))k*=.5;return out(sh(base,k),f)}};
const hollow=(f,w,h,r)=>(x,y)=>[...(y==h-1&&h>1?[44,32,28]:[13,9,11]),0];
/** A beast's skull, nose down, face to -Z: a broad crown, deep sockets under a brow, a long snout that narrows, teeth.
 *  rot turns it as one thing about p. */
function animal(m,b,p,{w=7,len=9,rot=[0,0,0],base=IVORY,horns,fangs}={}){const[x,y,z]=p,M=smooth(base),D=smooth(sh(base,.82)),o={name:'animal_skull',rot,pivot:p},put=(c,s,mat=M,n)=>C(m,b)([x+c[0]-s[0]/2,y+c[1]-s[1]/2,z+c[2]-s[2]/2],s,mat,n?{...o,name:n}:o),R=Math.round,q=w/7;
 const ch=R(w*.62),sw=Math.max(2,R(w*.56)),tw=Math.max(1,R(w*.34)),l1=R(len*.55),l2=len-l1,y0=-ch/2;
 put([0,0,.5],[w,ch,R(w*.6)]);put([0,ch/2,.9],[w-2,1,R(w*.5)],D);
 put([0,y0-l1/2+.5,-.3],[sw,l1+1,R(w*.45)]);put([0,y0-l1-l2/2+.5,-.6],[tw,l2+1,Math.max(2,R(w*.3))]);put([0,y0-len,-.8],[Math.max(2,tw+1),2,2],D);
 const e=Math.max(1,R(w*.26));for(const s of[-1,1]){const ex=s*(w/2-e/2-.6*q);put([ex,-ch*.12,-R(w*.6)/2+.45],[e,e,1],hollow,'animal_socket');put([ex,-ch*.12+e/2+.5,-R(w*.6)/2+.1],[e+1,1,1],M,'animal_brow');put([s*(w/2),-ch*.3,0],[1,Math.max(1,R(ch*.6)),R(w*.4)],D);
  for(let i=0;i<Math.max(2,R(len*.4));i++)put([s*(tw/2+.45),y0-l1-.4-i*1.4,-1.2],[1,1,1],D,'animal_tooth');
  if(fangs)limb(m,b,[[s*tw/2,y0-l1,-1],[s*(tw/2+2.2*q),y0-l1-1,-2.6],[s*(tw/2+2.6*q),y0-l1+3*q,-3.4]].map(c=>rotate(c,rot).map((v,k)=>v+p[k])),1.6,1,smooth(base),'animal_tusk');
  if(horns)limb(m,b,horns(s).map(c=>rotate(c,rot).map((v,k)=>v+p[k])),2,1,horn([138,116,86]),'animal_horn')}
 put([0,y0-l1*.95,-R(w*.45)/2-.05],[1,2,1],hollow,'animal_nose');}
/** The same turn a cube gets: about x, then y, then z. */
function rotate([x,y,z],[a,b,c]){const T=(u,v,d)=>{const C=Math.cos(d*Math.PI/180),S=Math.sin(d*Math.PI/180);return[C*u-S*v,S*u+C*v]};[y,z]=T(y,z,a);[z,x]=T(z,x,b);[x,y]=T(x,y,c);return[x,y,z]}
/** A string of things that hang: cord, then beads or bones. */
function string(m,b,[x,y,z],len,end){at(m,b,[x,y-len/2,z],[1,len,1],BEAD,{name:'beads',inflate:-.18});end?.(x,y-len,z)}
const boneEnd=(m,b,l=3,a=0)=>(x,y,z)=>{at(m,b,[x,y-l/2,z],[1,l,1],bone,{name:'bone_drop',rot:[0,0,a]});at(m,b,[x,y-l,z],[2,1,1],oldbone,{name:'bone_drop',rot:[0,0,a]})};
const tuft=(m,b,mat=feather)=>(x,y,z)=>{for(const[dx,l,a]of[[-.8,4,-14],[.3,6,2],[1.2,3,18]])at(m,b,[x+dx,y-l/2,z],[dx>.2&&dx<1?2:1,l,1],mat,{name:'feather',rot:[0,0,a]})};
/** A hand: a palm and long fingers that curl, all different. */
function hand(m,b,[x,y,z],dir,len=1,spread=1){const skin=(f,w,h,r)=>(i,j)=>out(j%2?[112,86,74]:sh([168,140,120],h2(i,j)>.7?.7:1),f);
 at(m,b,[x,y,z],[3,3,2],skin,{name:'palm'});for(let i=0;i<4;i++){const s=i-1.5,a=[x+s*.9*spread,y+dir*1.2,z],c=[x+s*1.6*spread,y+dir*(1.2+(2.6+(i==1?1:0))*len),z-1.2-(i%2)*.5];strut(m,b,a,c,1,skin,'finger');strut(m,b,c,[c[0]+s*.2,c[1]+dir*1.6*len,c[2]-.6],1,nail,'nail')}}
/** Fingers closed round the stick at p: the palm behind it, four fingers across its front, the thumb over them. */
function fist(m,[x,y,z]){const skin=(f,w,h,r)=>(i,j)=>out(sh([158,128,110],i==0&&w>2?1.18:j==h-1&&h>1?.66:h2(i,j)>.8?.84:1),f),put=(c,s,n,o)=>at(m,'hand_left',c,s,skin,{name:n,...o});
 put([x+1.7,y,z+.2],[2,4,3],'palm');for(let i=0;i<4;i++){const h=y+1.6-i*1.06;put([x-.1,h,z-1.5],[4,1,1],'finger',{inflate:(i%2)*-.08});put([x-1.7,h,z-.2],[1,1,3],'finger_tip',{inflate:-.04-(i%2)*.08});}
 put([x+.4,y+2.1,z-.6],[2,1,3],'thumb',{rot:[0,30,-12]});}
/** The lantern on its crooked stick. top: where the hook ends. */
function lantern(m,hand,pts,hang,k=1){limb(m,'staff',pts,2.4,1.6,wood,'staff');at(m,'staff',pts.at(-2),[3,3,3],cord,{name:'grip',rot:[0,30,12]});
 {const i=Math.max(1,pts.findIndex(p=>p[1]>=hand[1])),a=pts[i-1],b=pts[i],t=(hand[1]-a[1])/(b[1]-a[1]);fist(m,a.map((v,k)=>v+(b[k]-v)*t))}
 const[x,y,z]=hang,s=v=>Math.max(1,Math.round(v*k)),top=pts.at(-1);strut(m,'staff',top,[x,y+2,z],1,wood,'hook');
 at(m,'lantern',[x,y,z],[1,4,1],cord,{name:'chain'});const iron=(f,w,h,r)=>(i,j)=>out(sh([86,72,60],(i+j)%3==0?1.5:(i+j)%3==1?.65:1),f);
 const put=(dy,sz,mat,n)=>at(m,'lantern',[x,y-dy*k,z],sz.map(s),mat,{name:n});put(2.5,[5,1,5],iron,'cap');put(1.6,[3,1,3],iron,'cap');put(5.5,[3,5,3],flame(.95),'flame');put(8.6,[5,1,5],iron,'base');
 for(const[a,b]of[[-2,-2],[2,-2],[-2,2],[2,2]])at(m,'lantern',[x+a*k,y-5.5*k,z+b*k],[1,s(5),1],iron,{name:'post'});put(10,[2,2,2],bone,'drop')}
const vial=(m,[x,y,z])=>{at(m,'vial',[x,y,z],[2,3,2],jar(.9),{name:'vial'});at(m,'vial',[x,y+2,z],[1,1,1],cord,{name:'cork'})};
/** Wrapped feet: bindings crossing, nothing bare. */
function feet(m,x=3,z=0){const wrap=(f,w,h,r)=>(i,j)=>out((i+j*2)%5<2?[124,104,78]:(i+j*2)%5<4?[72,58,48]:[36,28,26],f);
 for(const[n,s,dz]of[['leg_left',-1,1],['leg_right',1,-1.5]]){strut(m,n,[s*2.4,9,1+z],[s*x,1,dz+z],3,wrap,'shin');at(m,n,[s*x,1,dz-1+z],[3,2,5],wrap,{name:'foot',rot:[0,-s*9,0]})}}

// ---- animations: today's, scaled, with the stick kept out of the ground
function finishLook(m,anims,k){if(m.id!='witch_diamond'){let i=0;for(const b of m.bones)for(const c of b.cubes)c.inflate-=(i++*5%11)*.012}
 ground(m.pack());m.anims=Object.fromEntries(Object.entries(anims).map(([n,A])=>[n,{...A,keys:Object.fromEntries(Object.entries(A.keys).map(([b,ch])=>{const c={...ch};if(c.p)c.p=c.p.map(([t,p])=>[t,p.map(v=>v*k)]);if(b=='staff')delete c.p;return[b,c]}))}]));
 const under=(b,n)=>b==n||(b&&under(m.bones.find(q=>q.name==b).parent,n)),low=()=>Math.min(...m.quads().filter(q=>under(q.b,'staff')).flatMap(q=>q.p.map(p=>p[1])));
 for(const[name,A]of Object.entries(m.anims)){const N=Math.round(A.length/.05),keys=[];let any=false;
  for(let i=0;i<=N;i++){const t=+(A.length*i/N).toFixed(4);m.pose=m.sample(name,t);const d=Math.max(0,-low()),M=m.matrix(m.bones.find(b=>b.name=='hand_left'));if(d>.05)any=true;keys.push([t,[M[4]*d,M[5]*d,M[6]*d]])}
  if(any)A.keys.staff={...A.keys.staff,p:keys};m.pose=null}
 return m}

// ================================================================ Leather: the hunched wanderer
export function leather(anims){const m=rig('witch_leather',{body:[0,11,1],torso:[0,14,2],neck:[0,23,-3],head:[0,25,-6],arm_left:[-6,23,-2],forearm_left:[-9,18,-4],hand_left:[-10,15,-9],arm_right:[6,22,-2],forearm_right:[9,16,-3],hand_right:[9,12,-8],
   leg_left:[-2.4,9,1],leg_right:[2.4,9,1],staff:[-10,15,-9],lantern:[-12,36,-13],hood_tip:[0,30,-3],hood_tip2:[1,30,0],hood_tip3:[2,28,3],charm_bones:[-3,14,-5],charm_bottle:[4,14,-4],charm_doll:[5,27,-7],charm_horn:[-5,27,-7],charm_phial:[-6,21,6],vial:[9,11,-9]},11);
 const rag=shred([38,35,39],{thread:[78,70,66]}),rag2=shred([25,23,29],{thread:[58,54,62]}),rag3=shred([70,24,24],{thread:[108,52,40]}),sk=sack([46,41,40],[62,24,22]),sk2=sack([32,29,31],[40,36,34]);
 tatters(m,{y:16,bottom:1,r0:6,r1:10,n:13,mats:[rag2,rag,rag2,rag3,rag],cz:2});
 robe(m,{y:15,bottom:2,r0:5,r1:9,n:11,mats:[rag,sk2,rag2,rag3],cz:2,uneven:5});
 // a bent back: each part further forward than the one under it
 at(m,'body',[0,14,2],[10,6,8],sk2,{rot:[-10,0,0]});at(m,'torso',[0,18.5,1],[10,8,8],rag,{rot:[-26,0,0]});at(m,'torso',[0,22.5,-.5],[12,7,8],sk,{name:'mantle',rot:[-38,0,3]});
 // her bundle: everything she owns, tied on her back
 at(m,'torso',[-1,26,5],[11,9,8],sk2,{name:'bundle',rot:[-30,8,-9]});at(m,'torso',[1,31,4],[9,3,4],rag3,{name:'roll',rot:[-30,8,14]});for(const x of[-4,3])at(m,'torso',[x,27,6],[1,11,9],cord,{name:'strap',rot:[-30,8,-9],inflate:-.1});
 for(const[x,y,z,a]of[[-6,23,3,-24],[-3,19,7,8],[5,22,6,30]])at(m,'torso',[x,y,z],[3,8,1],rag2,{name:'tatter',rot:[12,a,a*.5]});
 // shoulder rags
 for(const[x,l,a]of[[-7,8,-18],[-4.5,6,-7],[5,9,12],[7.4,6,24]])at(m,'torso',[x,23-l/2,-3+Math.abs(x)*.25],[3,l,1],x<0?rag2:rag3,{name:'tatter',rot:[-8,0,a]});
 // head: low and forward, wrapped, the face painted half white
 at(m,'head',[0,25,-7],[8,8,5],face(['ssssssss','kkkkkkkk','kkekkekk','wkkwwkkw','wwwowwww','wwwowwww','swmmmmws','sswowwss']),{name:'face'});
 at(m,'head',[0,29.8,-6],[10,3,8],rag,{name:'wrap',rot:[-4,0,-5]});at(m,'head',[.5,31.5,-4.5],[8,2,6],rag2,{name:'wrap',rot:[6,0,7]});at(m,'head',[0,25.5,-3],[10,9,4],rag2,{name:'wrap'});
 for(const s of[-1,1])at(m,'head',[s*4.7,24.5,-6.5],[2,s<0?11:9,4],s<0?rag2:rag,{name:'wrap_side',rot:[0,s*8,s*7]});
 at(m,'veil',[0,28.7,-9.8],[9,2,1],cord,{name:'brow_cord'});for(const[x,l]of[[-3.5,2],[3.5,3]])string(m,'veil',[x,28,-10],l,(a,b,c)=>at(m,'veil',[a,b-.5,c],[1,2,1],bone,{name:'bead_bone'}));
 // small horns, one higher than the other
 limb(m,'head',[[-3.6,30,-7],[-6.8,32.5,-7],[-7.4,35.5,-8.5]],2.4,1,horn(),'horn');limb(m,'head',[[3.6,30.5,-7],[6,33.5,-6],[5.4,35,-4.5]],2.4,1,horn(),'horn');
 // a rag trailing from her head
 limb(m,'hood_tip',[[1,31,-2],[2,29,3]],4,3,rag3,'tail');limb(m,'hood_tip2',[[2,29,3],[4,24,6]],3,2,rag,'tail');limb(m,'hood_tip3',[[4,24,6],[4,19,8]],2,1,rag2,'tail');
 string(m,'charm_horn',[-5.6,27,-8.5],5,tuft(m,'charm_horn'));string(m,'charm_doll',[5.6,27,-8.5],6,boneEnd(m,'charm_doll',3,-10));
 // arms in torn sleeves
 for(const[n,s,e,w]of[['left',-1,[-9.5,18,-4],[-10,15,-9]],['right',1,[9.5,16,-3],[9,12.5,-8.5]]]){const sh0=[s*6,23,-2];limb(m,'arm_'+n,[sh0,e],4,4,rag,'sleeve');limb(m,'forearm_'+n,[e,w],3,3,rag2,'forearm');
  for(const[t,l]of[[.15,6],[.55,4]]){const p=e.map((v,i)=>v+(w[i]-v)*t);at(m,'forearm_'+n,[p[0]+s*.6,p[1]-l/2,p[2]],[2,l,2],rag3,{name:'cuff_rag',rot:[0,0,s*6]})}}
hand(m,'hand_right',[9,12,-9],-1,.8);
 lantern(m,[-10,15,-9.5],[[-9,1,-7],[-10.5,10,-10],[-10,18,-9],[-12.5,28,-10],[-10.5,35,-12]],[-14,30,-13],1);strut(m,'staff',[-10.5,35,-12],[-14,33.5,-13],1,wood,'hook');
 // the rattle: a little skull on a bone handle, teeth on cords under it
 strut(m,'hand_right',[8.6,9,-8],[10.2,17.5,-11.5],1,bone,'rattle_bone');animal(m,'hand_right',[10.5,19.5,-12.4],{w:4,len:3,rot:[0,-24,-14]});
 at(m,'hand_right',[10.1,16.8,-11.2],[2,1,2],cord,{name:'binding',rot:[0,20,-10]});for(const[dx,l]of[[-1.8,4],[1.6,3],[.4,5]])string(m,'hand_right',[10.1+dx,16.8,-11.6],l,(x,y,z)=>at(m,'hand_right',[x,y-.6,z],[1,2,1],bone,{name:'tooth'}));
 vial(m,[9,9.5,-10]);
 string(m,'charm_bones',[-3,14,-6],4,boneEnd(m,'charm_bones',4,20));string(m,'charm_bottle',[4,14,-5.5],3,(x,y,z)=>skull(m,'charm_bottle',[x,y-2,z],.7,[0,-10,12]));string(m,'charm_phial',[-7,21,5],6,(x,y,z)=>at(m,'charm_phial',[x,y-2,z],[3,5,3],sk,{name:'pouch'}));
 at(m,'body',[0,13,2],[11,2,9],cord,{name:'belt'});
 feet(m,4,0);return finishLook(m,anims,1)}

// ================================================================ Gold: the drummer, the bone fringe over her eyes
export function gold(anims){const m=rig('witch_gold',{body:[0,14,1],torso:[0,18,1],neck:[0,29,-1],head:[0,32,-2],arm_left:[-7,28,0],forearm_left:[-12,23,-1],hand_left:[-12,20,-7],arm_right:[7,28,0],forearm_right:[12,23,-2],hand_right:[9,21,-9],
   leg_left:[-2.6,11,1],leg_right:[2.6,11,1],staff:[-12,20,-7],lantern:[-16,43,-9],hood_tip:[0,38,0],hood_tip2:[0,37,2],hood_tip3:[0,30,5],charm_bones:[-5,17,-5],charm_bottle:[4,17,-5],charm_doll:[6,35,-4],charm_horn:[-6,35,-4],charm_phial:[-6,28,5],vial:[7,16,-7]},23);
 const dk=shred([32,29,35],{thread:[76,68,66],band:[78,28,26]}),dk2=shred([42,37,40],{thread:[84,74,68]}),dk3=shred([22,21,27],{thread:[56,52,60]}),sk=sack([48,41,38],[66,26,22]),red0=shred([66,22,22],{thread:[100,46,36]});
 tatters(m,{y:20,bottom:.5,r0:6.5,r1:13,n:17,mats:[dk3,dk,dk3,dk2,dk3,red0]});
 robe(m,{y:19,bottom:1,r0:5.5,r1:12,n:13,mats:[dk,dk2,dk,dk3],uneven:3.5});
 at(m,'body',[0,17,1],[11,7,8],dk3);at(m,'torso',[0,23,.5],[10,9,7],dk2,{rot:[-6,0,0]});at(m,'torso',[0,27.5,0],[14,5,9],dk,{name:'mantle',rot:[-9,0,0]});
 // bead strings and a collar of teeth
 at(m,'torso',[0,27.2,-4.6],[11,1,1],cord,{name:'collar'});for(let i=0;i<9;i++){const x=-5+i*1.25,l=1+((i*5)%3);at(m,'torso',[x,27-l/2,-5.2],[1,l,1],bone,{name:'tooth',rot:[0,0,(i-4)*5]})}
 for(const[x,l]of[[-3.5,8],[3,10],[-1,6]])string(m,'torso',[x,28,-4.6],l,(a,b,c)=>at(m,'torso',[a,b-1,c],[2,2,1],bone,{name:'disc',rot:[0,0,45]}));
 // fringed cape
 for(let i=0;i<11;i++){const x=-7.5+i*1.5,l=10+Math.floor(h2(i,2)*7);at(m,'torso',[x,28-l/2,4.6+Math.abs(x)*-.1],[2,l,1],i%2?dk3:dk,{name:'cape',rot:[-7-h2(i,5)*5,0,x*1.2]})}
 // head: her painted mouth and chin show; a short fringe with gaps hangs over the eyes only
 at(m,'head',[0,32.5,-3],[8,8,6],face(['kkkkkkkk','kkkkkkkk','kkekkekk','kkkkkkkk','wwwwwwww','wwwsswww','swmmmmws','sswwwwss']),{name:'face'});
 at(m,'head',[0,36.5,-2.5],[11,3,9],dk3,{name:'headband',rot:[0,0,4]});at(m,'head',[0,36,-7],[11,2,1],darkBeads,{name:'bead_band',rot:[0,0,4]});
 at(m,'head',[0,31,1],[10,10,3],dk3,{name:'hair_cloth'});for(const s of[-1,1]){at(m,'head',[s*5,30.5,-3],[2,11,5],dk,{name:'side_cloth',rot:[0,0,s*6]})}
 for(const[x,l]of[[-3.5,3],[-2.2,2],[-.2,2],[1.1,1],[3.3,3]])at(m,'veil',[x,35.4-l/2,-6.6],[1,l,1],x>0?oldbone:bone,{name:'fringe',rot:[0,0,x*-2]});
 // feathers that fan up and out from the band, more on one side
 for(const[s,a,l]of[[-1,28,11],[-1,50,9],[-1,72,7],[1,22,13],[1,44,11],[1,64,9],[1,86,7]]){const R=a*Math.PI/180,x=s*(4+Math.sin(R)*l/2),y=37+Math.cos(R)*l/2;at(m,l>10?'hood_tip':'head',[x,y,-1-a*.01],[3,l,1],a%2?feather:feather2,{name:'feather',rot:[-6,0,-s*a]})}
 limb(m,'hood_tip2',[[0,36,2],[2,30,6]],4,3,dk2,'tail');limb(m,'hood_tip3',[[2,30,6],[1,21,7]],3,2,dk,'tail');
 string(m,'charm_horn',[-6.2,35,-5],9,tuft(m,'charm_horn',feather2));string(m,'charm_doll',[6.2,35,-5],7,boneEnd(m,'charm_doll',4,-8));
 for(const[n,s,e,w]of[['left',-1,[-12,23,-1],[-12,20,-7]],['right',1,[12.5,22,-2],[10,21,-9]]]){limb(m,'arm_'+n,[[s*7,28,0],e],4,4,dk2,'sleeve');limb(m,'forearm_'+n,[e,w],3,3,dk3,'forearm');
  for(const[t,l,a]of[[0,9,10],[.35,7,4],[.7,5,-4]]){const p=e.map((v,i)=>v+(w[i]-v)*t);at(m,'forearm_'+n,[p[0]+s*.8,p[1]-l/2,p[2]+.5],[3,l,1],t==.35?dk:dk2,{name:'sleeve_fall',rot:[0,s*30,s*a]})}
  for(const t of[.5,.85]){const p=e.map((v,i)=>v+(w[i]-v)*t);at(m,'forearm_'+n,p,[4,1,4],BEAD,{name:'bangle',rot:[0,20,s*30]})}}

 lantern(m,[-12,20,-7.5],[[-11,1,-4],[-12.5,12,-8],[-12,23,-7],[-14,35,-6],[-13,43,-9]],[-17,37,-10],1);strut(m,'staff',[-13,43,-9],[-17,40.5,-10],1,wood,'hook');
 // the drum hangs low at her side from its cord: a stretched hide, laced round the rim; the beater in the same hand
 strut(m,'hand_right',[10,21,-9],[13,18,-6],1,cord,'drum_cord');const drum=(w,h,d,a)=>at(m,'hand_right',[13.5,12.5,-5.5],[w,h,d],drumHide,{name:'drum_animal',rot:[0,-34,a],inflate:-(4-d)*.14});drum(11,7,3,0);drum(7,11,2,0);drum(9,9,4,0);
 for(const[x,y]of[[-3,-6.5],[0,-7],[3,-6.5]])tuft(m,'hand_right',feather)(13.5+x*.8,12.5+y,-5.5+x*.55);
 hand(m,'hand_right',[10,20.5,-9.5],-1,.55);strut(m,'hand_right',[9,23,-10.5],[8,13,-11],1,bone,'beater');at(m,'hand_right',[8,12,-11],[2,3,2],sk,{name:'beater_head',rot:[8,20,6]});
 vial(m,[7,15,-7.5]);
 at(m,'body',[0,19.5,1],[12,2,9],cord,{name:'belt'});for(const x of[-4,0,4])at(m,'body',[x,19.5,-4],[2,2,1],brass,{name:'disc',rot:[0,0,45]});
 string(m,'charm_bones',[-5,19,-5.5],7,(x,y,z)=>skull(m,'charm_bones',[x,y-2,z],.8,[0,14,-14]));string(m,'charm_bottle',[3,19,-6],9,tuft(m,'charm_bottle'));string(m,'charm_phial',[-6,28,5.5],10,boneEnd(m,'charm_phial',5,6));
 feet(m,4,0);return finishLook(m,anims,1.1)}
const darkBeads=(f,w,h,r)=>(x,y)=>out((x+y*2)%5==0?[150,136,110]:(x+y)%3==0?[72,26,24]:sh([38,32,36],x%2?1.3:.8),f);
const beadsBand=(f,w,h,r)=>(x,y)=>out(sh([IVORY,[140,58,40],[40,28,30],[160,122,52]][(x+y*2)%4],y?.8:1.15),f);

// ================================================================ Iron: she wears the beasts
export function iron(anims){const m=rig('witch_iron',{body:[0,15,2],torso:[0,20,2],neck:[0,31,-2],head:[0,33,-5],arm_left:[-9,31,0],forearm_left:[-16,26,-1],hand_left:[-17,23,-8],arm_right:[9,30,0],forearm_right:[15,23,-2],hand_right:[14,18,-8],
   leg_left:[-3,12,1],leg_right:[3,12,1],staff:[-17,23,-8],lantern:[-21,49,-9],hood_tip:[0,40,-2],hood_tip2:[0,40,2],hood_tip3:[0,32,7],charm_bones:[-5,18,-6],charm_bottle:[5,18,-6],charm_doll:[7,36,-7],charm_horn:[-7,36,-7],charm_phial:[-8,29,6],vial:[14,15,-10]},37);
 const k1=shred([33,30,34],{thread:[76,68,64]}),k2=shred([43,38,38],{thread:[86,76,68]}),k3=shred([21,21,28],{thread:[52,52,64]}),red=shred([74,24,24],{thread:[110,50,40]}),sk=sack([38,34,34],[58,22,20]);
 tatters(m,{y:24,bottom:.5,r0:9,r1:15.5,n:19,mats:[k3,k1,k3,k2,red],cz:2});
 robe(m,{y:20,bottom:1,r0:7,r1:14,n:15,mats:[k1,k2,k3,sk,k1,red],uneven:4.5,cz:2});
 robe(m,{y:30,bottom:13,r0:8,r1:13,n:11,mats:[k3,k1,k2],cz:3,sq:.6,uneven:6,name:'cloak'});
 at(m,'body',[0,18,2],[13,8,10],k3);at(m,'torso',[0,25,1],[13,10,9],k2,{rot:[-12,0,0]});at(m,'torso',[0,30,0],[19,6,11],k1,{name:'mantle',rot:[-18,0,0]});at(m,'torso',[0,32,4],[13,6,8],sk,{name:'hump',rot:[-24,0,6]});
 // black rags over the shoulders
 for(let i=0;i<14;i++){const x=-12+i*1.85;if(Math.abs(x)<3.5)continue;const l=4+Math.floor(h2(i,9)*6);at(m,'torso',[x,30-l/2,-4.5+Math.abs(x)*.12],[2,l,1],i%3?k3:k1,{name:'rag',rot:[-14,0,x*1.6]})}
 // on the shoulders: a long narrow horned one on her right hand's side of the stick, a broad tusked one on the other
 animal(m,'torso',[-12.5,35,-3],{w:6,len:9,rot:[34,32,24],base:[172,156,122],horns:s=>[[s*2,2,1],[s*5,5,2],[s*5.5,9,0],[s*3.5,11,-2]]});
 animal(m,'torso',[12.5,34,-3],{w:8,len:6,rot:[30,-36,-18],base:[150,132,104],fangs:true});
 // her face under the beast's skull: only the chin and mouth and the low paint
 at(m,'head',[0,33,-6],[8,8,6],face(['kkkkkkkk','kkkkkkkk','kkkkkkkk','kkkkkkkk','kkkkkkkk','owkwwkwo','wwmmmmww','swwkkwws']),{name:'face'});
 animal(m,'veil',[0,39.5,-10.6],{w:9,len:9,rot:[6,0,2],horns:s=>[[s*4,2,1],[s*7,4,1],[s*9,s<0?8:6,0],[s*8,s<0?12:9,-2]]});
 at(m,'head',[0,39,-4],[11,4,9],k2,{name:'headdress',rot:[-8,0,-3]});at(m,'head',[0,34,-1.5],[12,11,4],k3,{name:'headdress'});for(const s of[-1,1])at(m,'head',[s*5.2,32,-5],[2,13,5],s<0?k1:red,{name:'side_cloth',rot:[0,0,s*8]});
 for(const[x,a,l]of[[-5,34,9],[-2,12,11],[2,-8,9],[5,-30,11]])at(m,'hood_tip',[x,42+l/2-3,-1],[3,l,1],l>9?feather2:feather,{name:'feather',rot:[-14,0,a]});
 limb(m,'hood_tip2',[[0,39,2],[1,33,8]],5,4,k1,'tail');limb(m,'hood_tip3',[[1,33,8],[-1,22,11]],4,2,k2,'tail');
 string(m,'charm_horn',[-6.5,36,-7.5],10,(x,y,z)=>skull(m,'charm_horn',[x,y-2,z],.75,[0,20,16]));string(m,'charm_doll',[6.5,36,-7.5],8,tuft(m,'charm_doll',feather2));
 for(const[n,s,e,w]of[['left',-1,[-16,26,-1],[-17,23,-8]],['right',1,[15.5,23,-2],[14,18,-8]]]){limb(m,'arm_'+n,[[s*9,31,0],e],5,5,k1,'sleeve');limb(m,'forearm_'+n,[e,w],4,4,k2,'forearm');
  for(const[t,l,a]of[[0,11,12],[.3,9,5],[.6,7,-2],[.85,5,-9]]){const p=e.map((v,i)=>v+(w[i]-v)*t);at(m,'forearm_'+n,[p[0]+s*1.4,p[1]-l/2,p[2]+1],[3,l,1],t==.3?red:k3,{name:'sleeve_fall',rot:[0,s*(28+t*30),s*a]})}
  const p=e.map((v,i)=>v+(w[i]-v)*.65);at(m,'forearm_'+n,p,[5,2,5],bonep([172,154,118]),{name:'bone_cuff',rot:[10,20,s*34]})}
hand(m,'hand_right',[14,17.5,-8.5],-1,1.1,1.2);
 lantern(m,[-17,23,-8.5],[[-15,1,-5],[-17.5,13,-10],[-17,26,-8],[-19.5,40,-6],[-18,50,-9]],[-22,43,-10],1.15);strut(m,'staff',[-18,50,-9],[-22,47,-10],1,wood,'hook');
 animal(m,'staff',[-18,51,-8.5],{w:4,len:4,rot:[8,20,-12]});for(const[a,l]of[[-30,7],[35,6]])at(m,'staff',[-17.6+a*.06,46.5,-7],[2,l,1],feather,{name:'feather',rot:[0,0,a]});
 vial(m,[14,14,-10.5]);
 // a belt of tusks, and the line of small bones down her front
 at(m,'body',[0,21,2],[15,3,11],cord,{name:'belt'});for(const[x,a]of[[-6,-24],[-3.5,-10],[4,14],[6.5,30]]){limb(m,'body',[[x,20,-4.5],[x+a*.06,16,-6],[x+a*.16,13,-5.5]],2,1,bone,'tusk')}
 for(let i=0;i<6;i++)at(m,'body',[.2*(i%2),20-i*2.6,-6-i*.75],[i%2?4:5,1,1],i%2?oldbone:bone,{name:'spine_bone',rot:[6,0,i%2?9:-7]});
 string(m,'charm_bones',[-7,20,-6],8,(x,y,z)=>skull(m,'charm_bones',[x,y-2,z],.85,[0,24,-10]));string(m,'charm_bottle',[8,20,-5],7,boneEnd(m,'charm_bottle',5,-14));string(m,'charm_phial',[-9,29,7],11,(x,y,z)=>animal(m,'charm_phial',[x,y-3,z],{w:4,len:4,rot:[0,200,-10]}));
 feet(m,5,0);return finishLook(m,anims,1.25)}

// ================================================================ Diamond: the great robe, the raised arms, too many eyes
export function diamond(anims){const m=rig('witch_diamond',{body:[0,18,1],torso:[0,24,1],neck:[0,39,-1],head:[0,42,-3],arm_left:[-9,37,0],forearm_left:[-19,36,-2],hand_left:[-22,47,-6],arm_right:[9,37,0],forearm_right:[19,37,-2],hand_right:[21,49,-6],
   leg_left:[-3.5,14,1],leg_right:[3.5,14,1],staff:[-22,47,-6],lantern:[-30,56,-8],hood_tip:[0,56,-1],hood_tip2:[0,50,3],hood_tip3:[0,38,7],charm_bones:[-7,24,-7],charm_bottle:[7,24,-7],charm_doll:[10,47,-5],charm_horn:[-10,47,-5],charm_phial:[-8,35,6],vial:[21,45,-8]},41);
 const n1=shred([28,25,31],{thread:[72,62,66],band:[76,26,24]}),n2=shred([40,34,37],{thread:[82,70,64]}),n3=shred([19,19,26],{thread:[50,50,64]}),red=shred([68,22,23],{thread:[104,48,40],band:[92,30,28]}),ash=shred([52,50,52],{thread:[90,86,82]});
 // the great robe, two layers: a bell that the whole of her disappears into
 tatters(m,{y:32,bottom:.5,r0:10,r1:17,n:21,mats:[n3,n1,n3,n2,red],cz:2});
 robe(m,{y:30,bottom:.5,r0:8,r1:15.5,n:17,mats:[n1,n3,n2,n1,n3,red],uneven:2.5,cz:2,sq:.75});
 robe(m,{y:35,bottom:14,r0:8.5,r1:12.5,n:11,mats:[n3,n2,n1],uneven:8,cz:3,sq:.7,name:'cloak'});
 // grey strands at the hem, the first of what will close about her: thin, apart, none as long as another
 for(let i=0;i<14;i++){const a=(i*360/14+h2(i,4)*18)*Math.PI/180,x=-Math.sin(a),z=-Math.cos(a)*.75,top=7+h2(i,8)*13,bone=Math.cos(a)>.7?'skirt_front':Math.cos(a)<-.7?'skirt_back':x<0?'skirt_left':'skirt_right';
  limb(m,bone,[[x*(17-top*.3),top,2+z*(17-top*.3)],[x*17.5,top*.45,2+z*17.5],[x*19.5,.6,2+z*19]],1.6,1,soften(ash,.5),'strand')}
 at(m,'body',[0,25,1.5],[15,13,11],n3);at(m,'torso',[0,33,.5],[16,11,10],n1,{rot:[-4,0,0]});at(m,'torso',[0,38,.5],[22,5,11],n2,{name:'mantle'});at(m,'torso',[0,40,3],[26,6,4],n1,{name:'collar_high',rot:[-14,0,0]});
 // the line of bones down her front, growing smaller
 for(let i=0;i<13;i++){const y=38-i*2.75,w=Math.max(3,7-Math.floor(i/3))+(i%2),z=y>28?-6.2:-7.4-(28-y)*.34;at(m,i<4?'torso':'skirt_front',[.3*Math.sin(i*2),y,z],[w,1,1],i%3?bone:oldbone,{name:'spine_bone',rot:[0,0,i%2?8:-6]});at(m,i<4?'torso':'skirt_front',[0,y-1.3,z-.2],[2,1,1],oldbone,{name:'spine_knob'})}
 // bead falls on either side
 for(const[x,y,l]of[[-7,38,13],[-4.5,37,8],[5,37,10],[7.5,38,15]])string(m,'torso',[x,y,-6.5],l,boneEnd(m,'torso',3,x));
 skull(m,'torso',[-12,40.5,-2],1.1,[0,30,20]);skull(m,'torso',[12.5,40,-1],.95,[10,-30,-24],[164,144,108]);
 // face: a white chin and mouth, everything else in shadow
 at(m,'head',[0,42,-4],[8,9,6],face(['kkkkkkkk','kkkkkkkk','kkkkkkkk','kkkkkkkk','kkkkkkkk','kwwwwwwk','wwmmmmww','swwkkwws','sswkkwss']),{name:'face'});
 // the headdress: a tall arched board, wider than her head, full of eyes
 at(m,'head',[0,50,-3.5],[18,8,6],red,{name:'crown'});at(m,'head',[0,56,-3],[15,6,5],n2,{name:'crown'});at(m,'hood_tip',[0,61,-2.6],[11,5,4],red,{name:'crown'});at(m,'hood_tip',[0,64.5,-2.2],[6,3,3],n2,{name:'crown'});
 at(m,'head',[0,47,-7],[19,2,1],beadsBand,{name:'bead_band'});at(m,'head',[0,53.5,-6.2],[17,1,1],beadsBand,{name:'bead_band',rot:[0,0,-2]});
 for(const[x,y,s,l,b]of[[0,50.5,6,.95],[-6,49.5,4,0],[6.5,50,4,.8],[-4,56,4,.75],[3.5,57,5,0],[-8,53,3,0],[8,54,3,0],[0,56.5,2,0],[-1,61,4,0,'hood_tip'],[3.5,62,2,.8,'hood_tip'],[-4.5,60,2,0,'hood_tip']])at(m,b||'head',[x,y,b?-4.9:y>54?-6:-7],[s,s,1],eye(l),{name:'spirit_eye'});
 // the fringe of teeth that hides her eyes
 for(let i=0;i<13;i++){const x=-7.8+i*1.3,l=(i>=4&&i<=8?2:4)+((i*7)%3);at(m,'veil',[x,46.4-l/2,-7.6-(i%2)*.4],[1,l,1],i%3?bone:oldbone,{name:'fringe',rot:[0,0,(i-6)*-1.2]})}
 at(m,'head',[0,43,0],[15,13,3],n3,{name:'crown_back'});for(const s of[-1,1]){at(m,'head',[s*6.5,40,-4],[3,15,4],s<0?n1:red,{name:'side_cloth',rot:[0,0,s*9]});at(m,'head',[s*9,43,-3],[2,10,3],n2,{name:'side_cloth',rot:[0,0,s*16]})}
 // great horns, one up and one that curls down, a skull tied to each
 limb(m,'head',[[-8,54,-2],[-15,57,-1],[-19,63,0],[-18,69,-2],[-14,72,-4]],4,1,horn([120,100,76]),'horn');limb(m,'head',[[8,54,-2],[15,58,-1],[21,57,0],[23,51,-2],[20,48,-5]],4,1,horn([120,100,76]),'horn');
 string(m,'head',[-16,57,-2],5,(x,y,z)=>skull(m,'head',[x,y-2,z],.9,[0,16,14]));string(m,'head',[20,56,-2],3,(x,y,z)=>skull(m,'head',[x,y-2,z],.8,[0,-20,-18]));
 limb(m,'hood_tip2',[[0,50,2],[1,42,8]],8,6,n1,'tail');limb(m,'hood_tip3',[[1,42,8],[-1,27,13]],6,3,n2,'tail');
 string(m,'charm_horn',[-10.5,46,-5],12,tuft(m,'charm_horn',feather2));string(m,'charm_doll',[10.5,46,-5],10,boneEnd(m,'charm_doll',5,-8));
 // the arms, raised, in sleeves as wide as wings
 for(const[n,s,e,w]of[['left',-1,[-19,36,-2],[-22,47,-6]],['right',1,[19,37,-2],[21,49,-6]]]){limb(m,'arm_'+n,[[s*9,37,0],e],6,6,n2,'sleeve');limb(m,'forearm_'+n,[e,w],4,3,n1,'forearm');
  for(const[t,l,c]of[[.2,8,n2],[.45,13,n3],[.7,17,n1],[.95,21,n3]]){const p=[s*(10+t*9.5),36.6+t*(e[1]-36.6),-1-t];at(m,'arm_'+n,[p[0],p[1]-l/2,p[2]+.6],[3,l,2],c,{name:'wing_sleeve',rot:[0,0,s*5]})}
  for(const[t,l,a]of[[0,21,4],[.25,18,9],[.5,14,14],[.75,9,20]]){const p=e.map((v,i)=>v+(w[i]-v)*t);at(m,'forearm_'+n,[p[0]+s*.4,p[1]-l/2,p[2]+1.2],[3,l,1],t==.25?red:t==.5?n3:n2,{name:'sleeve_fall',rot:[0,s*14,s*a]});if(t<.5)boneEnd(m,'forearm_'+n,3,s*14)(p[0]+s*2,p[1]-l+1,p[2]+1)}
  const p=e.map((v,i)=>v+(w[i]-v)*.82);at(m,'forearm_'+n,p,[5,2,5],bone,{name:'bone_cuff',rot:[0,20,s*14]});}
hand(m,'hand_right',[21,50,-6.5],1,1.5,1.7);
 lantern(m,[-22,48,-6.5],[[-21,33,-6],[-22,48,-6.5],[-24.5,56,-7],[-28,58,-8]],[-30,52,-8.5],1.25);
 vial(m,[20,47,-8]);
 at(m,'body',[0,30,1.5],[18,3,13],cord,{name:'belt'});for(const[x,a]of[[-8,-30],[-5,-14],[5.5,16],[8.5,34]])limb(m,'body',[[x,29,-5.5],[x+a*.07,23,-9],[x+a*.2,19,-9]],2.4,1,bone,'tusk');
 string(m,'charm_bones',[-10,29,-7],10,(x,y,z)=>beast(m,'charm_bones',[x,y-4,z-2],.6,[-14,20,8]));string(m,'charm_bottle',[10,29,-7],11,(x,y,z)=>skull(m,'charm_bottle',[x,y-2,z-2],1,[0,-22,12]));string(m,'charm_phial',[-10,36,7],13,tuft(m,'charm_phial'));
 feet(m,6,0);return finishLook(m,anims,1.45)}

export{h2,out,face,eye,brass,beads,BEAD,beadsBand,darkBeads,bone,oldbone,IVORY,cord,wood,feather,feather2,nail,C,at,rig,robe,tatters,skull,animal,smooth,hollow,string,boneEnd,tuft,hand,fist,lantern,vial,finishLook};
