// The clips of the later four of Bula's attacks (#231), with the same helpers as bula_attacks.mjs.
//  procession                    1.6 s: the skulls come off him and fly
//  garden                        1.9 s: the flowers in his hand are cast over the land
//  firmament                     1.9 s: the hands that reached into the sky pull its stars down
//  hand_raise, hand_lie, hand_home   2.0 s: the slam; the hand lies there; it is taken home
//  hand_sweep                    1.9 s: the hand goes across the ground from his right to his left
export function late({bone,R,Pm,Sc,at,arm,page,trail,act,S,TAU,side,names,ARMS,ribbons,flowers,clouds,dangles,world,face,ground,aimStaff}){
 const out={},skulls=names.filter(n=>/^skull_(right|left)_\d$/.test(n)),tiny=v=>Math.max(.001,v);

 // ---- the skulls. He draws himself together over them, then opens his chest and they are gone, the top ones first
 out.procession=act(4,'once',(now,t)=>{const shut=at(t,[.1,0],[1.25,1],[1.42,1],[1.6,0]),open=at(t,[1.42,0],[1.6,1],[2.3,1],[3.5,0]);page(now,t,null,.05,2.5,{much:.35});
  R(now,'body',11*shut-9*open);Pm(now,'body',0,-3*shut+3*open,4*shut-3*open);R(now,'head',13*shut-14*open);R(now,'ruff',6*shut-6*open);trail(now,t,u=>at(u,[.1,0],[1.25,11],[1.42,11],[1.6,-9],[2.3,-9],[3.5,0]));
  for(const n of['right_2','left_2','right_3','left_3'])arm(now,n,[[.35,-.2,-.85],[-.5,.35,-.8],[-.55,.5,-.6]],[.45*shut]);
  for(const n of['right','left'])R(now,'skulls_'+n,-4*shut+7*open,0,side(n+'_1')*5*open);
  for(const n of skulls){const i=+n.slice(-1)-1+(n[6]=='l'?.5:0),d=.05*i,go=at(t-d,[1.45,0],[1.62,1]),home=at(t-d,[2.7,0],[3.4,1]),rattle=shut*(1-go)*S(TAU*(5*t+i*.37));
   if(t-d<2.6){R(now,n,5*rattle-20*go,0,7*rattle);Pm(now,n,0,0,-16*go);Sc(now,n,tiny(1-at(go,[.5,0],[1,1])))}else Sc(now,n,tiny(home))}},24);

 // ---- the flowers. The hand is drawn in to his chest, and casts them in one wide throw, palm up
 out.garden=act(4.4,'once',(now,t)=>{const n='right_3',draw=at(t,[.2,0],[1.45,1],[1.7,1],[1.88,0]),cast=at(t,[1.7,0],[1.92,1],[2.7,1],[4,0]);page(now,t,n,.05,2.8,{much:.75});
  arm(now,n,[[.55-.1*cast,-.35+.35*cast,-.6-.5*cast],[-.75*draw+.75*cast,.35+.1*cast,-.75-.3*cast],[-.6*draw+.95*cast,.5-.15*cast,-.6-.3*cast]],[Math.max(draw,cast)]);
  R(now,'body',4*draw-6*cast,-13*draw+15*cast,3*draw-3*cast);R(now,'head',9*draw-5*cast,-8*draw+9*cast);trail(now,t,u=>at(u,[.2,0],[1.45,4],[1.7,4],[1.92,-6],[2.7,-6],[4,0]));
  const go=at(t,[1.84,0],[1.96,1]),home=at(t,[2.9,0],[3.9,1]);Sc(now,'blossom',tiny((1+.35*draw)*(1-go)+home*(t>2.6?1:0)));for(const[i,q]of flowers.entries()){const d=.03*(i%7);R(now,q,10*at(t-d,[.3,0],[1.5,1],[1.75,1],[1.95,-1],[2.9,0]));Sc(now,q,1+.22*at(t-d,[.3,0],[1.5,1],[1.9,.2],[3,0]))}},24);

 // ---- the stars. All that can reach goes up after them, he leans back, and pulls the sky down
 const UP={1:[[.4,1,.1],[.1,1,-.1],[0,1,-.25]],2:[[.65,.9,0],[.3,1,-.15],[.1,1,-.3]],3:[[.95,.55,0],[.6,.95,-.2],[.35,1,-.3]]},DOWN={1:[[.6,.1,-.9],[.35,-.45,-1],[.2,-.7,-.8]],2:[[.8,-.25,-.75],[.5,-.6,-.85],[.3,-.8,-.7]],3:[[.85,-.5,-.55],[.6,-.7,-.7],[.4,-.85,-.55]]};
 out.firmament=act(4.8,'once',(now,t)=>{page(now,t,null,.05,2.7,{much:.9,keep:ARMS.filter(n=>n!='left_2')});const pull=at(t,[1.7,0],[1.92,1],[2.7,1]),lean=at(t,[.15,0],[1.5,1],[1.7,1],[1.9,0]),fall=at(t,[1.7,0],[1.92,1],[2.7,1],[4.3,0]);
  for(const n of ARMS){if(n.endsWith('4')||n=='left_2')continue;const d=.09*(n.slice(-1)-1),k=at(t-d,[.15,0],[1.3,1],[2.75,1],[4.3,0]),q=at(t-d*.5,[1.7,0],[1.92,1]),mix=[0,1,2].map(i=>[0,1,2].map(j=>UP[n.slice(-1)][i][j]*(1-q)+DOWN[n.slice(-1)][i][j]*q));arm(now,n,mix,[k,k,k])}
  R(now,'body',12*lean-13*fall);Pm(now,'body',0,5*lean-6*fall,0);R(now,'head',14*lean-10*fall);R(now,'halo',0,0,-50*lean+30*fall);trail(now,t,u=>at(u,[.15,0],[1.5,12],[1.7,12],[1.92,-13],[2.7,-13],[4.3,0]));
  for(const n of['star_right','star_left'])Sc(now,n,tiny(1+.4*lean-pull+at(t,[3.4,0],[4.4,1])));for(const q of ribbons)R(now,q,-9*lean+14*fall)},24);

 // ---- the hand. The game lowers him meanwhile; here he leans over it with his whole weight. It lies palm down
 const LIE=[[.15,-1,-.55],[0,-1,-.3],[0,-.1,-1]],HIGH=[[.55,.85,.35],[.25,1,.25],[.1,1,.1]];
 /** How far he kneels, the legs out on the ground to either side as when he is weak. turn: to his left. */
 const kneel=(now,down,turn=5)=>{if(down<=0)return;R(now,'body',-58*down,turn*down,0);Pm(now,'body',0,-45*down,-4*down);R(now,'head',46*down);R(now,'ruff',22*down);R(now,'halo',34*down);R(now,'cape',30*down);
  for(const[s,n]of[[1,'right'],[-1,'left']]){face(now,'thigh_'+n,[Math.cos(.42*down),0,s*S(.42*down)],[0,1,0]);R(now,'shin_'+n,60*down,0,s*14*down);R(now,'foot_'+n,26*down)}
  for(const n of dangles)R(now,n,50*down);aimStaff(now,[.05,1,.1],down);
  for(const q of clouds){const P=bone(q).pivot,c=.2*down;Pm(now,q,P[0]*c,-3*down,P[2]*c)}for(const q of names.filter(n=>/^horse_/.test(n)))Pm(now,q,bone(q).pivot[0]*.35*down,-6*down,10*down)};
 const settle=(now,down)=>{if(down<=0)return;for(const n of['thigh_right','thigh_left'])ground(now,[n]);ground(now,['hand_right_1','hand_right_4','hand_left_4','staff','wheel',...dangles,'ribbon_low','ribbon_right','ribbon_left'])};
 const over=(now,lift,down)=>{const mix=LIE.map((v,i)=>v.map((q,j)=>HIGH[i][j]*(1-down)+q*down));R(now,'body',9*lift*(1-down));Pm(now,'body',0,5*lift*(1-down),0);R(now,'head',8*lift*(1-down));kneel(now,down);
  arm(now,'right_1',mix,[Math.max(lift,down)]);settle(now,down)};
 out.hand_raise=act(3,'hold',(now,t)=>{const lift=at(t,[.2,0],[1.55,1]),down=at(t,[1.8,0],[2,1]);page(now,t,'right_1',.05,99,{much:.8});over(now,lift,down);const jolt=at(t,[2,0],[2.06,1],[2.4,0]);Pm(now,'body',0,2.5*jolt,0);R(now,'fore_right_1',5*jolt);trail(now,t,u=>at(u,[.2,0],[1.55,9],[1.8,9],[2,-34]))},24);
 out.hand_lie=act(4,'loop',(now,t)=>{page(now,9,'right_1',0,99,{much:.8});over(now,1,1);const w=(k,p=0)=>S(TAU*(t/4*k+p))-S(TAU*p);R(now,'body',.8*w(1));R(now,'head',1.5*w(1,.2));for(const[i,n]of dangles.entries())R(now,n,2.5*w(1,i*.11))},12);
 out.hand_home=act(3,'once',(now,t)=>{const k=at(t,[.1,1],[2.3,0]);page(now,t+9,'right_1',0,9.4,{much:.8});over(now,k,k);trail(now,t,u=>-34*at(u,[.1,1],[2.3,0]))});
 // he kneels, and the hand goes flat over the ground from far out on his right to his left
 out.hand_sweep=act(5.2,'once',(now,t)=>{const low=at(t,[.2,0],[1.4,1],[3,1],[4.7,0]),back=at(t,[.4,0],[1.6,1],[1.78,1],[2.12,0]),go=at(t,[1.78,0],[2.12,1]),use=at(t,[.3,0],[1.4,1],[3,1],[4.5,0]);page(now,t,'right_1',.05,3.1,{much:.8});kneel(now,low,(22*back-26*go));
  const out_=[[1,-.95,-.15],[.95,-.7,-.2],[1,-.12,-.35]],in_=[[-.35,-1,-.75],[-.8,-.85,-.65],[-1,-.12,-.55]],mid=[[.3,-1,-.95],[.1,-.8,-1],[0,-.12,-1]],mix=out_.map((v,i)=>v.map((q,j)=>go<.5?q+(mid[i][j]-q)*go*2:mid[i][j]+(in_[i][j]-mid[i][j])*(go*2-1)));
  arm(now,'right_1',mix,[use]);settle(now,low)},24);
 return out}
