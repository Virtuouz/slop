// The strokes of her first stage: what lights up, what breaks and when they hit. The bodies are in
// first.mjs. Her light is short and pale here, so that there is something left to grow in the later
// stages. Ticks from the start of each move.
import {curve,window,add} from './math.mjs';
import {slit,chips} from './floor.mjs';
import {paths} from './first.mjs';

const quiet={girth:62,pull:0,unwind:0};
/** Her light: rows of [tick, how long the trail is], and of [tick, how bright]. */
export const light=(tails,heats,bite=()=>0)=>{const tail=curve(tails),heat=curve(heats);
 return t=>({...quiet,tail:tail(t)[0],heat:heat(t)[0],bite:bite(t),split:.02})};
const plain={girth:62,foot:()=>null};
/**
 * `wait` [from, to, ticks] draws out a stretch of the wind-up. All times here are those of the
 * path; what lies behind the stretch comes so much later.
 */
export const made=(name,starts,more,hits,wait=[0,1,0],path=paths[name])=>{
 const [a,b,by]=wait,p=path,late=t=>t>=b?t+by:t<=a?t:a+(t-a)*(b-a+by)/(b-a),back=t=>t>=b+by?t-by:t<=a?t:a+(t-a)*(b-a)/(b-a+by);
 const move={...p,ticks:p.ticks+by,tell:t=>p.tell(back(t)),...plain,starts:starts.map(late),...more,light:t=>more.light(back(t)),
  hits:hits.map(h=>({...h,warned:late(h.warned),at:late(h.at),blow:h.blow.map(late)}))};
 // The same stroke with more time to wind up, for whom she has yet to turn to.
 return {...move,slower:extra=>made(name,starts,more,hits,[a,b,by+extra],path)}};

export const first=made('first',[11],{light:light([[11,0],[12.4,.12],[14.4,.26],[16,.2],[18,.05],[20,0],[30,0]],[[2,0],[6,.3],[10,.5],[15.4,.55],[18,.25],[22,.08],[30,.05]])},
 [{name:'cut',warned:4,at:13.8,blow:[12.2,15],edge:true}],[5,9.5,1.5]);
export const answer=made('answer',[9.6],{light:light([[9.6,0],[11,.12],[13,.26],[14.4,.18],[16.4,.04],[18,0],[30,0]],[[1,0],[5,.3],[9,.5],[14,.55],[17,.25],[21,.08],[30,.05]])},
 [{name:'cut',warned:3,at:12.2,blow:[10.4,14],edge:true}],[3.6,8,3]);
export const shaft=made('shaft',[9.4],{girth:62,light:light([[9.4,0],[26,0]],[[1,0],[5,.16],[8,.3],[12,.34],[15,.12],[26,.05]])},
 [{name:'butt',warned:2.5,at:11.2,blow:[9.6,12.6],butt:true}],[4,8,3]);
export const reap=made('reap',[14.4],{light:light([[14.4,0],[16.4,.14],[19,.28],[20.6,.2],[23,.04],[25,0],[38,0]],[[2,0],[7,.3],[12,.5],[20,.55],[23,.25],[28,.08],[38,.05]],t=>.25*window(t,4,6,14,16))},
 [{name:'pull',warned:4,at:17,blow:[14.4,21],edge:true}],[4,9,1.6]);
export const moon=made('moon',[11],{light:light([[11,0],[13,.16],[16,.3],[19,.3],[21,.16],[23,.03],[25,0],[36,0]],[[2,0],[6,.3],[10,.5],[20,.55],[23,.25],[28,.08],[36,.05]],t=>.2*window(t,3,5,11,12))},
 [{name:'circle',warned:4,at:14.5,blow:[11.4,22],edge:true}],[4,10,3]);
const struck=paths.verdict.struck,bite=[1.4,-76];
export const verdict=made('verdict',[14.6],{light:light([[14.6,0],[16,.14],[17.4,.32],[18.6,.24],[21,.06],[23,0],[62,0]],[[2,0],[7,.35],[13,.6],[18.6,.75],[22,.4],[28,.15],[44,.12],[50,.05],[62,.04]],
  t=>Math.max(window(t,18.1,18.4,19.2,20.6),.25*window(t,26,26.8,27.6,28.4),.25*window(t,36,36.8,37.8,38.6),.4*window(t,43,43.6,44.4,45.2))),
  breaks:{at:struck,until:27,force:.4,foot:bite},foot:t=>t>17&&t<46?bite:null,
  furrows:[slit(add(bite,[0,8]),add(bite,[0,-13]),struck,.5,2,8)],
  stones:[...chips(10,bite,struck,2.1,2.1,31),...chips(5,bite,43.8,1.4,1.6,57)]},
 [{name:'verdict',warned:4,at:18,blow:[15.4,18.8],edge:true}]);
export const strokes={first,answer,shaft,reap,moon,verdict};
