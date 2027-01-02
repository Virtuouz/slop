"""Fit the moving chain to the hands and load the outside shoulder on the run."""

def ease(x):
    x=max(0,min(1,x))
    return x*x*(3-2*x)

def seat(tr):
    # The shank runs along local Z. Put the outer iron a small clearance above
    # the plane until it passes the outside boot on the brake.
    for row in tr['iron']:
        t,x,y,z,i,j,k,w=row
        if t>42:break
        h=y+2.34*2*(j*k-i*w)
        row[2]+=(.075-h)*ease(t/5)*ease((42-t)/6)
