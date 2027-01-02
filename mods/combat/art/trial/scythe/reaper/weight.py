"""Timing for the two weights. Each pair maps screen ticks to the even take."""
from take import sample

# Anchors include the visible stroke boundaries and the instant of contact.
paths = {
    'A': {
        'forward': [(0,0),(3,3),(6.75,6),(11,9.5),(17,14),(19,16),(23,20)],
        'back': [(0,0),(6,5),(9,7.5),(12.75,10.75),(17,15),(24,22)],
        'crouch': [(0,0),(6.75,5.75),(10.25,8.75),(14.5,12),(16.5,14),(19,16.25),(23.5,19.75),(30,26)],
        'jump': [(0,0),(4,3),(5,4),(10.75,9.75),(11.75,10.75),(16,14),(23,21)],
        'sprint': [(0,0),(5.65,5),(10.25,9),(11.5,10),(18.75,16),(26,23)],
    },
    'B': {
        'forward': [(0,0),(3,2.55),(7.5,6),(12.75,9.5),(19.5,14),(21,16),(25,20)],
        'back': [(0,0),(7,5),(10.25,7.5),(15,10.75),(20,15),(27,22)],
        'crouch': [(0,0),(7.5,5.75),(11.5,8.75),(16.5,12),(19,14),(22,16.25),(27,19.75),(34,26)],
        'jump': [(0,0),(5,3),(6,4),(11.75,9.75),(12.75,10.75),(18,14),(25,21)],
        'sprint': [(0,0),(5.65,5),(11,9),(12.5,10),(20.75,16),(28,23)],
    },
}

# Offset the shaft from the shoulders during wind-up and at the catch.
lag = {
    'forward': [(0,0),(4,.27),(7,.26),(9.5,0),(12,.18),(15,.24),(18,0)],
    'back': [(0,0),(3,.05),(5.5,.35),(7.5,0),(9,0),(12,.32),(16,0)],
    'crouch': [(0,0),(4,.37),(6,.16),(8.75,0),(11,.28),(13,0),(14.6,.1),(16.25,0),(20,.12),(23,0)],
    'sprint': [(0,0),(4,.29),(6,0),(8,.33),(10,0),(13,.08),(16,.13),(19,0)],
}
catch = {'forward':(10,14,17),'back':(8,11,16),'sprint':(14,17,20),
         'crouch':(17,21,24),'jump':(10,11,13)}


def curve(rows, x):
    (a,b),(c,d) = rows[:2]
    (e,f),(g,h) = rows[-2:]
    return sample([(2*a-c,2*b-d), *rows, (2*g-e,2*h-f)],x)[0]


def clocks(level, name, tick, schedule, final):
    if not final or name != 'jump':
        tick += sample(ease.get((level,name),[(0,0),(1,0)]),tick)[0]
    u = curve(schedule,tick)
    power = 1 if level == 'A' else 1.35
    if name == 'jump':
        # Unchanged airborne time. Turn the shaft during the ascent.
        lead = sample([(0,0),(3,0),(5,.30),(7,.21),(8.6,.14),(9.25,0)],u)[0]
        tool = u+power*lead
    else:
        tool = u-power*sample(lag[name],u)[0]
    a,b,c = catch[name]
    load = power*sample([(a,0),(b,.012 if name == 'jump' else .033),(c,0)],u)[0]
    return u,tool,load


def prepare(name, rows):
    if name != 'back':
        return rows
    # Step under the retreating chest and hold that boot while the other recovers.
    body,left,right = rows
    return body, [*left[:4], (12.7,-.04,.44,.15),(14,.05,-.15,0),
                  (15,.05,-.15,0),(16.6,.02,-.48,.13),(18,.01,-.72,0),
                  *left[-3:]], [*right[:4], (11.6,-.28,-.32,.13),
                  (13.6,-.29,-1.22,0),(21,-.29,-1.22,0),right[-1]]

# Short easing arcs at the catches, in screen ticks.
ease = {
 ('B','sprint'): [(5.5,0),(6.5,-.055),(7.5,0)],
 ('A','back'): [(11,0),(12.5,-.045),(13.5,0),(14.5,-.105),(16,0)],
 ('A','crouch'): [(14.5,0),(15.5,-.15),(16.5,0)],
 ('B','crouch'): [(16.5,0),(17.5,-.06),(19,0),(27,0),(28.5,-.12),(30,0)],
 ('B','forward'): [(19.5,0),(20.5,-.06),(22,0)],
 ('B','jump'): [(18,0),(20.5,-.2),(22,0)],
}


def brace(rows):
    body,left,right = rows
    return (body, [*left[:4], (11.8,.21,.56,.08),(13,.14,.12,0),(15,.14,.12,0),
                   (16.6,.08,-.37,.13),(18,.01,-.72,0),*left[-3:]],
            [*right[:4],(11.45,-.24,-.41,.12),(12.7,-.24,-1.23,0),
             (18,-.24,-1.23,0),(19.5,-.35,-1.45,.12),(21,-.44,-1.63,0),
             (22,-.44,-1.63,0),right[-1]])
