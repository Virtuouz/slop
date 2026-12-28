// The blows of her second stage: what lights up, what breaks and when they hit. She and her claw both
// want the scythe, and neither gives in: it is dragged, wrung, stuck and torn loose. The bodies are in
// second_anchor, _leash, _phrase and _split.mjs. Ticks from the start.
//
// A blow is the scythe's unless it says `by`: her claw, the points of her legs, all of her body, or a
// furrow that runs through the floor. `split` gathers the light of the blade where it has struck.
import {curve,ramp,window,add} from './math.mjs';
import {slit,chips} from './floor.mjs';
import * as anchor from './second_anchor.mjs';
import * as split from './second_split.mjs';
import * as phrase from './second_phrase.mjs';
import * as leash from './second_leash.mjs';

const TALONS=[1,2,3,4].map(n=>`s23_claw_${n}b`);
/** The light of her talons: rows of [tick, how bright] and of [tick, how long], and when they start. */
export const talons=(heats,tails,starts)=>{const heat=curve(heats),tail=curve(tails);
 return TALONS.map((bone,i)=>({bone,edge:'talon',girth:34,starts,light:t=>({tail:(1-.12*i)*tail(t)[0],heat:heat(t)[0]})}))};
const lit=(tails,heats,bite,gather=()=>.02)=>{const tail=curve(tails),heat=curve(heats);
 return t=>({tail:tail(t)[0],heat:heat(t)[0],bite:bite(t),split:gather(t)})};
const crack=(at,until,force,[x,z])=>({at,until,force,foot:[x,z]});

// ------------------------------------------------------------------ anchor swing
const pole=[anchor.pole[0],anchor.pole[2]],planted=22.6;
const swing={...anchor,girth:60,starts:[20.4,53],
 light:lit([[20.4,0],[21.4,.2],[22.6,.3],[24,.1],[25.5,0],[53,0],[54.5,.06],[57,0]],[[5,0],[12,.35],[16,.8],[20,1],[23.6,1],[26,.5],[36,.35],[44,.12],[54,.12],[58,0]],
  t=>Math.max(window(t,22.5,22.7,23.4,24.6),.55*window(t,38.8,39,40.2,41),.4*window(t,53,53.4,54,54.6)),t=>.02+.98*ramp(t,21.8,22.8)),
 breaks:[crack(planted,56,.42,pole)],foot:t=>t>38&&t<42?[t<39.8?9:-2,t<39.8?-9:-21]:pole,
 // The points of her legs cut, not the scythe.
 limbs:['right','left'].map((s,i)=>({bone:'tip_'+s,edge:'foot',girth:38,starts:[25],
  light:t=>({tail:curve([[25,0],[26.5,.2],[29,.5],[32,.5],[35,.3],[38,.08],[39,0]])(t)[0]*(i?.8:1),heat:curve([[24.6,0],[26.4,.8],[28,1],[33,1],[36,.6],[39,0]])(t)[0]})})),
 furrows:[slit([pole[0]-5,pole[1]-1],[pole[0]+30,pole[1]+4],planted,.3,1.9)],stones:chips(11,pole,planted,1.9,2.2,3),
 hits:[{name:'right_leg',blow:[25,34],by:'leg_right'},{name:'left_leg',blow:[25,34],by:'leg_left'}]};

// ------------------------------------------------------------------ split and tear
const bite=[split.point[0],split.point[2]];
const torn={...split,girth:60,starts:[25,64.2],
 light:lit([[25,0],[26.2,.25],[27.4,.42],[28.6,.34],[30,.14],[32,0],[64.2,0],[66,.1],[70,.2],[72.4,.42],[74.5,.4],[77,.16],[79,0]],
  [[3,0],[7,.3],[15,.35],[19,.8],[23,1],[31,1],[35,.45],[44,.2],[56,.2],[61,.9],[64,1],[74,1],[78,.5],[84,.1],[100,.06],[112,0]],
  t=>Math.max(window(t,28.2,28.5,29.4,30.6),.25*window(t,36,36.6,37.2,38),.25*window(t,46,46.6,47.2,48),window(t,64,65,71.4,72.4)),t=>.02+.98*ramp(t,27.4,28.7)*(1-ramp(t,60,63))),
 breaks:[crack(split.struck,40,.55,bite)],foot:t=>t>25&&t<64?bite:null,
 furrows:[slit(add(bite,[0,9]),add(bite,[0,-52]),split.struck,1.5,2.1,16)],stones:chips(9,bite,split.struck,2.1,2.1,31),torn:split.torn,
 hits:[{name:'split',blow:[25,28.7]},{name:'tear',blow:[64,72.5]}]};

// ------------------------------------------------------------------ the claw's leash
const {first:grab,second:bend,third:stop,holds}=leash;
const dragging={...leash,girth:62,starts:[20.8],
 limbs:talons([[3,0],[7,.6],[10,1],[35,1],[40,.35],[46,.25],[58,.3],[63,.1],[66,0]],[grab,bend,stop].flatMap(a=>[[a-1.8,0],[a-.2,.3],[a+.6,.3],[a+2.6,0]]),[grab,bend,stop].map(a=>a-1.8)),
 light:lit([[20.8,0],[23,.12],[26,.2],[28,.42],[30,.46],[31.6,.24],[34,.08],[36,0]],[[8,0],[13,.35],[17,.7],[20,1],[31,1],[35,.6],[40,.25],[50,.1],[leash.ticks,0]],
  t=>Math.max(window(t,15.2,15.4,16.2,17.2),.55*window(t,21,22,25.4,26),window(t,26.2,26.5,27.2,28),.6*window(t,28,28.6,33,34),.9*window(t,34.2,34.5,35.4,36.6),.5*window(t,62.2,62.6,63.2,64))),
 // Sparks and cracks where the claw takes hold. The blade scrapes chips off behind her.
 breaks:[crack(grab,19,.36,holds[0]),crack(bend,30,.4,holds[1]),crack(stop,38,.34,holds[2])],foot:t=>t>34?holds[2]:t>26?holds[1]:t>14.6?holds[0]:null,
 sprays:[[21.6,33.6]],grooves:[[21.6,34.6,true]],scratches:[grab,bend,stop],
 stones:[...chips(7,holds[0],grab,1.8,2,11),...chips(9,holds[1],bend,2.2,2.1,23),...chips(8,holds[2],stop,2,2,37),...chips(7,holds[2],62.6,1.7,2,91)],
 hits:[{name:'drag',blow:[20.8,34],by:'body'},{name:'bend',blow:[20.8,34]}]};

// ------------------------------------------------------------------ hook, haul, and the wrong hand
const {landed,cut,wrong}=phrase,last=phrase.ticks,LAND=[-1,-27];
const hooking={...phrase,girth:62,starts:[12.4,46.8],
 limbs:talons([[24.6,0],[27.4,.8],[29,1],[32.4,1],[36,.3],[39,0],[53.5,0],[57,.35],[63,.6],[66,1],[74.5,1],[79,.35],[84,0]],[[29.6,0],[30.4,.12],[31.2,.3],[32,.22],[34,0],[71,0],[71.8,.12],[73,.32],[74,.24],[76.5,0]],[29.6,71]),
 light:lit([[12.4,0],[14,.2],[16.4,.42],[18,.3],[19.6,.05],[21,0],[46.8,0],[48,.2],[49.6,.46],[51.4,.44],[53,.2],[55.4,0]],
  [[2,0],[6,.5],[9,.9],[12,1],[21,1],[26,.7],[30,.3],[33,.3],[37,.2],[41.5,.8],[45,1],[52,1],[56,.4],[62,.2],[72,.2],[78,.2],[90,.06],[last,0]],
  t=>Math.max(.35*window(t,14,15,18,19),.9*window(t,20,20.5,25,27),window(t,31.2,31.5,32.4,33.6),.6*window(t,51.6,52,52.8,53.6),window(t,73.2,73.5,74.4,75.6))),
 breaks:[crack(landed,40,.42,LAND),crack(wrong,80,.5,phrase.claws)],foot:t=>t>31&&t<47?LAND:t>73&&t<90?phrase.claws:null,
 grooves:[[20.2,27]],scratches:[landed,wrong],stones:[...chips(8,LAND,landed,2,2,51),...chips(10,phrase.claws,wrong,2.3,2.2,77)],
 hits:[{name:'hook',blow:[12.4,26]},{name:'claw',blow:[29,31.6],by:'claw'},{name:'cut',blow:[46.8,52.5]},{name:'wrong_hand',blow:[71,73.6],by:'claw'}]};
/** Her clean cut and the claw's answer, without the hook before them. */
const LATE=36,answer={...hooking,starts:[46.8],grooves:[],scratches:[wrong],breaks:hooking.breaks.slice(1),stones:hooking.stones.filter(s=>s[2]>LATE),hits:hooking.hits.slice(2),
 light:t=>{const l=hooking.light(t);return {...l,tail:t<46?0:l.tail,bite:t<46?0:l.bite}},foot:t=>t>73&&t<90?phrase.claws:null};

export const strokes={leash:dragging,split:torn,anchor:swing,phrase:hooking,wrong:answer};
export {crack,lit};
