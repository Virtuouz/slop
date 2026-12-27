// What must hold for every clip of an enderman boss (#288): nothing goes through the ground, what stands stays where it
// is, no limb goes through the body, clips meet, and nothing jumps or stands dead still.
const point=(M,p)=>[0,1,2].map(i=>M[i*4]*p[0]+M[i*4+1]*p[1]+M[i*4+2]*p[2]+M[i*4+3]),dist=(a,b)=>Math.hypot(...a.map((v,i)=>v-b[i]));
const mix=(a,b,k)=>a.map((v,i)=>v+(b[i]-v)*k);
/** b: from body(). speeds: pixels a second of the clips that walk. joins: [from, second, to, second]. hands: they stand on
 * the ground too. soft: clips in which things may come through the floor. Returns what is wrong, worst first. */
export function check(m,b,{speeds={},joins=[],hands=false,sunk=[],touch=.12}){
 const wrong=[],report={},J=['body','torso','neck','head','forearm_right','forearm_left','hand_right','hand_left','shin_right','shin_left','foot_right','foot_left'];
 const solid=Object.keys(b.corners),trunk=[];m.pose=null;
 for(const n of['body','torso','neck','head_right','head_left'])for(const c of b.bones[n].cubes)if(/^(spine|breast|pelvis|neck|skull|face|shoulder)/.test(c.name)){
  const M=m.matrix({parent:n,pivot:c.pivot,rotation:c.rotation,name:'#'}),rest=m.matrix(b.bones[n]);trunk.push({n,c,frame:{parent:n,pivot:c.pivot,rotation:c.rotation,name:'#'}})}
 const local=(M,p)=>{const q=[0,1,2].map(i=>p[i]-M[i*4+3]);return[0,1,2].map(i=>M[i]*q[0]+M[i+4]*q[1]+M[i+8]*q[2])};
 for(const[name,A]of Object.entries(m.anims)){if(name=='carry'||name=='angry'||name=='attack')continue;
  const N=Math.round(A.length*120),r=report[name]={floor:[0,''],slide:0,inside:[0,''],still:0,fast:[0,'']},stand={},was={},before={};let calm=0,longest=0;
  for(let i=0;i<=N;i++){const t=A.length*i/N;m.pose=m.sample(name,t);
   const at=Object.fromEntries(J.map(j=>[j,b.point(j)]));
   if(i%4==0&&!sunk.includes(name)){const[y,w]=b.lowest(solid);if(y<r.floor[0])r.floor=[y,w+' at '+t.toFixed(2)]}
   // what stands
   const go=(speeds[name]||0)*t;
   for(const n of['foot_right','foot_left',...(hands?['hand_right','hand_left']:[])]){if(sunk.includes(name))break;const rest=b.bones[n].pivot,p=point(m.matrix(b.bones[n]),n.startsWith('foot')?[rest[0],0,rest[2]-7]:rest),low=n.startsWith('foot')?0:rest[1];
    if(p[1]<low+touch){const q=[p[0],p[2]-go],s=stand[n]??=q;const d=Math.hypot(q[0]-s[0],q[1]-s[1]);if(d>r.slide){r.slide=d;r.who=n+' at '+t.toFixed(2)}}else delete stand[n]}
   // limbs through the body
   if(i%4==0)for(const n of['right','left']){const seg=[[at['forearm_'+n],at['hand_'+n],'forearm_'+n],[at['shin_'+n],at['foot_'+n],'shin_'+n]];const tip=point(m.matrix(b.bones['claws_'+n]),b.bones['claws_'+n].pivot);seg.push([at['hand_'+n],tip,'hand_'+n]);
    for(const{n:own,c,frame}of trunk){const M=m.matrix(frame);for(const[a,z,who]of seg)for(let k=who[0]=='h'?0:.2;k<=1;k+=.1){const p=local(M,mix(a,z,k)),d=Math.min(...p.map((v,j)=>Math.min(v-c.from[j],c.from[j]+c.size[j]-v)));if(d>r.inside[0])r.inside=[d,who+' in '+c.name+' at '+t.toFixed(2)]}}}
   if(i){let v=0;for(const j of J)v=Math.max(v,dist(at[j],was[j])*120);if(v<1){calm++;longest=Math.max(longest,calm)}else calm=0}
   // a turn that whips round within one frame of the game
   for(const[k,ch]of Object.entries(m.pose))if(ch.r&&/^(arm|forearm|hand|leg|shin|foot|head|neck)/.test(k)){const M=m.matrix(b.bones[k]),W=before[k];if(W){const tr=[0,1,2].reduce((s,x)=>s+M[x]*W[x]+M[4+x]*W[4+x]+M[8+x]*W[8+x],0),d=Math.acos(Math.max(-1,Math.min(1,(tr-1)/2)))*180/Math.PI;if(d>r.fast[0])r.fast=[d,k+' at '+t.toFixed(2)]}before[k]=M}
   Object.assign(was,at)}
  r.still=longest/120;
  const say=(bad,what)=>bad&&wrong.push(m.id+' '+name+': '+what);
  say(JSON.stringify(m.anims[name].keys).includes('null'),'has a key that is no number');
  say(r.floor[0]<b.floor-.6,`through the ground by ${(-r.floor[0]).toFixed(1)}, ${r.floor[1]}`);say(r.slide>.8&&name!='death',`slides ${r.slide.toFixed(2)}, ${r.who}`);
  say(r.inside[0]>.9,`${r.inside[1]} by ${r.inside[0].toFixed(1)}`);say(r.still>.2&&name!='death',`still for ${r.still.toFixed(2)} s`);say(r.fast[0]>32,`whips ${r.fast[0].toFixed(0)} degrees in 1/120 s, ${r.fast[1]}`)}
 for(const[f,t,g,u]of joins){m.pose=m.sample(f,t);const a=Object.fromEntries(solid.map(n=>[n,b.corners[n].map(p=>point(m.matrix(b.bones[n]),p))]));const from=m.pose;m.pose=m.sample(g,u);let gap=0,who='';
  for(const n of solid){if(from[n]&&!m.pose[n])wrong.push(`${m.id} ${g} leaves out ${n}`);const M=m.matrix(b.bones[n]);b.corners[n].forEach((p,i)=>{const d=dist(a[n][i],point(M,p));if(d>gap){gap=d;who=n}})}
  for(const n in from)if(t==99&&from[n].r&&m.pose[n]?.r)from[n].r.forEach((v,i)=>{if(Math.abs(v-m.pose[n].r[i])>90)wrong.push(`${m.id} ${f} to ${g}: ${n} would turn ${Math.round(v-m.pose[n].r[i])} degrees back`)});
  if(gap>1.6)wrong.push(`${m.id} ${f} to ${g}: jumps ${gap.toFixed(1)} at ${who}`)}
 m.pose=null;return{wrong,report}}
