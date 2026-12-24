// Three rough silhouettes for Frater 474, in flat colors, each beside a player.
import{Model,sh,scene,text,save,blit,player,strut,at}from'./frater_474_lib.mjs';
const flat=(c,g=0)=>(f,w,h,r)=>(x,y)=>[...sh(c,.92+r()*.16),g];
const ROBE=flat([34,30,42]),PALE=flat([206,192,166]),GLOW=flat([150,238,255],1),CORD=flat([92,124,122]),SHADE=flat([20,22,34]);
function idea(id,build){const m=new Model(id,256,256,2);m.bone('root',null,[0,0,0]);build((p,s,mat,o)=>at(m,'root',p,s,mat,o),(a,b,t,mat,dz)=>strut(m,'root',a,b,t,mat,'root',dz));return m.pack()}
const brother=idea('brother',(C,S)=>{C([0,13,0],[15,26,10],ROBE);C([0,34,0],[13,16,8],ROBE);C([0,47,0],[12,12,11],ROBE);S([0,52,0],[0,56,6],5,ROBE);C([0,39,-6],[8,24,1],PALE);
 for(const s of[-1,1]){S([s*8,39,0],[s*13,30,-1],5,ROBE);S([s*13,30,-1],[s*10,s>0?35:28,-10],5,ROBE);C([s*12,23,-6],[5,14,7],ROBE);C([s*10,s>0?39:28,-11],[3,s>0?7:2,s>0?2:7],PALE)}
 C([0,12,-5.6],[6,22,1],flat([4,4,8]));C([0,44,-6.8],[5,5,1],GLOW);for(const s of[-1,1]){C([s*19,17,14],[11,34,7],SHADE);C([s*19,40,14],[9,11,8],SHADE)}});
const scribe=idea('scribe',(C,S)=>{C([0,8,2],[17,16,14],ROBE);S([0,14,3],[0,30,0],13,ROBE,11);S([0,30,0],[0,35,-10],12,ROBE,10);C([0,34,8],[18,15,12],ROBE,{rot:[25,0,0]});C([0,36,-15],[10,11,10],ROBE);C([0,29,-20],[7,16,1],PALE);
 for(const s of[-1,1]){S([s*8,33,-8],[s*17,20,-10],5,ROBE);S([s*17,20,-10],[s*15,3,-19],4,ROBE);C([s*15,1.5,-21],[5,2,7],PALE);for(const[a,b]of[[[s*5,36,10],[s*13,50,8]],[[s*13,50,8],[s*13,52,-8]],[[s*13,52,-8],[s*6,40,-16]]])S(a,b,2,CORD)}C([0,34,-21],[4,4,1],GLOW)});
const hung=idea('hung',(C,S)=>{C([0,21,0],[9,22,7],ROBE);S([-3,12,0],[-5,7,3],4,ROBE);S([3,12,0],[6,6,-1],4,ROBE);C([0,37,0],[12,11,8],ROBE);C([1,47,-1],[10,11,10],ROBE,{rot:[0,0,-22]});C([1,40,-6],[7,20,1],PALE,{rot:[0,0,-10]});C([2,45,-7],[4,4,1],GLOW);
 for(const s of[-1,1]){S([s*6,40,0],[s*17,39,0],4,ROBE);S([s*17,39,0],[s*26,44,-4],4,ROBE);C([s*19,32,0],[6,13,4],ROBE);C([s*28,46,-5],[5,3,3],PALE);S([s*16,39,0],[s*20,66,2],2,CORD);S([s*3,41,3],[s*7,68,6],2,CORD)}});
export function ideasSheet(file){const W=2100,H=560,o=new Uint8ClampedArray(W*H*4),P=player();
 [[brother,'A  THE SILENT BROTHER'],[scribe,'B  THE STOOPED SCRIBE'],[hung,'C  THE HUNG LISTENER']].forEach(([m,l],i)=>{const b=new Uint8ClampedArray(700*H*4);
  scene(b,700,H,[{m,x:88},{m:P,x:20}],{yaw:200,pitch:5,scale:6.2,base:H-70,bg:[92,98,108],floor:[70,72,70]});text(b,700,l,350,H-40,3);blit(o,W,b,700,i*700,0)});save(file,W,H,o)}
