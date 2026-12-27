// How the two enderman bosses move. The moves are in enderman_colossus.mjs and enderman_star.mjs; what lies over
// other movements, and so holds only a few bones, is here.
import{reach}from'./enderman_moves.mjs';
import*as colossus from'./enderman_colossus.mjs';
import*as star from'./enderman_star.mjs';
import{check}from'./enderman_checks.mjs';
const SIDES=[[1,'right'],[-1,'left']];
const bone=(m,n)=>m.bones.find(b=>b.name==n);
const K=(...ks)=>ks.map(([t,v])=>[+t.toFixed(4),v||[0,0,0]]);
const R=(...ks)=>({r:K(...ks)}),P=(...ks)=>({p:K(...ks)});
const only=(m,o)=>Object.fromEntries(Object.entries(o).filter(([b])=>bone(m,b)));

/** Provoked: it lies over walking and standing, so it keys nothing those move. The wound of the chest stays open and
 * the face will not hold still. Without this the old model's enrage loop would stand in and pin the arms. */
function angry(m){const L=1.6,k={head:R([0],[1,[0,0,0]],[1.04,[0,0,14]],[1.09],[1.13,[0,0,-12]],[1.18],[L]),chest_eye:{s:[[0,1.3],[.8,1.45],[L,1.3]]}};
 for(const[s,n]of SIDES){k['rift_'+n]=P([0,[s*2,0,0]],[1,[s*2,0,0]],[1.08,[s*3,0,0]],[L,[s*2,0,0]]);
  k['head_'+n]=P([0,[s*1.2,0,0]],[1,[s*1.2,0,0]],[1.06,[s*2,0,0]],[1.2,[s*1.2,0,0]],[L,[s*1.2,0,0]])}
 return{length:L,loop:'loop',keys:only(m,k)}}

/** The Colossus tucks the block under its face with one hand and goes on three; the Star-Eater holds it to its belly. */
function carrying(m,quad){const item=n=>bone(m,'item_'+n).pivot;
 const carry=(()=>{const k={},sides=quad?[[1,'right']]:SIDES;for(const[s,n]of sides){const target=quad?[5,24,-30]:[s*7,66,-18];
    const o=reach(m,[['arm_'+n,0,20,-160,170],['arm_'+n,2,0,-100,100],['forearm_'+n,0,30,-20,150]],'item_'+n,target);
    k['arm_'+n]=R([0,o['arm_'+n]],[1,o['arm_'+n]]);k['forearm_'+n]=R([0,o['forearm_'+n]],[1,o['forearm_'+n]]);
    const curl=R([0,[quad?35:-30,0,0]],[1,[quad?35:-30,0,0]]);k['claws_'+n]=curl}
  return{length:1,loop:'loop',keys:only(m,k)}})();
 m.pose=carry.keys.arm_right&&Object.fromEntries(Object.entries(carry.keys).map(([b,c])=>[b,{r:c.r[0][1]}]));
 {const at=m.matrix(bone(m,'item_right')),p=item('right'),grip=[0,1,2].map(i=>at[i*4]*p[0]+at[i*4+1]*p[1]+at[i*4+2]*p[2]+at[i*4+3]);
  bone(m,'carried_block').pivot=[quad?+grip[0].toFixed(1):0,+grip[1].toFixed(1),+grip[2].toFixed(1)]}m.pose=null;
 return carry}

/** All the clips of one boss. Throws if one of them breaks what must hold for all: see enderman_checks.mjs. */
const all=(m,quad,own,moves)=>{const made=moves(m);m.anims={...made,angry:angry(m),carry:carrying(m,quad)};const{wrong}=check(m,m.body,own.CHECKS);if(wrong.length&&!process.env.LOOSE)throw Error(wrong.join('\n'));return m.anims};
export const colossusMoves=m=>all(m,true,colossus,colossus.colossusMoves),starMoves=m=>all(m,false,star,star.starMoves);
export const SETTINGS={colossus:{strikes:colossus.strikes,walk:colossus.GAITS},star:{strikes:star.strikes,walk:star.GAITS}};
