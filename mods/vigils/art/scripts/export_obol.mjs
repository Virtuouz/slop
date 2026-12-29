// node export_obol.mjs. Writes the coin (items.mjs) and the ferryman (ferryman.mjs) to where the game reads them.
import fs from'node:fs';import{png,about,mul,hex}from'./kit.mjs';import{obol,SILVER}from'./items.mjs';import{ferryman}from'./ferryman.mjs';
const RES=new URL('../../src/main/resources/assets/slop_vigils/',import.meta.url).pathname,N=32,save=(f,o)=>fs.writeFileSync(RES+f,typeof o=='string'?o:JSON.stringify(o,null,1)+'\n');
for(const d of['textures/item','textures/entity','models/item','vigil'])fs.mkdirSync(RES+d,{recursive:true});
// ---- the coin: the back gets the outline of the front, seen from behind
const front=obol(N,0).c,back=obol(N,1).c,at=(x,y)=>(y*N+x)*4,on=(x,y)=>x>=0&&y>=0&&x<N&&y<N&&front[at(x,y)+3]>100;
for(let y=0;y<N;y++)for(let x=0;x<N;x++){const k=at(x,y);if(!on(N-1-x,y))back.fill(0,k,k+4);else if(back[k+3]<100)back.set([...SILVER[1],255],k)}
fs.writeFileSync(RES+'textures/item/obol.png',png(N,N,front));fs.writeFileSync(RES+'textures/item/obol_back.png',png(N,N,back));
const P=16/N,Z=[7.35,8.65],els=[];const r=v=>Math.round(v*1e3)/1e3;
for(let y=0;y<N;y++){let x=0;while(x<N){if(!on(x,y)){x++;continue}let e=x;while(on(e,y))e++;const[a,b,t,u]=[x*P,e*P,y*P,(y+1)*P],f={};f.south={uv:[a,t,b,u],texture:'#front'};f.north={uv:[16-b,t,16-a,u],texture:'#back'};
 f.west={uv:[a,t,a+P,u],texture:'#front'};f.east={uv:[b-P,t,b,u],texture:'#front'};f.up={uv:[a,t,b,u],texture:'#front'};f.down={uv:[a,t,b,u],texture:'#front'};
 if([...Array(e-x)].every((_,i)=>on(x+i,y-1)))delete f.up;if([...Array(e-x)].every((_,i)=>on(x+i,y+1)))delete f.down;els.push({from:[r(a),r(16-u),Z[0]],to:[r(b),r(16-t),Z[1]],faces:f});x=e}}
const T=(rotation,translation,scale)=>({rotation,translation,scale:[scale,scale,scale]});
fs.writeFileSync(RES+'models/item/obol.json',`{
"gui_light": "front",
"textures": {"front": "slop_vigils:item/obol", "back": "slop_vigils:item/obol_back", "particle": "slop_vigils:item/obol"},
"display": ${JSON.stringify({thirdperson_righthand:T([0,0,0],[0,2.2,.6],.36),firstperson_righthand:T([0,-8,0],[1.6,3,1.2],.32),ground:T([0,0,0],[0,2,0],.36),fixed:T([0,180,0],[0,0,0],.8),head:T([0,180,0],[0,13,7],.8),gui:T([0,0,0],[0,0,0],1)})},
"elements": [
${els.map(e=>JSON.stringify(e)).join(',\n')}
]
}
`);
// ---- the ferryman: where each box is, seen from the middle of its feet
const out={texture:[ferryman.tw,ferryman.th],boxes:[]};for(const b of ferryman.bones.values())for(const c of b.cubes){const M=mul(ferryman.matrix(b.name),about(c.pivot,c.rotation));out.boxes.push({at:M.map(v=>Math.round(v*1e5)/1e5),from:c.from.map(r),size:c.size,uv:c.uv,...(c.from[1]==36&&c.size[2]==1&&c.size[0]==2?{glows:true}:{})})}
fs.writeFileSync(RES+'textures/entity/ferryman.png',png(ferryman.tw,ferryman.th,ferryman.tex));
fs.writeFileSync(RES+'vigil/ferryman.json',`{\n"texture": ${JSON.stringify(out.texture)},\n"boxes": [\n${out.boxes.map(b=>JSON.stringify(b)).join(',\n')}\n]\n}\n`);
console.log(els.length,'rows of the coin,',out.boxes.length,'boxes,',out.boxes.filter(b=>b.glows).length,'glow');
