// Her fist that comes out of the Wound: her own right hand and a long forearm, in the three skins of her forms.
// node celophane_fist.mjs writes the model and its pictures; with a folder it draws them there instead.
// The wrist is the origin, the hand hangs down along -Y with its palm to -Z, and the arm goes up from it. One shape,
// packed the same way for every skin, so the pictures fit all of them. The game poses the fingers and cuts the arm off
// where the Wound begins (client/wound/FistModel).
import fs from'node:fs';
import M,{ARM}from'./celophane.mjs';
import{Cel,SIZE,FACES,png,mix,h2,add,sub,mul,unit,cross,lerp,euler}from'./celophane_lib.mjs';
const FL=Math.floor,DEG=180/Math.PI;
const LILAC=[142,108,214],PALE=[206,186,250],COLD=[222,234,255],WHITE=[255,250,255],SUN=[255,226,150];
const mats=n=>{for(const b of M.bones)for(const c of b.cubes)if(c.name==n)return c.mat};
const gold=mats('orbit'),flesh=mats('fore');

// ---- what the skins are painted with, by place, so that no joint shows
const h3=(x,y,z)=>h2(x+z*57.3,y+z*31.7),soft=t=>t*t*(3-2*t),dotAt=(x,y)=>Math.abs(x%1-.5)+Math.abs(y%1-.5)<.72,lum=v=>v[0]*.35+v[1]*.45+v[2]*.2;
const cloud=(x,y,z)=>{const X=FL(x),Y=FL(y),Z=FL(z),a=soft(x-X),b=soft(y-Y),c=soft(z-Z),l=(p,q,t)=>p+(q-p)*t;
 return l(l(l(h3(X,Y,Z),h3(X+1,Y,Z),a),l(h3(X,Y+1,Z),h3(X+1,Y+1,Z),a),b),l(l(h3(X,Y,Z+1),h3(X+1,Y,Z+1),a),l(h3(X,Y+1,Z+1),h3(X+1,Y+1,Z+1),a),b),c)};
const fbm=(x,y,z)=>.55*cloud(x,y,z)+.3*cloud(x*2.1+9,y*2.1,z*2.1)+.15*cloud(x*4.3,y*4.3+5,z*4.3);
const ramp=(S,t)=>{t=Math.max(0,Math.min(1,t));let i=S.findIndex(q=>q[0]>=t);i=i<1?(i<0?S.length-1:1):i;const[a,p]=S[i-1],[b,q]=S[i];return mix(p,q,(t-a)/(b-a))};
const NIGHT=[[0,[12,8,30]],[.3,[26,17,58]],[.5,[58,36,120]],[.68,[108,72,200]],[.84,[172,136,248]],[1,[232,214,255]]];
const placed=fn=>(f,W,H,r,c)=>{const q=FACES[f].c;return(x,y)=>{const a=x/W,b=y/H,p=[0,1,2].map(k=>c.from[k]+c.size[k]*(q[0][k]+(q[1][k]-q[0][k])*a+(q[3][k]-q[0][k])*b));return fn(p,f,x,y)}};
const night=({lift=0,rim=false}={})=>placed((p,f,x,y)=>{let t=(fbm(p[0]/7,p[1]/7,p[2]/7+3)-.5)*1.9+.42+lift;if(rim)t=.8+t*.2;
 const n=h3(FL(p[0]*1.3),FL(p[1]*1.3),FL(p[2]*1.3));if(!rim&&n>.965&&dotAt(x,y))return[...(n>.99?SUN:COLD),1];t=FL(t*9)/9;return[...ramp(NIGHT,t),rim?.9:Math.max(.34,t)]});
// a galaxy seen along its arm: streams of light through night, gold where they are thickest
const galaxy=({rim=false}={})=>placed((p,f,x,y)=>{const bend=Math.sin(p[1]*.13)*2.2,a=f=='east'||f=='west'?p[2]:p[0],n=cloud((a+bend)*.62+20,p[1]*.075,3)*.75+cloud((a-bend)*1.3,p[1]*.15,9)*.25;
 if(rim)return[...mix(PALE,WHITE,n),1];const s=h3(FL(p[0]*1.3),FL(p[1]*1.3),FL(p[2]*1.3));if(s>.955&&dotAt(x,y))return[...(s>.98?SUN:WHITE),1];
 const t=FL(((n-.5)*2.3+.5)*9)/9;return t>.86?[...mix(SUN,WHITE,(t-.86)*5),1]:[...ramp(NIGHT,t*.98),Math.max(.4,t)]});
// the grooves between the fingers stay dark, so that a fist reads as fingers and not as a block
const groove=(lo,mid,hi,edge,g=[.8,1,1])=>(mat,name)=>(f,W,H,r,c)=>{const q=mat(f,W,H,r,c);return(x,y)=>{const v=q(x,y);if(v[3]<0)return v;const e=name=='finger'||name=='thumb';
 if(e&&W>1.1&&Math.min(x,W-x)<.32)return[...lo,g[0]];if(e&&y<.45)return[...edge,g[1]];return[...mix(mid,hi,Math.max(0,Math.min(1,(lum(v)/205-.45)*1.9))),g[2]]}};
const plain=(a,b,g)=>(f,W,H)=>(x,y)=>[...mix(a,b,Math.min(1,Math.min(x,W-x,y,H-y)/Math.min(W,H)*2.4)),g],thread=(a,b,g=1)=>(f,W)=>(x,y)=>[...(Math.abs(x/W-.5)<.32?a:b),g];
// her porcelain has no light of its own but on the tendons, faintly
const SKINS={
 porcelain:{core:flesh,rim:flesh,band:gold,hand:groove([74,56,112],[150,130,186],[226,214,244],[250,244,255],[0,0,0]),skin:plain([122,102,160],[182,164,214],0),bone:plain([112,92,152],[246,238,255],0),seam:thread([238,226,255],[122,102,160],0)},
 night:{core:night({lift:.16}),rim:night({rim:true}),band:gold,hand:groove([16,10,40],[58,36,124],[132,98,220],[206,186,250]),skin:plain([46,28,98],[78,50,152],1),bone:plain([96,64,178],[178,146,246],1),seam:thread(WHITE,SUN)},
 galaxy:{core:galaxy(),rim:galaxy({rim:true}),band:plain([190,148,66],SUN,1),hand:groove([92,62,170],[170,138,238],[250,244,255],[255,250,255]),skin:plain([186,160,240],[236,224,255],1),bone:plain([214,194,252],[255,250,255],1),seam:thread(WHITE,SUN)}};

// ---- the shape. LEN: how long the arm is, in concept units
export const LEN=66;const TW=256,TH=128;
const from=n=>M.bones.find(b=>b.name==n);
function make(name){const S=SKINS[name],m=new Cel('celophane_fist',TW,TH,4),A=ARM.right;m.anims={};m.poses={};
 m.bone('arm',null,[0,0,0]);
 // rounded lengths: two boxes across each other, and the corners between them carry the outline's light
 const pick=(a)=>(f,W,H,r,c)=>(a.includes(f)?S.core:['up','down'].includes(f)?S.core:S.rim)(f,W,H,r,c);
 const W=t=>t<.03?3.9:t<.12?4.1:t<.25?4.9:t<.42?5.8:t<.62?6.3:t<.8?6.1:5.9,N=11;
 for(let i=0;i<N;i++){const a=LEN*i/N,h=LEN/N,w=W((i+.5)/N);m.box('arm',[-w/2,a-.6,-w*.34],[w,h+.7,w*.68],pick(['east','west']),{name:'fore'});m.box('arm',[-w*.34,a-.6,-w/2],[w*.68,h+.7,w],pick(['north','south']),{name:'fore'})}
 m.box('arm',[-2.7,5,-2.7],[5.4,2.6,5.4],S.band,{name:'bracelet'});m.box('arm',[-2.45,8.6,-2.45],[4.9,.8,4.9],S.band,{name:'bracelet'});
 m.finish();
 // her own hand, which is at true size already
 const piv=from('hand_right').pivot,copy=(b,to,parent,scale=1)=>{const s=from(b);m.bone(to,parent,sub(s.pivot,piv),[0,0,0]);const n=m.bones.at(-1);n.cubes=s.cubes.map(c=>({...c,uv:undefined,from:sub(c.from,piv),pivot:sub(c.pivot,piv),mat:S.hand(c.mat,c.name)}));return n};
 m.bone('hand','arm',[0,0,0]);copy('hand_right_skin','palm','hand');copy('knuckles_right_fine','knuckles','hand');
 A.fingers.forEach((F,i)=>F.names.forEach((b,j)=>{const thumb=F.names.length==2,flat=F.flat[j],ease=thumb?[[14,0,4],[14,0,0]][j]:[[22,38,26][j],0,0],shut=thumb?[[58,0,-10],[0,0,-78]][j]:[[82,95,68][j],0,0];
  copy(b,'finger'+i+j,j?'finger'+i+(j-1):'hand');m.poses['finger'+i+j]=[flat,add(flat,ease),shut]}));
 // the back of the shut hand: a rounded swell, four knuckles in an arch, and tendons that run to them as seams of light
 m.bone('back','hand',[0,-20,0]);const Y=y=>y-299.29,X=x=>x-45,c=(x,y,z,w,h,d,mat,rot=[0,0,0])=>m.box('back',[X(x)-w/2,Y(y)-h/2,z-d/2],[w,h,d],mat,{rot,d:3});
 c(45,288,3.6,13.4,19,3,S.skin);c(45.4,288.5,5,10,16,2,S.skin);c(45,286,.4,17.6,11,4,S.skin);c(45,296,.6,13.6,8,7.4,S.skin);
 for(const[i,x]of[51.9,47.3,42.7,38.1].entries()){const h=[3,4.3,3.4,1.4][i];c(x,[279.6,278.8,279.4,280.6][i],h,3.7,5.4,5.4,S.bone,[45,0,0]);
  const a=[X(45+(x-45)*.32),Y(297),6.4],z=[X(x),Y(282),h+3.4],v=sub(z,a),l=Math.hypot(...v);m.box('back',[(a[0]+z[0])/2-.6,(a[1]+z[1])/2-l/2,(a[2]+z[2])/2-.6],[1.2,l,1.2],S.seam,{d:3,rot:[Math.asin(v[2]/l)*DEG+180,0,Math.atan2(v[0],-v[1])*DEG]})}
 return m.pack()}

// She holds a chord. The wrist leads each phrase, the little finger curls last.
// One key a tick: reach, arm away from the hole, wrist back, curl of each of the five fingers.
function casting(m){
 const clip=(ticks,key)=>Array.from({length:ticks+1},(_,t)=>key(t).map(v=>+v.toFixed(4)));
 const S=t=>soft(Math.max(0,Math.min(1,t))),f=[0,1,2,3,4],wave=Math.sin;
 function hold(t,strain){
  const a=t*Math.PI/40,b=wave(a),tremble=strain*wave(12*a)*(.65+.35*wave(3*a));
  return[1+.012*b-strain*.065+.008*tremble,3+2*b+strain*4+tremble,
   -50-3*wave(a-.5)+strain*13-2*tremble,
   ...f.map(i=>[.28,.32,.43,.56,.42][i]+.095*wave(2*a-.75*i)+.05*wave(3*a-.42*i)
    +strain*(.22+.07*wave(4*a-i)+.035*tremble))]}
 const cast=clip(80,t=>hold(t,0)),alone=clip(80,t=>hold(t,1));
 // The fist breaks open from the index out. On release the wrist buckles before the fingers follow.
 const open=clip(28,t=>hold(t,0).map((v,i)=>{const d=i<3?i*2:2+(i-3)*1.55;
  return(i==0?1:i<3?0:2)*(1-S((t-d)/(28-d)))+v*S((t-d)/(28-d))}));
 const fall=clip(28,t=>{const k=t/28;
  return[1-S(k**1.55),-21*wave(k*Math.PI),36*S(t/15),...f.map(i=>.98*S((t-2-i)/13))]});
 const tips={};for(const b of m.bones)if(/^finger([0-3]2|41)$/.test(b.name))
  tips[b.name]=[b.pivot[0],Math.min(...b.cubes.map(c=>c.from[1])),b.pivot[2]].map(v=>+v.toFixed(3));
 return{open,cast,alone,fall,tips}}
/** For the game: each bone with its turning point and its faces, 4 corners of [x, y, z, u, v] and the face's direction. In pixels. */
function mesh(m){const r=v=>+v.toFixed(3)+0;return{texture:[TW,TH],length:LEN*SIZE,bones:m.bones.map(b=>{const only={...b,parent:null,pivot:[0,0,0],rotation:[0,0,0]},t=Object.assign(Object.create(Object.getPrototypeOf(m)),m,{bones:[only]});
  return{name:b.name,parent:b.parent??'',pivot:b.pivot.map(r),poses:m.poses[b.name]??[],faces:t.quads().filter(q=>q.uv[2]&&q.uv[3]).map(({p,n,uv:[u,v,w,h]})=>[...n.map(r),...p.flatMap((c,i)=>[...c.map(r),...[[u,v],[u+w,v],[u+w,v+h],[u,v+h]][i]])])}})}}
const all=Object.fromEntries(Object.keys(SKINS).map(n=>[n,make(n)]));export default all;
if(process.argv[1]?.endsWith('celophane_fist.mjs')){const dir=process.argv[2]?process.argv[2]+'/':new URL('../../src/main/resources/assets/slop_bosses/',import.meta.url).pathname,at=n=>process.argv[2]?dir+n.split('/').at(-1):dir+n,put=(f,d)=>{fs.mkdirSync(at(f).replace(/[^/]*$/,''),{recursive:true});fs.writeFileSync(at(f),d)};
 const first=JSON.stringify(mesh(all.porcelain));for(const[n,m]of Object.entries(all)){if(JSON.stringify(mesh(m))!=first)throw Error(n+' is packed differently');
  put(`textures/effect/celophane_fist_${n}.png`,png(TW,TH,m.tex));put(`textures/effect/celophane_fist_${n}_glow.png`,png(TW,TH,m.glow))}
 put('mesh/celophane_cast.json',JSON.stringify(casting(all.porcelain))+'\n');
 put('mesh/celophane_fist.json',first+'\n');const p=all.porcelain,g=p.bounds();console.log('boxes',p.bones.flatMap(b=>b.cubes).length,'rows',p.used,'bounds',g,'bytes',first.length)}
