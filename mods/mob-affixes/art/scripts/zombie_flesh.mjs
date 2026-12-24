// What the two bosses are made of: dead flesh and what was buried with it. Painters and shapes of their own, so that
// the accepted looks from Leather to Diamond stay exactly as they are.
import*as Z from'./zombie_lib.mjs';
const{skin,chest,cloth,hair,paint,crop,add,strut,path,sh,mix}=Z;
// Dead skin in large calm areas: gray-green, dull purple, waxy only on the faces, and dark wet red where it has torn.
const BRUISE=[88,64,80],GREEN_=[80,92,70],RED=[92,22,28],WET=[134,42,42],BROWN=[82,60,42];
/** A painter of that skin in tone: a few broad stains, a long vein, a fold, and on the larger faces one raw place. */
const corpse=(tone,{raw=.24}={})=>paint(c=>{const{w,h,r,f}=c,at=()=>[r()*w,r()*h];
 c.fill(()=>sh(tone,.97+r()*.06));
 c.blob(BRUISE,.42,...at(),Math.max(1.5,w*.42),Math.max(1.5,h*.3));c.blob(GREEN_,.4,...at(),Math.max(1.5,w*.36),Math.max(1.5,h*.32));
 if(w*h>40){c.blob(sh(tone,1.18),.6,...at(),w*.28,h*.2);c.blob(BROWN,.45,r()*w,h*(.7+r()*.3),w*.45,h*.22)}
 if(h>4){const x=1+Math.floor(r()*Math.max(1,w-2));c.walk(x,Math.floor(r()*h*.3),0,1,h*(.5+r()*.4),[62,40,62],.7,1.14,.1)}
 if(h>6&&w>4){const y=2+Math.floor(r()*(h-4)),x=Math.floor(r()*w*.4);for(let k=0;k<w*.6;k++){c.mul(x+k,y+(k>w*.3?1:0),.66);c.mul(x+k,y-1+(k>w*.3?1:0),1.16)}}
 if(f!='down'&&w>4&&h>4&&r()<raw){const[x,y]=[1+r()*(w-3),1+r()*(h-3)];c.blob(RED,.92,x,y,1.2+r()*w*.16,1.2+r()*h*.14);c.blob(WET,.8,x,y,.9,1.1)}
 if(f=='down')c.fill(()=>sh(mix(tone,BRUISE,.6),.8+r()*.1))},{amp:.9,rimK:.14,rimG:.1});
export const WAXY=corpse([128,118,90],{raw:.12}),ASHEN=corpse([96,100,80]),GREY=corpse([92,74,82]),DROWNED=corpse([80,92,78]),
 EARTHY=corpse([106,80,60]),TONES=[ASHEN,GREY,ASHEN,DROWNED,EARTHY];
/** Skin torn open over the chest: one wide ragged hole, wet, with the ends of two or three ribs in it. */
const torn=base=>(f,w,h,r,c)=>{const b=base(f,w,h,r,c);if(f!='north'&&f!='east'&&f!='west'||w<6||h<6)return b;
 const cx=w*(.3+r()*.4),cy=h*(.35+r()*.3),rx=w*(.26+r()*.14),ry=h*(.24+r()*.14),ribs=[...Array(3)].map((_,i)=>({y:cy-ry*.6+i*ry*.55+r()*1.2,len:rx*(.7+r()*.8),side:r()<.5?-1:1,lean:(r()-.5)*.6}));
 return(x,y)=>{const d=Math.hypot((x-cx)/rx,(y-cy)/ry)+Math.sin(x*2.3+y*1.7)*.12;if(d>1.3)return b(x,y);if(d>1)return[132,74,72,0];
  for(const q of ribs){const u=(x-cx)*q.side;if(u>rx-q.len&&Math.abs(y-(q.y+u*q.lean))<.6)return[158,142,108,0]}return d>.6?[...sh(RED,.9+r()*.2),0]:[48,12,18,0]}};
export const RIBS=torn(corpse([104,108,80],{raw:0})),RIBS_D=torn(corpse([80,90,78],{raw:0})),RIBS_E=torn(corpse([104,80,60],{raw:0})),RIBS_P=torn(corpse([92,74,82],{raw:0}));
/** The quiet skin between the dead: hardly drawn, so that they stand out from it. */
export const QUIET=paint(c=>{const{w,h,r}=c;c.fill(()=>sh([76,64,68],.96+r()*.08));c.blob([66,44,62],.6,r()*w,r()*h,w*.4,h*.3);c.blob([64,76,58],.45,r()*w,r()*h,w*.4,h*.3)},{rimK:.1,rimG:.06,amp:.8});
/** Puts a small wound on the surface of the bone's cube that is nearest to a point, half sunk in. */
export function onSkin(m,bone,at,size=3){const D=Math.PI/180;let best,far=Infinity;
 for(const c of m.bones.find(b=>b.name==bone).cubes){if(c.name=='ember')continue;const[x,y,z]=c.rotation.map(v=>v*D),P=c.pivot,
   ax=[Math.cos(y)*Math.cos(z),Math.cos(y)*Math.sin(z),-Math.sin(y)],ay=[Math.sin(x)*Math.sin(y)*Math.cos(z)-Math.cos(x)*Math.sin(z),Math.sin(x)*Math.sin(y)*Math.sin(z)+Math.cos(x)*Math.cos(z),Math.sin(x)*Math.cos(y)],
   az=[Math.cos(x)*Math.sin(y)*Math.cos(z)+Math.sin(x)*Math.sin(z),Math.cos(x)*Math.sin(y)*Math.sin(z)-Math.sin(x)*Math.cos(z),Math.cos(x)*Math.cos(y)],axes=[ax,ay,az],d=at.map((v,i)=>v-P[i]),
   q=axes.map((a,i)=>Math.max(c.from[i]-P[i],Math.min(c.from[i]+c.size[i]-P[i],a[0]*d[0]+a[1]*d[1]+a[2]*d[2]))),w=[0,1,2].map(i=>P[i]+q[0]*ax[i]+q[1]*ay[i]+q[2]*az[i]),
   n=Math.hypot(...at.map((v,i)=>v-w[i]));if(n<far){far=n;best=w}}
 m.cube(bone,best.map(v=>v-size/2),[size,size,size],ember,{name:'ember'})}
/** A wound on the outline that the grave light shows through: small, and the only thing to see at night. */
export const ember=(f,w,h,r)=>(x,y)=>x>0&&x<w-1&&y>=Math.floor(h/2)-1&&y<=Math.floor(h/2)?[92,180,86,.8]:[...sh(RED,.85+r()*.3),0];
/** An eye that is never quite shut: small, and lit enough to find the face at night. */
export const eye=(f,w,h,r)=>()=>[...sh([112,214,100],.9+r()*.15),.9];
/** Bone that has been through the earth. */
export const bone=Z.old_bone([150,134,102]);
/** A painter seen in less light. */
export const dim=(mat,k=.66)=>(f,w,h,r,c)=>{const b=mat(f,w,h,r,c);return(x,y)=>{const v=b(x,y);return v[3]?v:[...sh(v.slice(0,3),k),v[3],...v.slice(4)]}};
/** The dark inside a socket, a mouth or between ribs; far down in it, faint green. */
export const hollow=(lit=0)=>(f,w,h,r)=>(x,y)=>{if(lit&&f=='north'&&x>0&&x<w-1&&y==Math.floor(h/2))return[108,212,98,lit];return[...sh([38,26,34],.8+r()*.45),0]};
/** The writing on the gravestone, all of it dimly lit: a cross and rows of letters. */
export const writing=(rock,faces)=>(f,w,h,r,c)=>{const b=rock(f,w,h,r,c),g=[...Array(w*h)].map(()=>r()),up=f=='up';return(x,y)=>{if(!faces.includes(f))return b(x,y);
 const cx=Math.floor(w/2),top=up?2:Math.round(h*.12),arm=Math.max(2,Math.floor(w/5));
 if((x==cx-1||x==cx)&&y>=top&&y<top+h*.4||y>=top+2&&y<top+4&&x>=cx-arm&&x<cx+arm)return[96,190,88,.85];
 if(y>h*.56&&y<h-2&&y%3==0&&x>1&&x<w-2&&g[y*w+x]>.28)return[88,172,82,.8];return b(x,y)}};
export const linen=cloth([98,92,74],{folds:.45,rent:1.4}),rags=cloth([58,52,40],{folds:.5,rent:2}),gown=cloth([68,50,66],{folds:.5,band:0}),
 black=hair([50,46,36]),brown=hair([74,52,38]),grey=hair([108,100,82]);
export const oldrope=Z.rope([88,72,50]);
/** Tendon and drawn skin: long pale fibres with shadow between them. */
export const sinew=paint(c=>{const{w,h,r}=c,long=h>=w,o=Math.floor(r()*4);c.fill((x,y)=>sh([108,66,68],[1.16,.94,.76,1][((long?x:y)+o+(r()<.1?1:0))%4]*(.95+r()*.1)))},{amp:.55});
/** Skin that has swollen until it split: dark wounds with pale lips, bone showing in one, and in a few a green light
 * from far down inside. n: wounds to a face; glow: how likely one of them is lit. */
export const split=(base,{n=1,glow=0,long=false}={})=>(f,w,h,r,c)=>{const b=base(f,w,h,r,c),cuts=[];
 if(f!='down'&&w>2&&h>3)for(let i=0;i<n;i++){const len=long?Math.max(3,Math.round(h*(.6+r()*.35))):2+Math.floor(r()*Math.min(h-2,7)),y=1+Math.floor(r()*Math.max(1,h-len-1));cuts.push({x:1+r()*(w-3),y,len,lean:(r()-.5)*.45,wide:.55+r()*.8,lit:r()<glow,bare:r()<.3})}
 return(x,y)=>{for(const q of cuts){const t=(y-q.y)/q.len;if(t<0||t>1)continue;const d=Math.abs(x-(q.x+(y-q.y)*q.lean)),o=q.wide*Math.sin(t*Math.PI)+.25;
   if(d<o){if(q.lit&&d<.9&&t>.25&&t<.75)return[104,204,94,.9];return q.bare&&t>.4&&t<.65?[156,140,108,0]:d<o*.45?[46,10,16,0]:[...(d<o*.75?RED:WET),0]}if(d<o+.6)return[132,82,78,0]}return b(x,y)}};
/** A sleeper's face: closed lids as two short lines, the shadow of a nose, a quiet mouth. */
export const sleeper=(base,{open=0}={})=>(f,w,h,r,c)=>{const b=base(f,w,h,r,c);if(f!='north')return b;const ey=Math.round(h*.42),mx=Math.floor(w/2);return(x,y)=>{const v=b(x,y),ex=Math.min(x,w-1-x),k=a=>[...sh(v.slice(0,3),a),0];
 if(y==ey&&ex>=1&&ex<=2)return k(.42);if(y==ey-1&&ex<=2)return k(.74);if(y==ey+1&&ex<=1)return k(.8);if((x==mx||x==mx-1&&w%2==0)&&y>ey&&y<ey+3)return k(1.14);if(y==ey+3&&Math.abs(x-(w-1)/2)<1.2)return k(.7);
 if(y>=h-3&&y<h-1&&Math.abs(x-(w-1)/2)<(open?1.2:2.2))return open?[34,20,22,0]:y==h-3?k(.55):k(1.08);if(y>ey+1&&y<h-2&&ex==1)return k(.72);return v}};
/** A face half shut: the lid over the upper part of the dark, and under it a slit of faint light. */
const lidded=skinOf=>(f,w,h,r,c)=>{const b=skinOf(f,w,h,r,c),dk=hollow()(f,w,h,r);if(f!='north')return b;return(x,y)=>y<h-1?(y==h-2?[...sh(b(x,y).slice(0,3),.5),0]:b(x,y)):x>0&&x<w-1?[104,204,94,.9]:dk(x,y)};
/** Teeth along one edge of a jaw, long in the gum. */
const teeth=(base,top)=>(f,w,h,r,c)=>{const b=base(f,w,h,r,c);if(f!='north')return b;return(x,y)=>y==(top?0:h-1)?(x%2?[52,34,34,0]:[186,174,134,0]):b(x,y)};
/** Lips shut over the teeth: one thin dark line. */
const lips=base=>(f,w,h,r,c)=>{const b=base(f,w,h,r,c);if(f!='north')return b;return(x,y)=>y==h-1&&x>0&&x<w-1?(x>1&&x<w-2?[84,166,80,.8]:[74,50,48,0]):b(x,y)};
/** A head built as a skull under skin: a narrow dome, a brow ridge over deep sockets, cheekbones, hollow temples
 * bridged by the arch of the cheek, and a narrower jaw of its own. [x,y,z]: the middle of the face's foot.
 * askew: the jaw hangs from one hinge. lids: the eyes half shut. blind: the right one has no light. */
export function head(m,bone,[x,y,z],{w=12,h=18,side=WAXY,askew=0,lids=false,blind=false}){const eye=Math.round(h*.56),
 H=(n,f,s,mat,rot,pivot)=>add(m,bone,n,[x+f[0],y+f[1],z+f[2]],s,mat,rot,pivot&&[x+pivot[0],y+pivot[1],z+pivot[2]]);
 H('forehead',[-w/2+1,eye+4,.6],[w-2,h-eye-4,8],side,[-6,0,0]);H('crown',[-w/2+2,h,2],[w-4,2,6],side,[-4,0,0]);H('dome',[-w/2+2,eye,6],[w-4,h-eye-1,5],side,[14,0,0]);
 H('temples',[-w/2+2,5,3],[w-4,eye-1,5],QUIET);H('nape',[-w/2+3,4,8],[w-6,6,3],side,[30,0,0]);
 H('brow',[-w/2+.5,eye+2,-1],[w-1,2,3],side,[14,0,0]);H('nose',[-1,eye-3,-.6],[2,6,3],side,[-12,0,0]);
 for(const g of[-1,1]){const cx=g*(w/2-3.5);H('socket',[cx-2,eye-1,1],[4,3,3],hollow(blind&&g>0?0:lids?0:.95));
  if(lids)H('lid',[cx-2,eye-1,.4],[4,3,1],lidded(side));
  if(!lids)H('socket_rim',[g*(w/2-1)-1,eye-2,0],[2,4,3],side,[0,g*22,0]);H('cheekbone',[g*(w/2-2.5)-1.5,eye-3.6,.1],[3,2,3],side,[0,g*16,g*10]);
}
 H('upper_jaw',[-w/2+3,4,.2],[w-6,eye-7,5],askew?teeth(side,false):lips(side));H('mouth',[-w/2+3,2,2.6],[w-6,3,3],hollow(askew?.95:0));
 const P=[w/2-3,7,6],R=[askew?-9:0,0,askew],drop=askew?-1:0,J=(n,f,s,mat)=>H(n,[f[0],f[1]+drop,f[2]],s,mat,R,P);
 J('jaw',[-w/2+3,askew?0:1,0],[w-6,3,3],askew?teeth(side,true):side);J('chin',[-1.5,-1,-.4],[3,2,2],side);
 for(const g of[-1,1]){if(askew)J('jaw_side',[g*(w/2-3)-.5,0,2],[1,3,5],side);J('jaw_branch',[g*(w/2-2.5)-1,1,6],[2,7,2],side)}}
/** A limb that thins: a thick part from the root, a slimmer one to the end. */
export function taper(m,bone,a,b,t1,t2,mat,name='limb',at=.55){const p=a.map((v,i)=>v+(b[i]-v)*at);strut(m,bone,a,p,t1,mat,name);strut(m,bone,a.map((v,i)=>v+(b[i]-v)*(at-.12)),b,t2,mat,name)}
/** Something wound round a limb or a trunk from a to b: rope or sinew that has grown in. */
export function wrap(m,bone,a,b,rad,turns,mat,name='wrap',steps=5,phase=0){const d=b.map((v,i)=>v-a[i]),l=Math.hypot(...d),n=d.map(v=>v/l),ref=Math.abs(n[1])<.9?[0,1,0]:[1,0,0];
 const cross=(p,q)=>[p[1]*q[2]-p[2]*q[1],p[2]*q[0]-p[0]*q[2],p[0]*q[1]-p[1]*q[0]],u0=cross(n,ref),u=u0.map(v=>v/Math.hypot(...u0)),v=cross(n,u),N=Math.ceil(turns*steps);
 path(m,bone,[...Array(N+1)].map((_,k)=>{const t=k/N,th=phase+t*turns*2*Math.PI;return a.map((q,i)=>q+d[i]*t+(Math.cos(th)*u[i]+Math.sin(th)*v[i])*rad)}),1,mat,name)}
/** Thin wet strands, each its own length. */
export const strands=(m,bone,list,mat,name='hair')=>{for(const[th,...pts]of list)path(m,bone,pts,th,mat,name)};
