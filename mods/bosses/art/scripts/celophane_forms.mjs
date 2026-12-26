// Drafts for Celophane's further forms (#392), pictures only: the second form from 66 % (veil, vessel), the third from
// 33 % (orrery, galaxy). Built from her own head and hands, in the concept units of celophane.mjs, feet and all as she
// hangs in the air: y = 0 is the ground, she faces -Z. node celophane_forms_sheet.mjs <dir> draws them.
import M,{ARM}from'./celophane.mjs';
import{Cel,SIZE,FACES,sh,mix,h2,add,sub,mul,dot,unit,cross,lerp,angles,frame,mm,euler}from'./celophane_lib.mjs';
const FL=Math.floor,DEG=180/Math.PI,CLEAR=[0,0,0,-1];
export const INKY=[10,7,24],DEEP=[34,22,62],VIOLET=[74,48,128],LILAC=[142,108,214],PALE=[206,186,250],COLD=[222,234,255],WHITE=[255,250,255],SUN=[255,226,150],GOLD=[190,148,66];
const dotAt=(x,y)=>Math.abs(x%1-.5)+Math.abs(y%1-.5)<.72;
const mats=n=>{for(const b of M.bones)for(const c of b.cubes)if(c.name==n)return c.mat};
const goldOld=mats('orbit'),starOld=mats('heart'),wallOld=M.bones.find(b=>b.name=='crown').cubes[0].mat,stoneOld=M.bones.find(b=>b.name=='spire').cubes[0].mat;
export{starOld,wallOld,stoneOld};

// ---- her night: clouds of light in space, the same at every joint because they are painted by place
const h3=(x,y,z)=>h2(x+z*57.3,y+z*31.7);
const soft=t=>t*t*(3-2*t);
const cloud=(x,y,z)=>{const X=FL(x),Y=FL(y),Z=FL(z),a=soft(x-X),b=soft(y-Y),c=soft(z-Z),l=(p,q,t)=>p+(q-p)*t;
 return l(l(l(h3(X,Y,Z),h3(X+1,Y,Z),a),l(h3(X,Y+1,Z),h3(X+1,Y+1,Z),a),b),l(l(h3(X,Y,Z+1),h3(X+1,Y,Z+1),a),l(h3(X,Y+1,Z+1),h3(X+1,Y+1,Z+1),a),b),c)};
export const fbm=(x,y,z)=>.55*cloud(x,y,z)+.3*cloud(x*2.1+9,y*2.1,z*2.1)+.15*cloud(x*4.3,y*4.3+5,z*4.3);
export const ramp=(S,t)=>{t=Math.max(0,Math.min(1,t));let i=S.findIndex(q=>q[0]>=t);i=i<1?(i<0?S.length-1:1):i;const[a,p]=S[i-1],[b,q]=S[i];return mix(p,q,(t-a)/(b-a))};
const NEB=[[0,[12,8,30]],[.3,[26,17,58]],[.5,[58,36,120]],[.68,[108,72,200]],[.84,[172,136,248]],[1,[232,214,255]]];
/** Where a texel lies in the model as authored. */
const placed=fn=>(f,W,H,r,c)=>{const q=FACES[f].c;return(x,y)=>{const a=x/W,b=y/H,p=[0,1,2].map(k=>c.from[k]+c.size[k]*(q[0][k]+(q[1][k]-q[0][k])*a+(q[3][k]-q[0][k])*b));return fn(p,f,x,y,W,H)}};
/** Body of night. lift: how bright, rim: for the corners between the boxes, which are its outline from every side. */
const night=({lift=0,rim=false,size=11,warm=0}={})=>placed((p,f,x,y)=>{let t=fbm(p[0]/size,p[1]/size,p[2]/size+3);t=(t-.5)*1.9+.42+lift;if(rim)t=.8+t*.2;
 const n=h3(FL(p[0]*1.3),FL(p[1]*1.3),FL(p[2]*1.3));if(!rim&&n>.965&&dotAt(x,y))return[...(n>.99?SUN:COLD),1];
 t=FL(t*9)/9;let c=ramp(NEB,t);if(warm)c=mix(c,SUN,warm*Math.max(0,t-.4));return[...c,rim?.9:Math.max(.34,t)]});
const light=(a=WHITE,b=PALE)=>placed((p,f,x,y,W)=>{const u=Math.abs(x/W-.5)*2,n=h3(FL(p[0]*1.5),FL(p[1]*.5),FL(p[2]*1.5));return[...mix(a,b,u*.75+n*.25),1]});
const gold=(g=.6)=>(f,W,H,r,c)=>goldOld(f,W,H,r,c);
const flatStar=(f,W,H)=>(x,y)=>{const u=Math.abs(x-W/2)/(W/2),v=Math.abs(y-H/2)/(H/2);return Math.sqrt(u)+Math.sqrt(v)>1.12?CLEAR:[...(u+v<.45?WHITE:u+v<.7?COLD:PALE),1]};

// ---- shapes
export const spline=(P,n)=>[...Array(n+1)].map((_,k)=>{const t=k/n*(P.length-1),i=Math.min(P.length-2,FL(t)),u=t-i,[a,b,c,d]=[P[Math.max(0,i-1)],P[i],P[i+1],P[Math.min(P.length-1,i+2)]];
 return b.map((_,j)=>.5*(2*b[j]+(c[j]-a[j])*u+(2*a[j]-5*b[j]+4*c[j]-d[j])*u*u+(3*b[j]-a[j]-3*c[j]+d[j])*u*u*u))});
const across=(d,twist)=>{d=unit(d);let a=unit(cross(d,[0,0,1]));if(a[0]<0)a=mul(a,-1);const b=unit(cross(d,a)),t=twist/DEG;return add(mul(a,Math.cos(t)),mul(b,Math.sin(t)))};
class Form extends Cel{
 constructor(id,seed=3){super(id,1024,1024,seed);this.still={};this.anims={};this.bone('root',null,[0,0,0]);this.bone('even_glow','root',[0,0,0]);this.bone('body','root',[0,0,0])}
 c(b,[x,y,z],[w,h,d],mat,o={}){return this.box(b,[x-w/2,y-h/2,z-d/2],[w,h,d],mat,o)}
 /** A bar from a to z. */
 bar(b,a,z,t,mat,{dz=t,over=.7,...o}={}){const v=sub(z,a),l=Math.hypot(...v);return this.c(b,lerp(a,z,.5),[t,l+over,dz],mat,{...o,rot:[Math.asin(Math.max(-1,Math.min(1,v[2]/l)))*DEG,0,Math.atan2(-v[0],v[1])*DEG]})}
 /** Two boxes that make a rounded length: the corners between them carry the outline's light, from whatever side. */
 round(b,mid,[w,h,d],rot,core,rim){const pick=(a,z)=>(f,W,H,r,c)=>(a.includes(f)?core:z.includes(f)?rim:core)(f,W,H,r,c);
  this.c(b,mid,[w,h,d*.68],pick(['east','west'],['north','south']),{rot});this.c(b,mid,[w*.68,h,d],pick(['north','south'],['east','west']),{rot})}
 /** A limb along points [x, y, z, width], smooth. */
 limb(b,P,n,core,rim){const S=spline(P,n);for(let i=0;i<n;i++){const a=S[i],z=S[i+1],v=sub(z.slice(0,3),a.slice(0,3)),l=Math.hypot(...v),w=(a[3]+z[3])/2;
   this.round(b,lerp(a,z,.5).slice(0,3),[w,l+.6,w],[Math.asin(v[2]/l)*DEG,0,Math.atan2(-v[0],v[1])*DEG],core,rim)}}
 /** Layers from the bottom up: [y, width, depth, x, z]. */
 layers(b,P,n,core,rim){const S=spline(P,n);for(let i=0;i<n;i++){const q=lerp(S[i],S[i+1],.5),h=S[i+1][0]-S[i][0];this.round(b,[q[3]||0,q[0],q[4]||0],[q[1],h+.4,q[2]],[0,0,0],core,rim)}}
 ribbon(b,a,z,u,w,mat,name=b){const d=unit(sub(z,a)),l=Math.hypot(...sub(z,a)),X=unit(sub(u,mul(d,dot(u,d)))),Y=mul(d,-1),Z=cross(X,Y);
  const rot=[Math.atan2(Y[2],Z[2])*DEG,Math.asin(-X[2])*DEG,Math.atan2(X[1],X[0])*DEG],len=l+.7;this.box(b,[a[0]-w/2,a[1]-len,a[2]],[w,len,0],mat,{name,pivot:a,rot,d:1.5})}
 /** A strand of n lengths; w(t) its width, mat(t0, t1, seed) its painter. */
 strand(b,pts,w,twist,n,mat,seed,turn=9){const P=spline(pts,n);for(let i=0;i<n;i++)this.ribbon(b,P[i],P[i+1],across(sub(P[i+1],P[i]),twist+i*turn),w((i+.5)/n),mat(i/n,(i+1)/n,seed),'strand')}
 /** A ring of n bars about a middle, tilted; from and to in parts of the circle. */
 ring(b,mid,r,n,t,mat,tilt=[0,0,0],{from=0,to=1,rz=r,dz}={}){const R=euler(tilt),P=a=>{const q=[Math.cos(a)*r,0,Math.sin(a)*rz];return add(mid,[0,1,2].map(i=>R[i][0]*q[0]+R[i][1]*q[1]+R[i][2]*q[2]))};
  for(let i=0;i<n;i++)this.bar(b,P((from+(to-from)*i/n)*2*Math.PI),P((from+(to-from)*(i+1)/n)*2*Math.PI),t,mat,{d:1.5,dz});return P}
 star(b,p,s,rot=[0,0,0]){this.box(b,[p[0]-s/2,p[1]-s/2,p[2]],[s,s,0],flatStar,{rot,d:3});this.box(b,[p[0],p[1]-s/2,p[2]-s/2],[0,s,s],flatStar,{rot,d:3})}
 // ---- after finish(): her own parts, which are at true size already
 copy(from,to,parent,{paint,skip,still}={}){const s=M.bones.find(b=>b.name==from);this.bone(to,parent,[...s.pivot],[...s.rotation]);const b=this.bones.at(-1);b.cubes=s.cubes.filter(c=>!skip?.(c)).map(c=>({...c,uv:undefined,mat:paint?paint(c.mat,c):c.mat}));if(still)this.still[to]=still;return b}
 head({mid=[0,0,0],turn=[-6,-4,5],left,right,skull,line,drop=()=>false,apart=[0,0,0],swing=0,k=1}){const at=M.bones.find(b=>b.name=='head').pivot;
  this.bone('head','body',at,turn);this.still.head={p:mul(mid,SIZE),s:k};
  this.copy('head_skin','skull','head',{paint:skull,skip:c=>drop('skull',c)});this.copy('heart','heart','head',{});
  for(const[n,paint,s]of[['left',left,-1],['right',right,1]]){this.copy('face_'+n,'face_'+n,'head',{paint,skip:c=>drop(n,c),still:{p:mul(apart,s*SIZE),r:[0,s*swing,0]}});this.copy('eye_'+n,'eye_'+n,'face_'+n,{paint})}
  this.copy('nose','nose','face_left',{paint:left});if(line)this.copy('crack_line','crack_line','head',{paint:line})}
 /** One of her hands. at: the wrist, f: where the fingers point, p: where the palm looks, curl: of index to little and thumb, 0 open, 1 shut. */
 hand(n,{at,f,p,curl=[0,0,0,0,0],k=1,spread=1,paint,name='hand_'+n,parent='body',back}){const A=ARM[n],piv=M.bones.find(b=>b.name=='hand_'+n).pivot,tag=b=>name+'_'+b;
  this.bone(name,parent,piv,angles(frame(f,p)));this.still[name]={p:sub(mul(at,SIZE),piv),s:k};
  for(const b of['hand_'+n+'_skin','knuckles_'+n+'_fine'])this.copy(b,tag(b),name,{paint});
  A.fingers.forEach((F,i)=>F.names.forEach((b,j)=>{const thumb=F.names.length==2,c=curl[i],shut=thumb?[[18,0,A.s*14],[36,0,-A.s*20]][j]:[[82,0,0],[95,0,0],[68,0,0]][j],to=lerp(mul(F.flat[j],spread),shut,c);
   this.copy(b,tag(b),j?tag(F.names[j-1]):name,{paint}).rotation=[...F.rest[j]];this.still[tag(b)]={r:sub(to,F.rest[j])}}));
  if(back)this.back(tag('back'),name,piv,A.s,back)}
 /** The back of a shut hand: a rounded swell, four knuckles in an arch, tendons that run to them as seams of light. In pixels, on her own hand. */
 back(b,parent,piv,s,{skin,bone,seam}){this.bone(b,parent,[...piv]);const X=x=>s*(x-45)+piv[0],Y=y=>y-299.29+piv[1],
   c=(x,y,z,w,h,d,mat,rot=[0,0,0])=>this.box(b,[X(x)-w/2,Y(y)-h/2,z-d/2],[w,h,d],mat,{rot,d:3});
  c(45,288,3.6,15,19,3,skin);c(45.4,288.5,5,10,16,2,skin);c(45,287,.4,20.4,13,4,skin);c(45,296,.6,13.6,8,7.4,skin);
  for(const[i,x]of[51.9,47.3,42.7,38.1].entries()){const h=[3,4.3,3.4,1.4][i];c(x,[279.6,278.8,279.4,280.6][i],h,3.7,5.4,5.4,bone,[45,0,0]);
   const a=[X(45+(x-45)*.32),Y(297),6.4],z=[X(x),Y(282),h+3.4],v=sub(z,a),l=Math.hypot(...v);this.box(b,[(a[0]+z[0])/2-.6,(a[1]+z[1])/2-l/2,(a[2]+z[2])/2-.6],[1.2,l,1.2],seam,{d:3,rot:[Math.asin(v[2]/l)*DEG+180,0,Math.atan2(v[0],-v[1])*DEG]})}}
 count(){return this.bones.reduce((n,b)=>n+b.cubes.length,0)}
}

// ---- how her old parts are painted anew
const CR=2;
const lum=v=>(v[0]*.35+v[1]*.45+v[2]*.2);
/** Her face as a night sky: what was light is night, and brows, lashes and lips are drawn in light, like a constellation. */
const negative=({glowCrack=0,base=0}={})=>(mat,cube)=>(f,W,H,r,c)=>{const q=mat(f,W,H,r,c),pos=placed(p=>p)(f,W,H,r,c);return(x,y)=>{const v=q(x,y);if(v[3]<0)return v;const p=pos(x,y);
 if(cube.name=='iris')return[...(lum(v)<140?SUN:WHITE),1];
 if(cube.name=='lock')return[...ramp(NEB,.3+lum(v)/255*.55),.6];
 const l=lum(v)/218,n=h3(FL(p[0]*1.6),FL(p[1]*1.6),1);
 if(glowCrack&&f=='north'){const d=Math.abs(p[0]-CR);if(d<glowCrack)return[...mix(SUN,LILAC,d/glowCrack),1]}
 if(l>1.06)return[...COLD,1];if(l<.74)return[...mix([244,232,255],LILAC,Math.max(0,l-.3)*1.7),1];
 if(n>.972&&dotAt(x,y))return[...COLD,1];
 let t=(fbm(p[0]/7,p[1]/7,2)-.5)*1.3+.33+base+(1-l)*1.1;return[...ramp(NEB,Math.min(.75,t)),.6]}};
/** Her own skin beside the crack, lit from within it, with finer cracks that run out from it. */
const lit=({reach=3,veins=1}={})=>(mat,cube)=>(f,W,H,r,c)=>{const q=mat(f,W,H,r,c),pos=placed(p=>p)(f,W,H,r,c);return(x,y)=>{const v=q(x,y);if(v[3]<0||cube.name!='face')return v;const p=pos(x,y),d=Math.abs(p[0]-CR);
 if(f=='north'&&veins){for(const[y0,s,l]of[[178.5,-1,7],[167.5,-1,6],[181.5,-1,4.5],[163,-1,4.5]]){const u=(p[0]-CR)*s;if(u>0&&u<l&&Math.abs(p[1]-y0-u*.42*(y0>172?1:-1)-Math.sin(u*2.3)*.5)<.24)return[...mix(WHITE,SUN,u/l),1]}}
 return f=='north'&&d<reach?[...mix([v[0],v[1],v[2]],WHITE,.75*(1-d/reach)),1]:v}};
/** Her face as light: features dark in it, the eyes two holes to the night. */
const radiant=(mat,cube)=>(f,W,H,r,c)=>{const q=mat(f,W,H,r,c),pos=placed(p=>p)(f,W,H,r,c);return(x,y)=>{const v=q(x,y);if(v[3]<0)return v;const p=pos(x,y);if(cube.name=='iris')return[...(h2(FL(x*2),FL(y*2))>.8?COLD:INKY),1];if(cube.name=='lock')return[...mix(PALE,WHITE,lum(v)/255),1];
 const l=lum(v)/218;if(l<.74)return[...mix(DEEP,[120,84,196],Math.max(0,l-.25)*2),1];if(l>1.06&&cube.name=='face')return[...DEEP,1];// the whites of her eyes
 return[...mix([188,160,244],[255,248,255],(l-.74)*3.4),1]}};
/** The half of the vessel that is gone: only light, in which her features are drawn in gold and violet. */
const whiteHot=(mat,cube)=>(f,W,H,r,c)=>{const q=mat(f,W,H,r,c),pos=placed(p=>p)(f,W,H,r,c);return(x,y)=>{const v=q(x,y);if(v[3]<0)return v;const p=pos(x,y);if(cube.name=='iris')return[...DEEP,1];const l=lum(v)/218;
 if(cube.name=='lock')return[...mix(SUN,WHITE,lum(v)/210),1];if(f!='north')return[...mix(SUN,WHITE,.35),1];if(l<.74)return[...mix([150,96,40],[214,150,84],Math.max(0,l-.25)*2),1];if(l>1.06)return[...SUN,1];const n=fbm(p[0]/4,p[1]/9,1);return[...mix(WHITE,SUN,Math.max(0,(n-.42)*2.6+Math.abs(p[0]-CR)*.045)),1]}};
const seam=(mat)=>(f,W,H,r,c)=>{const q=mat(f,W,H,r,c),pos=placed(p=>p)(f,W,H,r,c);return(x,y)=>{if(f!='north')return CLEAR;const p=pos(x,y),w=.5*Math.sin(p[1]*.83)*Math.sin(p[1]*.29+1),d=Math.abs(p[0]-CR+.25-w*.7);return d<.34?[...WHITE,1]:d<.7?[...SUN,1]:CLEAR}};
const toned=fn=>mat=>(f,W,H,r,c)=>{const q=mat(f,W,H,r,c);return(x,y)=>{const v=q(x,y);return v[3]<0?v:fn(v,x,y,H,f)}};
/** Hands: her own skin, or night, or light. */
const nightHand=mat=>(f,W,H,r,c)=>{const q=mat(f,W,H,r,c),e=night({lift:.12,size:4})(f,W,H,r,c);return(x,y)=>{const v=q(x,y),u=x/W;if(W<2.4)return[...mix(ramp(NEB,.42+lum(v)/205*.42),e(x,y),.3),1];return u<.1||u>.9||y<.4?[...mix(PALE,LILAC,.5),1]:e(x,y)}};
const lightHand=toned((v,x,y,H,f)=>[...mix([150,116,226],WHITE,lum(v)/205),1]);

/** Shut hands of light and of night: the grooves between the fingers stay dark, so that a fist reads as fingers, not as a block. */
const groove=(lo,mid,hi,edge)=>mat=>(f,W,H,r,c)=>{const q=mat(f,W,H,r,c);return(x,y)=>{const v=q(x,y);if(v[3]<0)return v;const u=Math.min(x,W-x),e=c.name=='finger'||c.name=='thumb',k=lum(v)/205;if(e&&u<.32)return[...lo,.8];if(e&&y<.45)return[...edge,1];return[...mix(mid,hi,Math.max(0,Math.min(1,(k-.45)*1.9))),1]}};
const plain=(a,b)=>(f,W,H)=>(x,y)=>[...mix(a,b,Math.min(1,Math.min(x,W-x,y,H-y)/Math.min(W,H)*2.4)),1];
const thread=(a,b)=>(f,W)=>(x,y)=>[...(Math.abs(x/W-.5)<.32?a:b),1];
export const FIST={today:{skin:plain([150,132,184],[190,172,222]),bone:plain([176,158,210],[222,208,246]),seam:thread([206,190,236],[176,158,210])},
 night:{skin:plain([46,28,98],[78,50,152]),bone:plain([96,64,178],[178,146,246]),seam:thread(WHITE,SUN)},light:{skin:plain([186,160,240],[236,224,255]),bone:plain([214,194,252],[255,250,255]),seam:thread([255,250,255],SUN)}};
const fistLight=groove([92,62,170],[170,138,238],[250,244,255],[255,250,255]),fistNight=groove([16,10,40],[58,36,124],[132,98,220],[206,186,250]);

// ---- hair, veils, rays
const HAIR2=[[0,[228,218,250]],[.22,[180,156,238]],[.45,[104,76,182]],[.7,[46,30,104]],[1,[20,13,50]]];
const hair=(S=HAIR2,thin=.62)=>(s0,s1,seed)=>(f,W,H)=>{if(f!='north'&&f!='south')return()=>CLEAR;return(x0,y)=>{const x=f=='south'?W-x0:x0,t=s0+(s1-s0)*y/H,half=W/2*(t<thin?1-t*.15:Math.max(.12,.91-(t-thin)*2)),wave=Math.sin(t*9+seed)*1.1,d=x-W/2-wave*(t>.12);
 if(Math.abs(d)>half)return CLEAR;const at=x+wave*1.5+seed,lane=((FL(at)%4)+4)%4,n=h2(FL(x+seed*7),FL(y+s0*50));if(lane==3&&t>.3&&h2(FL((x+seed)/4),FL(seed))<t)return CLEAR;if(t>thin&&h2(FL(x*1.5)+seed*3,FL(y*1.5))<(t-thin)*.95)return CLEAR;
 if(n>(t>.5?.94:.99)&&dotAt(x,y))return[...(n>.985?SUN:COLD),1];return[...sh(ramp(S,t),[1.08,1,.9,.96][lane]),t<.5?.75:.45]}};
/** The gown as it comes apart: long threads of light with night between them, all stars at the end. */
const VEIL=[[0,[52,34,108]],[.35,[84,56,160]],[.7,[138,104,220]],[1,[214,196,255]]];
const veil=(sheer=1)=>(s0,s1,seed)=>(f,W,H)=>{if(f!='north'&&f!='south')return()=>CLEAR;return(x0,y)=>{const x=f=='south'?W-x0:x0,t=s0+(s1-s0)*y/H,d=(x-W/2)/(W/2),Y=y+s0*160,n=h2(FL(x*1.5+seed*11),FL(Y*1.5));
 if(Math.abs(d)>1-.25*Math.sin(t*7+seed)*t)return CLEAR;if(t>.3&&n>.965)return[...(n>.988?SUN:COLD),1];
 const fold=Math.sin(d*6+seed+Math.sin(t*5+seed)),lane=h2(FL(x*1.5+seed*3),3);if(lane<(t-.12)*1.05*sheer)return CLEAR;if(h2(FL(x*1.5)+seed,FL(Y/3))<(t-.45)*1.2)return CLEAR;
 return[...sh(mix(ramp(VEIL,t),PALE,fold>.8?.45:0),1+fold*.16),fold>.8?1:.38+t*.4]}};
/** A ray that thins out to a point. */
const ray=(a=WHITE,b=LILAC,point=1)=>(s0,s1,seed)=>(f,W,H)=>{if(f!='north'&&f!='south')return()=>CLEAR;return(x,y)=>{const t=s0+(s1-s0)*y/H,d=Math.abs(x-W/2)/(W/2),e=point?1-t:1;if(d>e)return CLEAR;if(t>.35&&h2(FL(x*1.5)+seed*5,FL((y+s0*90)/2))<(t-.35)*.9)return CLEAR;return[...mix(d<e*.4?WHITE:a,b,t*.85+d*.2),1]}};

export const KIT={night,light,gold,flatStar,veil,ray,hair,negative,lit,radiant,seam,toned,nightHand,lightHand,placed,h3,NEB,Form,lum,plain,CLEAR};
/** Neck, shoulders and trunk, one leg that hangs and one with its knee a little raised. slim: how much is taken off all round. */
function figure(m,core,rim,slim=0,legs=true){const q=P=>P.map(([y,w,d,...r])=>[y,w-slim,d-slim*.7,...r]),l=P=>P.map(([x,y,z,w])=>[x,y,z,w-slim*.6]);
 m.layers('body',q([[103,16,11,1.2,0],[109,20.5,12.5,1.2,0],[116,18.5,11,.8,0],[122,14,9,.4,-.2],[127,11.4,8,0,-.4],[135,14,9.2,-.4,-.6],[145,19.5,10.8,-.4,-.4],[153,22,10,0,0],[158,13,8,0,.4],[160.5,7,6.5,0,.2]]),11,core,rim);
 m.limb('body',l([[0,159,0,6],[0,166,-.4,5.4],[0,173,-1,5.8]]),2,core,rim);
 for(const s of[-1,1])m.limb('body',l([[s*4,157,0,7.4],[s*12,155.4,0,8],[s*19,152,0,7]]),2,core,rim);
 if(!legs)return;
 m.limb('body',l([[-4.6,108,0,12.6],[-6.4,90,-1,11],[-6.4,70,-3,7.8]]),4,core,rim);m.limb('body',l([[-6.4,70,-3,7.8],[-5.8,57,0,8],[-4.6,42,3,5],[-3.8,28,4,3.4]]),4,core,rim);m.limb('body',l([[-3.8,28,4,3.8],[-3.6,20,1.6,3.8],[-3.4,11,.6,1.4]]),2,core,rim);
 m.limb('body',l([[6,108,0,12.6],[11.5,95,-9,11],[16,82,-20,7.8]]),4,core,rim);m.limb('body',l([[16,82,-20,7.8],[13,71,-14,8],[8,57,-7,5],[4.6,45,-2,3.4]]),4,core,rim);m.limb('body',l([[4.6,45,-2,3.8],[2.4,37,-4,3.8],[.6,29,-6,1.4]]),2,core,rim)}
/** The same woman with the hips of the third form: a waist, hips, and thighs that start from their full width. One knee is raised. */
function woman(m,core,rim){
 m.layers('body',[[88.5,2,6,-.6,0],[91.5,10,11,-.2,.3],[95,23,17,.2,.9],[99,30.4,20.2,.4,1.4],[104,33,21,.5,1.6],[110,29.6,18.2,.7,1.3],[117,22.4,14,.7,.3],[125.5,14.8,10,.3,-.7],[133,14.2,9.7,-.2,-1.1],[140,17,11.2,-.4,-1],[147,20.2,12,-.4,-.6],[153,22,10,0,0],[158,13,8,0,.4],[160.5,7,6.5,0,.2]],15,core,rim);
 m.limb('body',[[0,159,0,6],[0,166,-.4,5.4],[0,173,-1,5.8]],2,core,rim);
 for(const s of[-1,1])m.limb('body',[[s*4,157,0,7.4],[s*12,155.4,0,8],[s*19,152,0,7]],2,core,rim);
 m.limb('body',[[-8.4,101,1,15.4],[-8.4,86,-.8,12.8],[-7.2,70,-2.6,8.8]],4,core,rim);m.limb('body',[[-7.2,70,-2.6,9.2],[-6.4,57,.4,8.8],[-4.8,42,3,5.4],[-3.8,28,4,3.6]],4,core,rim);m.limb('body',[[-3.8,28,4,3.8],[-3.6,20,1.6,3.8],[-3.4,11,.6,1.4]],2,core,rim);
 m.limb('body',[[8.6,102,.6,16.2],[14,93,-11,13.4],[17.6,83,-23.5,8.8]],4,core,rim);m.limb('body',[[17.6,83,-23.5,8.8],[14.4,71,-16.5,8.8],[8.6,57,-9,5.4],[5,45,-3.6,3.6]],4,core,rim);m.limb('body',[[5,45,-3.6,3.8],[2.8,37,-5.4,3.8],[1,29,-7.4,1.4]],2,core,rim)}
const arm=(m,U,L,core,rim)=>{m.limb('body',U,3,core,rim);m.limb('body',L,3,core,rim)};
/** The city that was her crown, broken loose: its towers hang round the head, farther out than they stood. */
const tower=(f,W,H)=>(x,y)=>{if(f=='up'||f=='down')return[...mix(GOLD,SUN,.3),.9];const e=Math.min(x,W-x);if(e<.42)return[...mix(GOLD,SUN,.35),.95];if(y<.6||H-y<.6)return[...SUN,1];
 const u=(x/W*3)%1,v=(y/1.7)%1,on=h2(FL(x/W*3)+f.length,FL(y/1.7))>.42;return u>.28&&u<.76&&v>.3&&v<.8?on?[...SUN,1]:[...LILAC,.7]:[...mix(DEEP,VIOLET,.55+.25*Math.sin(y*.9)),.5]};
const spike=(f,W,H)=>(x,y)=>{const e=Math.min(x,W-x);return e<.4?[...mix(GOLD,SUN,.4),.95]:[...mix(VIOLET,LILAC,.4),.7]};
function shards(m,mid,r,list,wall=wallOld,cap=night({lift:.1})){for(const[a,h,w,out,tip]of list){const A=a/DEG,d=[Math.sin(A),Math.cos(A),0],p=add(mid,add(mul(d,r+out),[0,0,out*.4+3])),lean=-a+tip,L=lean/DEG,u=[-Math.sin(L),Math.cos(L),0],rot=[0,0,lean];
  m.c('crown',p,[w,h,w],wall,{rot});m.c('crown',add(p,mul(u,h/2+h*.22)),[w*.7,h*.45,w*.7],cap,{rot});m.c('crown',add(p,mul(u,h*.95)),[.67,h*.5,.67],goldOld,{rot});}}
/** The crack goes on from her face down to the star at her heart. */
function wound(m,P,w=.9){for(let i=0;i+1<P.length;i++)m.bar('body',P[i],P[i+1],w,(f,W,H,r,c)=>(x,y)=>[...(Math.abs(x/W-.5)<.3?WHITE:SUN),1],{dz:.8,over:.4})}

// ==== the second form ====
/** A, the veil: the gown has come off her as light, and under it is the night itself. Face, hands and a few towers are left of the woman. */
export function veiled(pose={}){const m=new Form('celophane_2a'),core=night({lift:.08}),rim=night({rim:true});if(pose.plain)m.strand=()=>{};m.bone('crown','body',[0,0,0]);m.bone('rings','root',[0,0,0]);
 woman(m,core,rim);
 // one hand gives the beat, the other is held open
 arm(m,[[15,155,0,7.6],[27,146,-3,6.8],[37,139,-7,5.8]],[[37,139,-7,6],[43,150,-13,5.4],[47,162,-19,3.8]],core,rim);
 arm(m,[[-15,155,0,7.6],[-27,143,1,6.8],[-37,131,0,5.8]],[[-37,131,0,6],[-47,124,-7,5.4],[-57,119,-14,3.8]],core,rim);
 wound(m,[[1.5,168,-4.2],[.6,163,-4],[1.6,158,-4.9],[.2,152,-5.8],[1,147,-6.2]]);m.star('body',[.6,144,-6.6],11);
 wound(m,[[.4,139,-6],[1.4,133,-5.6],[.2,128,-4.9]],.7);
 // a girdle, broken open, and what is left of the gown
 m.ring('body',[.7,111,1.2],15.4,9,1.2,goldOld,[4,20,6],{to:.8,rz:10.4});
 const V=veil();let k=1;const w=t=>6+t*13;
 for(const[a,o,y]of[[-100,46,34],[-140,52,20],[-172,44,8],[156,56,16],[118,48,30]]){const A=a/DEG,x=-Math.sin(A),z=-Math.cos(A);m.strand('body',[[x*14.5,108,z*9.5+1.5],[x*17.5,93,z*13.5+2.5],[x*24,66,z*24+4],[x*o*.8,42,z*o*.75+8],[x*o*1.25,y,z*o*1.1+16]],w,a*-.35,4,V,k++*2.3,6)}
 m.strand('body',[[-1,110,-8.6],[-1.5,96,-11.4],[-.5,78,-10.5],[-3,60,-9],[-9,44,-5]],t=>7+t*3,0,4,veil(.8),17.1,5);
 // from the arms
 m.strand('body',[[-36,132,2],[-45,112,8],[-52,92,18],[-66,76,24]],t=>6+t*7,20,3,V,23);m.strand('body',[[37,139,-4],[46,122,4],[52,104,16],[66,92,26]],t=>6+t*7,-20,3,V,29);
 const T=hair();for(const s of[-1,1]){const j=s<0?0:1;
  m.strand('body',[[s*6,192,2],[s*13,188,8],[s*24,178+j*5,14],[s*38,180+j*4,18],[s*52,194+j*4,20]],t=>8-t*2,s*-25,4,T,k++*1.7);
  m.strand('body',[[s*8,186,3],[s*14,172,8],[s*25,158-j*3,13],[s*40,152,17],[s*56,160-j*8,18]],t=>9-t*2,s*-15,4,T,k++*1.7);
  m.strand('body',[[s*8,182,6],[s*12,164,13],[s*20,142,20],[s*34,124+j*6,24],[s*46,122+j*6,28]],t=>10-t*2,s*20,4,T,k++*1.7);
  m.strand('body',[[s*5,184,9],[s*8,162,18],[s*13,136,28],[s*20,112+j*6,40],[s*22,98,56]],t=>11-t*2,s*55,4,T,k++*1.7);
  m.strand('body',[[s*8.5,178,-5],[s*10.5,164,-7],[s*11.5,150,-9],[s*9,136,-11]],t=>4,s*12,2,T,k++*1.7)}
 m.strand('body',[[0,190,9],[1,166,19],[-3,138,28],[2,112,40],[-6,92,58]],t=>15-t*3,0,3,T,31);
 shards(m,[0,178,2],23,[[-4,12,4,3,4],[-31,10,3.4,5,-10],[27,10,3.6,4,14],[-58,7,3,8,-24],[55,7,3,7,18],[-82,5,2.4,12,-50],[80,5,2.4,11,44]],tower,spike);
 const R=[['rings',[0,166,26],66,18,[96,0,-14]],['rings',[0,112,4],58,15,[14,0,-16]],['rings',[0,52,8],34,10,[-10,0,12]]];
 for(const[b,p,r,n,t]of R){const P=m.ring(b,p,r,n,1.1,goldOld,t);for(const a of[.7,2.9])m.star(b,P(a+r),9)}
 m.finish();m.head({left:lit(),right:negative({glowCrack:1.6}),line:seam,apart:[.35,0,0],swing:3,mid:[0,0,0],turn:[-5,-5,6]});
 m.hand('right',{at:[47,162,-19],f:[.12,.93,-.35],p:[-.5,-.2,-.85],curl:[.06,.34,.52,.6,.35]});m.hand('left',{at:[-57,119,-14],f:[-.8,.16,-.58],p:[.1,.95,-.2],curl:[.1,.16,.24,.3,.1]});
 return m.pack()}

/** Night glass with a gold edge, and gold where it was mended. */
const glass=({edge=1,stars=1,base=.3}={})=>placed((p,f,x,y,W,H)=>{const e=Math.min(x,y,W-x,H-y);if(e<.55*edge&&Math.min(W,H)>2.4)return h3(FL((p[0]+p[1])/2.6),FL((p[1]-p[0])/2.6),2)>.36?[...mix(GOLD,SUN,h3(FL(x*2),FL(y*2),2)*.7),.9]:[...ramp(NEB,.66),.6];
 if(Math.min(W,H)<=2.4)return h3(FL((p[0]+p[1])/2.6),FL((p[1]-p[0])/2.6),2)>.62?[...mix(GOLD,SUN,.2),.7]:[...ramp(NEB,.55),.4];const a=Math.sin(p[0]*.8+p[1]*.55),n=h3(FL(p[0]*1.3),FL(p[1]*1.3),FL(p[2]*1.3));if(stars&&n>.975&&dotAt(x,y))return[...COLD,1];
 return[...ramp(NEB,base+(a>.72?.2:a>.3?.07:0)+(fbm(p[0]/8,p[1]/8,p[2]/8)-.5)*.35),.36]});
/** A long shard of the gown: a leaf of night glass, pointed, with a gold edge. */
const blade=(s0,s1,seed)=>(f,W,H)=>{if(f!='north'&&f!='south')return()=>CLEAR;return(x0,y)=>{const x=f=='south'?W-x0:x0,t=s0+(s1-s0)*y/H,half=W/2*(t<.3?.3+t*2.33:Math.pow((1-t)/.7,.8)),off=x-W/2+Math.sin(seed)*(t-.3)*2,d=Math.abs(off);if(d>half)return CLEAR;
 if(d>half-.9)return[...mix(GOLD,SUN,.25+t*.7),1];const crack=Math.abs(off-Math.sin(t*11+seed)*W*.14);if(crack<.3&&t>.15)return[...mix(LILAC,WHITE,t),1];const n=h2(FL(x*1.4)+seed*7,FL((y+s0*99)*1.4));if(n>.982)return[...COLD,1];
 return[...ramp(NEB,.24+t*.36+(off>0?.09:0)+(h2(FL(t*7),seed)-.5)*.12),.4]}};
/** Her light: threads that stream along her, white and gold near the heart, violet far from it, night between them. No skin. */
const blaze=({mid=[0,146,0],reach=95,rim=false,low=.5}={})=>placed((p,f,x,y)=>{const d=Math.hypot(p[0]-mid[0],(p[1]-mid[1])*.8,p[2]-mid[2])/reach,bend=Math.sin(p[1]*.09)*2.4,a=f=='east'||f=='west'?p[2]:p[0],n=cloud((a+bend)*.62+20,p[1]*.045,3)*.75+cloud((a-bend)*1.3,p[1]*.09,9)*.25;
 if(rim)return[...ramp(NEB,Math.max(.62,.98-d*.35)),1];if(h3(FL(p[0]*1.3),FL(p[1]*1.3),FL(p[2]*1.3))>.98&&dotAt(x,y))return[...SUN,1];
 const t=.62+(n-.5)*2.5-d*low*.5,c=ramp(NEB,FL(t*9)/9);return[...(t>.86?mix(c,SUN,Math.max(0,.6-d*1.4)):c),Math.max(.36,Math.min(1,t))]});

/** B, the vessel: her outside has burst. What was gown and bodice stands round her in plates of night glass, and between them is the light that she is. */
export function vessel(){const m=new Form('celophane_2b',5),core=blaze(),rim=blaze({rim:true}),pl=glass();m.bone('crown','body',[0,0,0]);m.bone('rings','root',[0,0,0]);m.bone('plates','body',[0,0,0]);
 figure(m,core,rim,2.6);
 arm(m,[[15,155,0,5.4],[25,162,-2,4.8],[33,170,-5,4.2]],[[33,170,-5,4.4],[37,182,-9,4.2],[39,194,-13,3.6]],core,rim);
 arm(m,[[-15,155,0,5.4],[-28,146,1,4.8],[-39,138,-1,4.2]],[[-39,138,-1,4.4],[-51,136,-7,4.2],[-62,136,-14,3.6]],core,rim);
 const P=(p,s,rot=[0,0,0],mat=pl)=>m.c('plates',p,s,mat,{rot});
 // the bodice, closed from the collar to the hips and broken along the crack, one row over the other
 for(const[y,w,z,h,t]of[[152,11.6,-5.6,7,-14],[145,11,-7,9.5,0],[136.6,9,-6.4,9,9],[128.6,7,-5.4,8.4,5],[120.4,8,-6,8.6,-10],[111.6,10,-7.4,10,-8]]){const q=h2(y,3)*3;P([-w/2+.7,y,z],[w,h,1.5],[t,11,q-1]);P([w/2+2,y-.8,z],[w-1.4,h,1.5],[t,-13,1-q])}
 P([-6,147,6.6],[11,17,1.6],[-5,-12,-2]);P([6.6,147,6.6],[10,17,1.6],[-5,12,3]);P([0,130,5.6],[11,12,1.4],[6,0,2]);P([0,113,7],[17,12,1.4],[-8,0,-3]);
 for(const[s,a]of[[-1,0],[1,2]]){P([s*17.5,159.5+a,0],[11,1.6,10],[0,0,s*-24]);P([s*22.5,154.5+a,0],[1.6,8,9],[0,0,s*24]);P([s*11,113+a,-1],[1.5,13,10],[0,s*-14,s*9])}
 // legs and arms
 P([-7.4,88,-6.6],[8.4,19,1.5],[2,8,2]);P([-13,88,-1],[1.5,17,7],[0,10,3]);P([15,95,-15.6],[8.4,17,1.5],[-52,-20,-6]);P([17.6,81.5,-25],[6.6,7,1.5],[-20,-24,0]);P([-6.8,69,-8],[6.4,7,1.5],[0,6,0]);
 P([-6.4,54,-3.6],[6,17,1.4],[-9,4,-3]);P([13.6,66,-16.6],[6,17,1.4],[30,-24,-14]);
 P([26,166.6,-5.6],[1.4,11,6],[0,20,-52]);P([33.4,180,-9.8],[1.4,13,6],[12,20,-15]);P([-28,150,-1],[12,1.4,6.4],[0,-8,38]);P([-51,140.4,-7],[14,1.4,6],[0,-30,8]);
 // the gown: long shards that open round her like a flower
 let k=1;for(const[a,l,o]of[[48,62,58],[-58,70,64],[84,74,72],[-96,80,76],[124,84,78],[-134,86,80],[164,82,72],[-172,70,66]]){const A=a/DEG,x=-Math.sin(A),z=-Math.cos(A),q=h2(k,4)*7;m.strand('plates',[[x*17,115-q,z*13],[x*24,104-q-l*.18,z*20],[x*o*.62,104-l*.62,z*o*.56],[x*o,106-l,z*o*.9]],()=>14+h2(k,1)*5,-a*.55,3,blade,k++*2.1,0)}
 wound(m,[[1.5,168,-4],[.7,163,-3.4],[1.6,158,-4.6],[.9,153,-6]]);m.star('body',[1.2,146,-9.4],13);m.star('body',[1.2,146,-9.4],8,[0,0,45]);
 // the crown has split along the crack
 for(const s of[-1,1]){const c=[s*13,199,3],lean=s*-30,L=lean/DEG,u=[-Math.sin(L),Math.cos(L),0],v=[Math.cos(L),Math.sin(L),0],rot=[0,0,lean];m.c('crown',c,[13,2.4,8],stoneOld,{rot});
  for(const[x,h,w]of[[-s*4,17,4],[s*.4,12,3.4],[s*4.4,8,3]]){const at=t=>add(add(c,mul(v,x)),mul(u,t));m.c('crown',at(h/2+1),[w,h,w],wallOld,{rot});m.c('crown',at(h+2.6),[w*.65,4,w*.65],night({lift:.15}),{rot});m.c('crown',at(h+6.4),[.7,5,.7],goldOld,{rot})}}
 // her hair is drawn to one side, as by a wind that nobody else feels
 const T=hair([[0,[246,238,255]],[.3,[204,178,250]],[.55,[132,98,214]],[.8,[60,40,128]],[1,[24,16,58]]],.7);for(const[a,b,c,d,e,w]of[[7,190,-26,196,-66,9],[9,184,-30,184,-74,10],[10,176,-30,170,-70,11],[10,168,-26,154,-62,11],[9,160,-20,136,-48,10],[6,150,-12,120,-30,9]])
  m.strand('body',[[c*.18,b,a*.7],[c*.6,b-3,a+6],[c*1.1,d-4,a+12],[c*1.7,d-2+Math.sin(b)*6,a+16],[e*1.05,d+8+Math.sin(b)*8,a+22]],t=>w-t*2,8+a,4,T,k++*1.7);
 for(const s of[-1,1])m.strand('body',[[s*8.5,178,-5],[s*10.5,164,-7],[s*(11-s*2),148,-8]],()=>4,s*12,2,T,k++*1.7);
 // the rings are broken: arcs that have slipped past each other
 for(const[f,t,r,y,z]of[[.02,.3,66,166,26],[.34,.62,69,163,28],[.66,.95,64,169,24]])m.ring('rings',[0,y,z],r,8,1.2,goldOld,[96,0,-14],{from:f,to:t});for(const[f,t,r,y]of[[.05,.42,50,112],[.5,.9,54,116]])m.ring('rings',[0,y,2],r,10,1.2,goldOld,[-12,0,14],{from:f,to:t});
 m.star('rings',[-47,212,24],10);m.star('rings',[52,124,-8],9);m.star('rings',[-40,102,30],8);
 m.finish();m.head({left:lit({reach:2.4}),right:whiteHot,line:seam,skull:toned(v=>[...mix([v[0],v[1],v[2]],WHITE,.25),.75]),apart:[.8,0,0],swing:7,turn:[-3,5,-6]});
 m.hand('right',{at:[39,194,-13],f:[.35,.62,-.7],p:[-.3,-.75,-.55],curl:[.02,.1,.2,.28,.2]});m.hand('left',{at:[-62,136,-14],f:[-.86,-.1,-.5],p:[.1,-.9,-.3],curl:[.04,.1,.16,.22,.1]});
 return m.pack()}

// ==== the third form ====
/** A, the orrery: a figure drawn by orbits. Night in the middle, hoops of gold and light where skin and gown were, a face in two halves that no longer touch. */
export function orrery(pose={}){const m=new Form('celophane_3a',7),core=night({lift:.2}),rim=night({rim:true}),hoop=light(WHITE,PALE);m.bone('rings','body',[0,0,0]);m.bone('rays','body',[0,0,0]);
 // the figure in lengths that do not touch, pointed toward each other, a hoop in every gap, and the light that threads them
 const parts=[[4,[162,4.4,4.4,0,0],[166,5.6,5.4,0,-.2],[170,4,4,0,-.4]],[8,[133,4,3.6,-.2,-.5],[138,10.4,7.4,-.4,-.6],[144,17,9.8,-.4,-.5],[150,22.6,10.8,-.2,-.2],[154.6,24.6,9.8,0,0],[158,11,7,0,.2]],[10,[80,5,4.6,3.6,-5.4],[87,13,10,3.4,-4.6],[95,20.4,13,2.6,-2.6],[103,24.6,14,1.8,-.8],[110,23,13,1.2,0],[117,13.4,9,.6,-.2],[123,4,3.6,.2,-.3]],[8,[36,2.4,2.4,-.4,-.6],[46,7.4,6.6,1.4,-3],[56,12.4,10.4,3,-5.2],[65,12.6,10.6,3.8,-6.4],[73,3.6,3.6,4,-6.2]],[4,[4,.7,.7,-3,5],[16,3.4,3.4,-2,3],[24,5,5,-1.4,1.4],[31,1.8,1.8,-.8,0]]];
 for(const[n,...q]of parts)m.layers('body',q,n,core,rim);
 for(const[x,y,z,r,t]of[[0,128,-.4,11,[8,0,-7]],[3.9,76.6,-5.8,15,[-7,0,9]],[-.6,33.6,-.4,8,[6,0,-8]]])m.ring('rings',[x,y,z],r,12,1.3,hoop,t,{rz:r*.86});
 for(const[a,z]of[[[-2,14,2],[4,70,-6.4]],[[4,70,-6.4],[.2,124,-.4]],[[.2,124,-.4],[0,174,0]]])m.bar('body',a,z,1.6,light(WHITE,SUN));m.star('body',[.2,128,-1],15,[0,0,0]);
 // her three rings, wide of her
 for(const[p,r,n,t]of[[[1,112,0],62,24,[13,0,-15]],[[3,62,-4],38,16,[-12,0,13]]]){const P=m.ring('rings',p,r,n,1.3,goldOld,t);for(const a of[.6,3.1])m.star('rings',P(a+r),10)}
 // arms: bones of light, each length for itself, joined by stars
 const A=pose.arms||{right:{E:[44,150,-4],H:[58,176,-20],f:[.1,.95,-.3],p:[-.35,-.1,-.93],curl:[.02,.3,.44,.5,.25]},left:{E:[-44,148,-4],H:[-62,170,-20],f:[-.42,.86,-.3],p:[.2,-.1,-.97],curl:[.02,.06,.1,.14,.05]}};
 for(const[n,s]of[['right',1],['left',-1]]){const{E,H}=A[n],a=[s*17,154,0],cut=(p,q,u,v)=>[lerp(p,q,u),lerp(p,q,v)],l=(p,w)=>[...p,w];
  let[p,q]=cut(a,E,.08,.84);m.limb('body',[l(p,5),l(lerp(p,q,.4),8.4),l(q,3)],3,core,rim);[p,q]=cut(E,H,.14,.96);m.limb('body',[l(p,3.4),l(lerp(p,q,.4),8.8),l(q,5)],3,core,rim);m.star('body',E,11);
  const d=sub(H,E),L=Math.hypot(...d),tilt=[Math.acos(d[1]/L)*DEG*(d[2]<0?-1:1)*.7,0,Math.atan2(-d[0],d[1])*DEG];m.ring('rings',lerp(E,H,.8),6.6,8,1.1,goldOld,tilt)}
 m.star('body',[.2,148,-7],13);
 // hair became rays
 const J=ray(WHITE,LILAC),head=[0,181,4];let k=1;for(const[a,l,z]of[[0,78,8],[15,48,14],[-15,48,14],[30,68,12],[-30,68,12],[48,44,16],[-48,44,16],[66,58,16],[-66,58,16],[88,40,22],[-88,40,22],[112,50,26],[-112,50,26],[142,46,34],[-142,46,34]]){const A=a/DEG,x=Math.sin(A),y=Math.cos(A),b=Math.abs(a)>80?-10:7;
  m.strand('rays',[add(head,[x*8,y*9,0]),add(head,[x*l*.55,y*l*.55-b*.2,z*.5]),add(head,[x*l,y*l+b,z])],t=>7-t*1.5,a>90||a<-90?0:-a*.2,2,J,k++,0)}
 {const p=m.ring('rings',[0,181,22],40,26,1.2,goldOld,[93,0,0]);for(let i=0;i<6;i++)m.star('rings',p(i/6*2*Math.PI+.52),i%2?7:11);m.ring('rings',[0,181,26],62,30,1.3,goldOld,[97,0,-10])}
 m.finish();m.head({left:negative({glowCrack:2.2,base:.06}),right:negative({glowCrack:2.2,base:.06}),apart:[2.1,0,0],swing:13,turn:pose.turn||[-6,0,0],k:1.12,drop:(n,c)=>n=='skull'&&c.name!='face'});
 for(const n of['right','left'])m.hand(n,{at:A[n].H,k:1.45,paint:lightHand,...A[n]});
 return m.pack()}

/** The disc of stars: arms of light round a bright middle, seen from above and below. */
const spiral=(R,arms=2,wind=3.1,hole=.05)=>(f,W,H)=>{if(f!='up'&&f!='down')return()=>CLEAR;return(x,y)=>{const a=f=='down'?W/2-x:x-W/2,b=y-H/2,r=Math.hypot(a,b)/R;if(r>1||r<hole)return CLEAR;const th=Math.atan2(b,a)*(f=='down'?-1:1),q=Math.cos(arms*(th*(f=='down'?-1:1)-Math.log(r+.04)*wind)),n=fbm(a/6+40,b/6,8),s=h2(FL(a*.8),FL(b*.8)+77),e=Math.pow((q+1)/2,1.6)*(1.25-r)+(.36-r)*1.8*(r<.36)+(n-.5)*.7+.1;
 if(s>.976&&r<.98)return[...(s>.992?SUN:COLD),1];if(e<.36+h2(FL(a*1.5),FL(b*1.5))*.14)return CLEAR;const t=.44+e*.56;return[...((e>.86&&r<.34)||(hole>.1&&r<hole+.16&&e>.42)?mix(SUN,WHITE,n):ramp(NEB,FL(t*9)/9)),1]}};
/** B, the galaxy: she is the light in the middle of one. The gown is a disc of stars, and her hands have multiplied and left her. */
export function galaxy(pose={}){const m=new Form('celophane_3b',9),core=blaze({reach:80,low:.55}),rim=blaze({reach:80,low:.55,rim:true}),R=pose.disc||64,TILT=pose.tilt||[17,0,-13];m.bone('rings','body',[0,0,0]);m.bone('disc','body',[1,93,0],TILT);m.bone('rays','body',[0,0,0]);
 m.layers('body',[[4,.8,.8,1.6,3],[22,3,3,1.2,2],[44,6,6,.6,.4],[64,10,9,.4,-1],[82,16,12.4,.6,-1.4],[98,22.6,14,1,-.6],[108,24,13.6,1,0],[118,16.4,10.4,.5,-.2],[126.5,10.4,7.8,0,-.4],[136,14,9.4,-.4,-.6],[146,20.6,11,-.4,-.4],[153,23,10,0,0],[158,10,7,0,.2],[164,5,5,0,0],[172,5.4,5.4,0,-.6]],22,core,rim);
 for(const[r,y]of[[R,93],[R/2,96.4],[R/2,89.6]])m.box('disc',[1-r,y,-r],[2*r,0,2*r],spiral(r,2,r>R*.6?2.5:1.7),{d:1.5*84/R});m.c('disc',[1,93,0],[30,4,26],light(WHITE,SUN),{rot:[0,20,0]});m.c('disc',[1,93,0],[26,4,30],light(WHITE,SUN),{rot:[0,-25,0]});
 const A=pose.arms||{right:{U:[[17,154,0,6.4],[29,143,-1,5.8],[41,134,-4,5]],L:[[41,134,-4,5.2],[52,133,-12,4.8],[62,136,-20,3.8]],f:[.62,.3,-.72],p:[-.2,.95,.1],curl:[.08,.14,.2,.26,.1]},left:{U:[[-17,154,0,6.4],[-29,143,-1,5.8],[-41,134,-4,5]],L:[[-41,134,-4,5.2],[-52,133,-12,4.8],[-62,136,-20,3.8]],f:[-.62,.3,-.72],p:[.2,.95,.1],curl:[.08,.14,.2,.26,.1]}};
 for(const s of[-1,1])m.limb('body',[[s*4,156,0,6],[s*13,155,0,7.2],[s*18,153,0,6.4]],2,core,rim);for(const n of['right','left'])if(A[n]){m.limb('body',A[n].U,A[n].n||3,core,rim);m.limb('body',A[n].L,A[n].n||3,core,rim)}
 // the crack goes through all of her, and the night looks out of it
 const dark=(f,W,H,r,c)=>(x,y)=>[...(h2(FL(x*2)+c.from[1],FL(y*2))>.86?SUN:INKY),1];let q=[1.4,171,-4.2];for(const p of[[.4,164,-3.4],[1.6,158,-4.6],[-.2,151,-5.8],[1.4,144,-6.2],[.2,137,-5.6],[1.2,129,-4.8],[.2,121,-5.6],[1.4,112,-6.8]]){m.bar('body',q,p,1.7,dark,{dz:.8,over:.6});q=p}
 m.star('body',[.4,148,-7.6],16,[0,0,0]);
 // her hair turns about her as the disc does, arm by arm
 const J=ray(WHITE,LILAC);let k=1;for(let i=0;i<11;i++){const a=-150+i*30,l=[74,58,66][i%3]-(Math.abs(a)>100?14:0),at=(t,b)=>{const A=(a+b)/DEG;return[Math.sin(A)*l*t,182+Math.cos(A)*l*t,2+t*t*(Math.abs(a)>100?46:26)]};m.strand('rays',[at(.1,0),at(.4,5),at(.75,24),at(1,52)],t=>10.5-t*4,a*-.12,pose.hair||4,J,k++,0)}
 {const p=m.ring('rings',[0,172,34],84,34,1.5,goldOld,[96,0,-8]);m.ring('rings',[0,172,30],78,16,1,light(PALE,LILAC),[96,0,-8],{from:.1,to:.62});for(const a of[.35,1.25,1.95,2.85,4.4])m.star('rings',p(a),a>1&&a<2?16:11)}
 m.finish();m.head({left:radiant,right:radiant,skull:toned((v)=>[...mix(LILAC,WHITE,lum(v)/235),1]),apart:[.9,0,0],swing:5,turn:pose.turn||[-7,0,0],k:1.1,drop:(n,c)=>n=='skull'&&c.name!='face'&&h2(c.size[0],c.size[1])>2});
 const he=m.bones.find(b=>b.name=='heart');for(const c of he.cubes)c.mat=(f,W,H)=>(x,y)=>[...(h2(FL(x*2),FL(y*2))>.9?SUN:INKY),1];
 for(const n of['right','left'])if(A[n])m.hand(n,{at:A[n].L.at(-1).slice(0,3),k:1.3,paint:lightHand,...A[n]});
 for(const[i,h]of(pose.free||[{n:'right',at:[74,184,-10],f:[.1,.97,-.2],p:[-.3,0,-.95],curl:[0,.95,1,1,.8]},{n:'left',at:[-74,184,-10],f:[-.3,.93,-.2],p:[.2,0,-.98],curl:[0,.03,.05,.08,0]},{n:'right',at:[54,222,4],f:[.35,.9,-.3],p:[-.4,-.1,-.9],curl:[1,1,1,1,1]},{n:'left',at:[-54,222,4],f:[-.35,.85,-.4],p:[.3,-.3,-.9],curl:[.3,.4,.5,.55,.5]}]).entries())m.hand(h.n,{k:1.6,paint:lightHand,...h,name:'free'+i});
 return m.pack()}

/** Her body in the third form: clouds of stars, darker in the middle of a face and brighter toward its edges, and seams of light that wind round her along her lines. */
const nebula=({rim=false}={})=>placed((p,f,x,y,W)=>{const[X,Y,Z]=p,n=fbm(X/13+4,Y/15,Z/13),a=Math.atan2(Z,X);
 for(const[k,o,w]of[[.052,.4,.05],[.052,2.6,.035],[-.034,1.2,.032]]){const d=Math.abs(Math.sin((a+Y*k+o+Math.sin(Y*.06+o)*.5)/2)),wide=w*(Y<100?1.25:1);if(d<wide&&Y<166&&h3(FL(X*.7),FL(Y*.45),FL(Z*.7))>.12)return[...mix(WHITE,o==2.6?SUN:PALE,d/wide),1]}
 if(rim)return[...ramp(NEB,.72+n*.3),1];const s=h3(FL(X*1.3),FL(Y*1.3),FL(Z*1.3));if(s>.968&&dotAt(x,y))return[...(s>.988?SUN:COLD),1];
 let t=.45+(n-.5)*2.2+Math.pow(Math.abs(x/W-.5)*2,3)*.16;t=Math.max(.12,FL(t*10)/10);const c=ramp(NEB,Math.min(.92,t));return[...(t>.72?mix(c,[255,196,214],(t-.72)*.9):c),Math.max(.42,Math.min(1,t+.1))]});
/** The third form as chosen: the face, the rays and the rings of the orrery on the galaxy's flowing body. free: the four hands that have left her. */
export function third(pose={}){const m=new Form('celophane_3',11),core=nebula(),rim=nebula({rim:true}),TILT=pose.tilt||[17,0,-12],Rd=pose.disc||62;m.bone('rings','body',[0,0,0]);m.bone('disc','body',[0,95,0],TILT);if(pose.plain)m.strand=()=>{};m.bone('rays','body',[0,0,0]);
 // the end of her hangs and bends back, in lengths that follow the bend
 m.limb('body',[[7,3,18,.8],[4.6,16,13,3.2],[2,31,7.4,6.6],[0,46,2.6,10.8],[-.8,60,-.6,15.4]],8,core,rim);
 const S=spline([[58,14.8,14.6,-.8,-.4],[68,18.8,17.6,-1,-1.6],[78,24,20.2,-1,-1.8],[88,29.6,22,-.5,-.6],[96,32.8,22.6,0,1],[103,33,21.4,.5,2],[110,29.4,18.4,.8,1.5],[117,22.4,14,.8,.3],[126,15,10.2,.3,-.8],[133,14.4,10,-.2,-1.2],[140,17,11.6,-.4,-1.2],[147,20.4,12.8,-.4,-.9],[153,22.5,10.6,0,0],[158,13,8,0,.2],[163,6.2,6.2,0,0],[172,5.6,5.6,0,-.6]],23);
 for(let i=0;i<23;i++){const q=lerp(S[i],S[i+1],.5),h=S[i+1][0]-S[i][0]+.4,at=[q[3],q[0],q[4]];m.round('body',at,[q[1],h,q[2]],[0,0,0],core,rim);if(q[0]<118)m.c('body',at,[q[1]*.87,h-.1,q[2]*.87],rim)}
 // bands of light laid over the hips, where the disc meets her, and what trails from them
 for(const[y,rx,rz,t,z]of[[109,16,10.6,[3,0,-8],1.6],[101,17.4,11.8,[3,0,9],1.6]])m.ring('body',[.4,y,z],rx,12,1.5,light(WHITE,PALE),t,{rz,dz:1});
 {const V=veil(.7);let k=3;for(const[x,o,e]of[[-13,-30,20],[4,8,8],[15,34,28]])m.strand('body',[[x,102,11],[x*1.25,84,19],[(x+o)*.62,62,27],[o,e+14,40]],t=>7+t*8,x*-1.4,3,V,k++*3.1,5)}
 for(const[r,y]of[[Rd,95],[Rd*.62,97.6]])m.box('disc',[-r,y,-r],[2*r,0,2*r],spiral(r,2,r>Rd*.7?2.4:1.7,r>Rd*.7?.33:.5),{d:1.5*84/Rd});
 if(!pose.bare)for(const[p,r,n,t]of[[[1,99,0],74,24,[-9,0,17]],[[3,48,4],36,13,[-14,0,-15]]]){const P=m.ring('rings',p,r,n,1.3,goldOld,t);for(const a of[.6,3.1])m.star('rings',P(a+r),10)}
 const soft=[.08,.14,.2,.26,.1],A=pose.arms||{right:{U:[[18,153,0,7],[29,143,-2,6.4],[40,137,-6,5.4]],L:[[40,137,-6,5.6],[47,149,-13,5.6],[52,163,-20,4]],f:[.14,.94,-.3],p:[-.45,-.15,-.88],curl:[.02,.4,.55,.62,.35]},left:{U:[[-18,153,0,7],[-29,142,0,6.4],[-40,132,-2,5.4]],L:[[-40,132,-2,5.6],[-51,128,-10,5.4],[-62,129,-18,4]],f:[-.7,.22,-.66],p:[.15,.95,-.1],curl:soft}};
 for(const s of[-1,1])m.limb('body',[[s*4,157,0,6.6],[s*12,155.2,0,7.8],[s*18.5,152,0,7]],2,core,rim);
 for(const n of['right','left'])if(A[n]){for(const k of['U','L'])m.limb('body',A[n][k],A[n].n||3,core,rim)}
 wound(m,[[.6,169,-4],[-.2,163,-4.2],[1.2,157,-5],[.2,151,-6.4]],1.3);m.star('body',[.4,147,-8],15);wound(m,[[.6,141,-7.6],[-.4,134,-7],[1,127,-6.6],[.2,120,-7.6]],.9);
 // rays of unlike length that all lean one way, as if they turned; the tips of the long ones have broken off
 const J=ray(WHITE,LILAC),J2=(s0,s1,sd)=>(f,W,H)=>f!='north'&&f!='south'?()=>CLEAR:(x,y)=>{const v=y/H,d=Math.abs(x-W/2)/(W/2);return d>(v<.3?v/.3:(1-v)/.7)?CLEAR:[...mix(WHITE,LILAC,v*.8),1]},head=[0,181,4];let k=1;
 for(const[a,l,z,off]of[[-6,58,10,1],[17,86,12,1],[37,44,12],[59,70,14,1],[80,36,18],[104,56,24,1],[131,38,30],[158,48,38],[-160,40,38],[-134,60,32,1],[-108,34,24],[-84,72,18,1],[-60,46,14],[-34,78,12,1]]){const at=(t,b)=>{const q=(a+b)/DEG;return add(head,[Math.sin(q)*l*t,Math.cos(q)*l*t,z*t*t])};
  m.strand('rays',[at(.12,0),at(.5,3),at(off?.82:1,off?10:14)],t=>7.4-t*2,Math.abs(a)>90?0:-a*.2,2,J,k++,0);if(off){const p=at(.87,12),q=at(1.08,19);m.ribbon('rays',p,q,across(sub(q,p),a*-.2),3.4,J2(0,.3,k),'strand')}}
 {const p=m.ring('rings',[0,181,22],40,20,1.2,goldOld,[93,0,0]);for(let i=0;i<4;i++)m.star('rings',p([.5,1.7,3.3,5.1][i]),i%2?7:11);m.ring('rings',[0,181,26],62,24,1.3,goldOld,[97,0,-10])}
 m.finish();m.head({left:negative({glowCrack:2.2,base:.06}),right:negative({glowCrack:2.2,base:.06}),apart:[2.1,0,0],swing:13,turn:pose.turn||[-6,0,0],k:1.12,drop:(n,c)=>n=='skull'&&c.name!='face'});
 const fist=h=>Math.min(...h.curl)>.95?{paint:fistLight,back:FIST.light}:{paint:lightHand};
 for(const n of['right','left'])if(A[n])m.hand(n,{at:A[n].L.at(-1).slice(0,3),k:1.3,...fist(A[n]),...A[n]});
 for(const[i,h]of(pose.free||[]).entries())m.hand(h.n,{k:1.6,...fist(h),...h,name:'free'+i});
 return m.pack()}
export const FREE=[{n:'right',at:[84,190,-10],f:[.3,.93,-.2],p:[-.2,0,-.98],curl:[.3,.4,.5,.55,.5]},{n:'left',at:[-80,180,-10],f:[-.3,.93,-.2],p:[.2,0,-.98],curl:[0,.03,.05,.08,0]},{n:'right',at:[62,232,4],f:[.35,.9,-.3],p:[.4,.1,.9],curl:[1,1,1,1,1]},{n:'left',at:[-60,228,4],f:[-.35,.85,-.4],p:[.3,-.3,-.9],curl:[.05,.4,.55,.6,.4]}];

/** A forearm that ends in her fist or open hand. The wrist is at the origin, the arm comes from -dir. look: today, night, light. */
export function fist(look='today',{dir=[0,-.72,-.69],palm=[0,-.69,.72],shut=1,len=46}={}){const m=new Form('fist_'+look+shut,4),d=unit(dir),paint={night:shut?fistNight:nightHand,light:shut?fistLight:lightHand}[look],w=look=='light'?1.25:1;
 const skin=toned(v=>v)(mats('fore')),core={today:skin,night:night({lift:.16}),light:blaze({mid:[0,0,0],reach:60})}[look],rim={today:skin,night:night({rim:true}),light:blaze({mid:[0,0,0],reach:60,rim:true})}[look],at=t=>mul(d,-t);
 m.limb('body',[[...at(len),5.6*w],[...at(len*.6),6.2*w],[...at(len*.2),4.8*w],[...at(-1),3.9*w]],6,core,rim);
 if(look!='light')m.limb('body',[[...at(5),5.4],[...at(8),5.4]],1,goldOld,goldOld);else for(const t of[6,12])m.star('body',add(at(t),[0,3.4,-1]),6);
 m.finish();m.hand('right',{at:[0,0,0],f:d,p:palm,curl:Array(5).fill(shut),k:1.15*w,paint,back:shut?FIST[look]:undefined});return m.pack()}
export{shards,wound,goldOld,ARM,M,figure,arm,spiral,nebula,tower,spike,across,mats};
