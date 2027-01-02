"""Adapt the approved head, distinct from the handle, to the shared throw renderer."""
import sys,json,math,copy
from pathlib import Path
here=Path(__file__).resolve().parent
sys.path.insert(0,str(here.parents[1]))
from weight import seat, ease
from install import WEAPONS, install,write,DATA,ASSETS,slice_node,local
def join(tr,name):
    """Ease the loose item out of the equipped pose before the first pull.
    The game draws the loose item at full weight even while the body blends.
    Keep all active samples and all internal combo boundaries intact.
    """
    # The equipped model runs down the opposite diagonal to loose iron.
    # Apply a half turn around local X, preserving the transverse axis.
    _,a,b,c,x,y,z,w=guard
    rest=[a-.03,b,c-.09,w,z,-y,-x]
    rows=tr['iron']
    for i,r in enumerate(rows):
        t=r[0]
        left=rows[-1][0]-t
        if t<8 and name not in ('early','mow','exit'):
            target=rest
            u=t/8
        elif left<6 and name!='exit':
            target=rest
            u=left/6
        else:
            continue
        u=u*u*(3-2*u)
        sign=-1 if sum(a*b for a,b in zip(target[3:],r[4:]))<0 else 1
        for j,b in enumerate(target):
            r[j+1]=r[j+1]*u+(1-u)*b*(sign if j>=3 else 1)
        length=math.hypot(*r[4:])
        r[4:]=[v/length for v in r[4:]]

kind='anchor_chain'
moves=here/'game/moves.json'
data=json.loads(moves.read_text())
for m in data['moves']:
    m['sockets']=['eye','tip','bar','toe.l','toe.r']
    for h in m['hitWindows']:
        foot=h['line']!='eye-tip'
        if foot:h['line']='toe.l-toe.r'
        h['radius']=.45 if foot else .14
write(moves,data)
read=lambda p:json.loads(p.read_text())
lifts={}
# Split the original world height into collision travel and local pose.
# Their sum remains the approved sample, including the iron.
for name,takeoff in [('comet',15),('chest',15),('jump',12)]:
    file=here/'game'/(name+'.world.json')
    rows=read(file)
    if 'lift' not in rows[0]:
        for row in rows:
            height=max(0,min(row['tracks'][k][2] for k in ('toe.l','toe.r'))) if row['tick']>=takeoff else 0
            row['lift']=height
            for joint in row['tracks'].values():
                joint[2]=round(joint[2]-height,6)
        write(file,rows)
    lifts[name]=[[row['tick'],row['lift']] for row in rows]
install(here)
entry = WEAPONS / 'weapon_entries/anchor_chain.json'
write(entry, dict(read(entry), combat_tab=True))
guard=read(DATA/'path'/kind/'main.json')['tracks']['main'][0]
for p in (DATA/'path'/kind).glob('*.json'):
    path=read(p)
    tr=path['tracks']
    # Align the model's +Z axis with the shank and place the grip behind its joint.
    tr['iron']=[]
    prev=None
    for eye,tip in zip(tr['eye'],tr['tip']):
        x,y,z=[b-a for a,b in zip(eye[1:4],tip[1:4])]
        length=math.hypot(x,y,z)
        q=[-y,x,0,length+z]
        # Parallel transport preserves roll when the shank points directly
        # backwards. Rebuilding the frame at -Z otherwise flips the flukes.
        direction=(x/length,y/length,z/length)
        if prev is not None:
            a,b,c=prev
            u,v,h=direction
            i,j,k,m=b*h-c*v,c*u-a*h,a*v-b*u,1+a*u+b*v+c*h
            X,Y,Z,W=tr['iron'][-1][4:]
            q=[m*X+i*W+j*Z-k*Y,m*Y-i*Z+j*W+k*X,m*Z+i*Y-j*X+k*W,m*W-i*X-j*Y-k*Z]
        prev=direction
        d=math.hypot(*q)
        tr['iron'].append([eye[0],*[a-b*.94/length for a,b in zip(eye[1:4],(x,y,z))],*[v/d for v in q]])
    # Reel in across the first plant. Keep the shank near enough to
    # strike at two blocks even when the target does not step forward.
    if p.stem=='main':
        for row in tr['iron']:
            u=max(0,1-abs(row[0]-17)/6)
            row[3]-=.30*u*u*(3-2*u)
    join(tr,p.stem)
    if p.stem=='special':
        seat(tr)
    if p.stem=='comet':
        # Reel the handle toward the moving wrists as the fighter lands.
        # Sweep around his outside shoulder instead of pitching through
        # the floor on the way from the embedded point to guard.
        def angles(q):
            x,y,z,w=q
            return [math.atan2(2*(x*z+y*w),1-2*(x*x+y*y)),
                    math.asin(max(-1,min(1,2*(x*w-y*z)))),
                    math.atan2(2*(x*y+z*w),1-2*(x*x+z*z))]
        start,end=[angles(tr['iron'][i][4:]) for i in (104,-1)]
        for r,hand in zip(tr['iron'],tr['bar']):
            t=r[0]
            if t<26:continue
            u=ease((t-26)/6)
            for j in range(1,4):r[j]+=u*(hand[j]-r[j])
            yaw,pitch,roll=[a+math.remainder(b-a,2*math.pi)*u for a,b in zip(start,end)]
            pitch=min(pitch,math.asin((r[2]-.08)/2.34))
            a,b,c=[math.sin(v/2) for v in (yaw,pitch,roll)]
            d,e,f=[math.cos(v/2) for v in (yaw,pitch,roll)]
            q=[d*b*f+a*e*c,a*e*f-d*b*c,d*e*c-a*b*f,d*e*f+a*b*c]
            if sum(x*y for x,y in zip(q,tr['iron'][int(t*4)-1][4:]))<0:q=[-x for x in q]
            r[4:]=q
    if p.stem in lifts:
        # A locked throw is relative to the launch point, even in flight.
        rows=read(here/'game'/(p.stem+'.world.json'))
        for key,row in zip(tr['iron'],rows):
            hip=row['tracks']['hips']
            key[1]+=hip[0]-rows[0]['tracks']['hips'][0]
            key[2]+=row['lift']
            key[3]-=hip[1]-rows[0]['tracks']['hips'][1]
    write(p,path)
for p in (DATA/'graph'/kind).glob('*.json'):
    g=read(p)
    nodes=g['nodes']
    if p.stem=='main':
        for n in nodes.values():
            if 'links' in n:
                n['links'][:0]=[dict(on='light',direction=d,to=k) for d,k in read(here/'weapon.json')['graphs']['main'][:-1]]
    if p.stem=='comet':
        # Use the same aimed flight for every target. No phantom boot strike.
        g['ways']=[w for w in g['ways'] if w['to']!='chest']
        del nodes['chest']
        g['edges']={k:v for k,v in g['edges'].items() if not k.startswith('chest')}
        # The legacy input sends direction with the ability. Keep lift, the
        # server sweep and the loose model on precisely the same bent path.
        pathfile=DATA/'path'/kind/'comet.json'
        path=read(pathfile)
        for side,axis,bias in [('left',1,1.8),('right',1,-1.8),('back',3,-2.4)]:
            name='comet_'+side
            node=nodes[name]=copy.deepcopy(nodes['comet'])
            g['ways'].insert(0,dict(to=name,**{'from':side}))
            for blow in node['blows']:
                blow['id']=name+blow['id'][-2:]
            bent=path['tracks'][name]=copy.deepcopy(path['tracks']['iron'])
            for rows,start,duration in [(bent,12,10),(node['step'],15,12)]:
                for row in rows:
                    f=min(1,max(0,(row[0]-start)/duration))
                    row[axis]+=bias*f*f*(3-2*f)
        write(pathfile,path)
        # Two short sections keep the arms extended while the winch owns travel.
        for key in ('hang_a','hang_b'):
            n=nodes[key]=slice_node(nodes['comet'],17,22,[])
            n['step']=[[0,0,0,0],[5,0,0,0]]
            n.pop('turn',None)
            g['ways'].append(dict(to=key,**{'from':'sprint'}))
    if p.stem=='special':
        for key,start in [('early',14),('mow',36)]:
            n=nodes[key]
            nodes[key]=slice_node(n,start,n['ticks'],n['blows'])
        # Release is decided at the end of each legacy charge node.
        # Split the paid run into long strides to keep the brake responsive.
        rows=read(here/'game/special.world.json')
        load=nodes['special']
        load['step']=[[r['tick'],r['tracks']['hips'][0],0,-r['tracks']['hips'][1] or 0] for r in rows[:145]]
        load['step'][0]=[0,0,0,0]
        names=['special']+['stride_'+str(i) for i in range(4)]
        for name,start,stop in zip(names,[0,12,16,28,32],[12,16,28,32,36]):
            nodes[name]=slice_node(load,start,stop,[])
            nodes[name]['turn']=[[0,stop-start,75]]
            g['charges'][name]=dict(walk=.1,levels=[dict(after=0,node='release',velocity=[0,0,0])])
        g['ways'].extend(dict(to=k,**{'from':'sprint'}) for k in names[1:]+['mow','early'])
    for key,n in nodes.items():
        if key.startswith('hang_'):continue
        n['throw']=dict(track='iron',hand='main',leave=0,back=n['ticks'])
        if key.startswith('comet_'):
            n.update(lift=lifts['comet'],cross_edges=True,ease_lift=True)
            n['throw'].update(lock=0,track=key)
        if key in lifts:
            n.update(lift=lifts[key],cross_edges=True,ease_lift=True)
            n['throw']['lock']=0
        if key.startswith('comet'):
            # The two feet are down at 27. Return control when the landing
            # hit closes, leaving the same authored travel up to that point.
            n['ticks']=n['throw']['back']=29
            for channel in ('lift','step'):
                n[channel]=[r for r in n[channel] if r[0]<=29]
        track=n['throw']['track']
        if n['blows']:
            file=DATA/'path'/kind/(n['clip'].split('/')[-1]+'.json')
            path=read(file)
            tr=path['tracks']
            start=int(n.get('from',0)*4)
            if key not in lifts and not key.startswith('comet_'):
                # Lock each cast to the node's starting origin. The stock sweep
                # then clips progressively rather than preflighting the entire
                # reach against walls that may be behind the caster.
                track='cast_'+key
                tr[track]=copy.deepcopy(tr['iron'])
                for i,step in enumerate(n['step'],start):
                    for axis in (1,3): tr[track][i][axis]+=step[axis]
                n['throw'].update(lock=0,track=track)
                write(file,path)
        for b in n['blows']:
            b["knock_points"]=min(30,b["knock_points"])
            b.pop('swing',None)
            if b['edge']=='comet_1':
                b['track']='main'
                b['ring_radius']=2.2
                b['damage']=.82
                sample=start+int(b['contact']*4)
                g['edges'][b['edge']]=[local(tr['main'][sample],tr[foot][sample]) for foot in ('toe_l','toe_r')]
            else:
                b['track']=track
                g['edges'][b['edge']]=[[0,0,.94],[0,0,2.34]]
    if p.stem=='main':
        # Concentrate force on a large target. Test the server fact once at
        # entry, then keep that budget through the three committed follow-ups.
        combo=['main','follow_1','follow_2','follow_3']
        for key in combo:
            heavy=nodes['brace_'+key]=copy.deepcopy(nodes[key])
            if key=='main':
                # Shorten the chain while the flukes cross the boss's front.
                # The outer end can still reach a fighter's spacing of 2.45.
                file=DATA/'path'/kind/'main.json'
                path=read(file)
                track='cast_brace_open'
                rows=path['tracks'][track]=copy.deepcopy(path['tracks']['cast_main'])
                heavy['throw']['track']=track
                for b in heavy['blows']: b['track']=track
                for row in rows:
                    u=max(0,1-abs(row[0]-17)/5)
                    row[3]-=.56*u*u*(3-2*u)
                write(file,path)
            if key=='follow_1':
                # A boss cannot give ground. Catch the circle on the back foot,
                # taking out the advance so another sweep has space to turn.
                distance=heavy['step'][-1][3]+nodes['main']['step'][-1][3]
                file=DATA/'path'/kind/'main.json'
                path=read(file)
                track='cast_brace_circle'
                rows=path['tracks'][track]=copy.deepcopy(path['tracks']['cast_follow_1'])
                heavy['throw']['track']=track
                for b in heavy['blows']: b['track']=track
                for i,step in enumerate(heavy['step'],int(heavy['from']*4)):
                    u=step[0]/heavy['ticks']
                    shift=distance*u*u*(3-2*u)
                    step[3]-=shift
                    rows[i][3]-=shift
                write(file,path)
            for link in heavy.get('links',[]):
                if link['to'] in combo: link['to']='brace_'+link['to']
            for b in heavy['blows']:
                b['id']='brace_'+b['id']
                b['damage']=round(b['damage']*(.76 if key=='main' else .39),5)
            for b in nodes[key]['blows']: b['damage']=round((.46 if key=='main' else .36)*b['damage'],5)
        g['ways'].insert(-1,dict(to='brace_main',**{'from':'boss'}))
    write(p,g)
write(ASSETS/'windows'/kind/'main.json',{'*':dict(lead=0,buffer=1,late=3)})

models=WEAPONS/'assets/slop_weapons/models/item'
display=read(models/'held_weapon.json')['display']
for transform in display.values():
    transform['scale']=[round(1.8*2.34/1.6884,6)]*3
write(models/'anchor_chain.json',dict(parent='slop_weapons:item/hammer',display=display))

write(ASSETS/'windows'/kind/'comet.json',{'*':dict(lead=0,buffer=1,late=1)})
