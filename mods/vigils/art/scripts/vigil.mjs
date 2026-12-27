// A keeper and its fire at one moment.
import{tr,rot,sc,chain,app,texId}from'./kit.mjs';import{KEEPERS,SCALE,coals,between}from'./keepers.mjs';import{flame,sparks,smoke,glow}from'./fire.mjs';
export const KIT={hands:{w:11,h:19,low:1.8},hollow:{w:12,h:32,low:3},burden:{w:13,h:25,low:3}};
/** s: stance, x: {at,yaw,t,eye,smoke,heat} */
export function vigil(m,s,{at=[0,0,0],yaw=0,t=0,eye,heat=s.fire,fume=.5,fire=s.fire,scale=SCALE,light=1}){const M=chain(tr(...at),rot([0,yaw,0]),sc(scale)),pose=m.stance(s),k=KIT[m.id.slice(6)],P=app(M,m.fire),px=scale;
 const q=m.quads(M,pose),tex=[coals(m,t,heat)],add=a=>{q.push(...a.q);tex.push(...a.tex)};
 add(flame(t,P,eye,fire,{px,w:k.w,h:k.h,seed:m.id.length+yaw%7}));if(m.faceFire&&fire>.05){const F=app(chain(M,m.matrix('head',pose)),m.faceFire);add(flame(t+5,F,eye,.35+.65*fire,{px,w:8,h:15,seed:5,spread:.55}))}if(fire>.05)add(sparks(t,P,eye,Math.round(4+9*fire),{rise:20+16*fire,spread:3,size:scale*.8}));if(fume>0)add(smoke(t,[P[0],P[1]+(fire>.05?k.h*px*.75*fire:0),P[2]],eye,fire>.05?9:16,{al:.4*fume,size:fire>.05?2:1.5,rise:fire>.05?34:44,spread:fire>.05?1.6:.5,drift:fire>.05?5:3}));
 const extra=m.faceFire?glow(t+3,app(chain(M,m.matrix('head',pose)),[0,26,-4]),fire*light*.5,{size:1}):[];
 return{q,tex,lights:[...extra,...glow(t,[P[0],P[1]+k.low+2*fire,P[2]],fire*light,{seed:m.tid})]}}
