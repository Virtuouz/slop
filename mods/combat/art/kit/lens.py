"""Room coordinates are left, up, forward. Image coordinates start at top left."""
from math import atan2, cos, degrees, radians, sin, sqrt, tan


def dot(a, b):
    return sum(x*y for x, y in zip(a, b))


def cross(a, b):
    x, y, z = a
    i, j, k = b
    return [y*k-z*j, z*i-x*k, x*j-y*i]


def add(a, b, scale=1):
    return [x+scale*y for x, y in zip(a, b)]


def unit(v):
    length = sqrt(dot(v, v))
    if length < 1e-10:
        raise ValueError("degenerate direction")
    return [x/length for x in v]


def basis(key, height):
    eye, target, fov, roll = key
    if not 0 < fov < 180:
        raise ValueError("vertical field of view must be between 0 and 180")
    forward = unit(add(target, eye, -1))
    axis = [0, 1, 0] if abs(forward[1]) < 1 else [0, 0, 1]
    right = unit(cross(forward, axis))
    up = cross(right, forward)
    t = radians(roll)
    right = [cos(t)*r+sin(t)*u for r, u in zip(right, up)]
    return dict(eye=eye, right=right, up=cross(right, forward), forward=forward,
                focal=height/2/tan(radians(fov/2)))


def project(camera, size, point):
    delta = add(point, camera["eye"], -1)
    depth = dot(delta, camera["forward"])
    if depth <= .08:
        return None
    scale = camera["focal"]/depth
    return [size[0]/2+scale*dot(delta, camera["right"]),
            size[1]/2-scale*dot(delta, camera["up"])]


def room(camera, size, point, depth):
    """Use optical depth, not distance along the ray."""
    p = add(camera["eye"], camera["forward"], depth)
    p = add(p, camera["right"], depth*(point[0]-size[0]/2)/camera["focal"])
    return add(p, camera["up"], depth*(size[1]/2-point[1])/camera["focal"])


def least_squares(rows):
    # Small augmented normal equations with partial pivoting.
    n = len(rows[0])-1
    cols = list(zip(*rows))
    matrix = [[dot(a, b) for b in cols] for a in cols[:n]]
    for i in range(n):
        k = max(range(i, n), key=lambda j: abs(matrix[j][i]))
        matrix[i], matrix[k] = matrix[k], matrix[i]
        pivot = matrix[i][i]
        if abs(pivot) < 1e-10:
            raise ValueError("spread the floor points across both axes")
        matrix[i] = [x/pivot for x in matrix[i]]
        for j in range(n):
            if i != j:
                matrix[j] = add(matrix[j], matrix[i], -matrix[j][i])
    return [r[-1] for r in matrix]


def fit(points, size, fov=None):
    """Decompose a centered floor homography, assuming square pixels."""
    if len(points) < 4:
        raise ValueError("need four or more [x,z,u,v] floor marks")
    w, h = size
    rows = []
    # Center on a visible patch even if the room origin is behind the lens.
    cx, cz = [sum(col)/len(points) for col in list(zip(*points))[:2]]
    for x, z, u, v in points:
        x, z, u, v = x-cx, z-cz, (u-w/2)/h, (.5-v/h)
        rows.append([x, z, 1, 0, 0, 0, -u*x, -u*z, u])
        rows.append([0, 0, 0, x, z, 1, -v*x, -v*z, v])
    a, b, c, d, e, f, g, k = least_squares(rows)
    if fov is None:
        # Equal lengths and perpendicular world axes give two equations for focal².
        m = [2*g*k, g*g-k*k]
        b2 = [-2*(a*b+d*e), b*b+e*e-a*a-d*d]
        if dot(m, m) < 1e-14 or dot(m, b2) <= 0:
            raise ValueError("ambiguous lens, supply fov")
        fov = degrees(2*atan2(.5, sqrt(dot(m, b2)/dot(m, m))))
    focal = .5/tan(radians(fov/2))
    x, z = [a, d, g*focal], [b, e, k*focal]
    scale = 2/(sqrt(dot(x, x))+sqrt(dot(z, z)))
    x = unit(x)
    y = unit(cross(x, z))
    z = cross(y, x)
    axes = [x, y, z]
    eye = add([cx, 0, cz], [dot(p, [c, f, focal]) for p in axes], -scale)
    if eye[1] <= 0:
        raise ValueError("camera below floor, check X grows to actor's left")
    right, up, forward = zip(*axes)
    target = add(eye, forward)
    level = basis([eye, target, fov, 0], h)
    roll = degrees(atan2(dot(right, level["up"]), dot(right, level["right"])))
    return [eye, target, fov, roll]


def interpolate(keys, frame):
    lo = max((n for n in keys if n <= frame), default=min(keys))
    hi = min((n for n in keys if n >= frame), default=max(keys))
    if lo == hi:
        return keys[lo]
    t = (frame-lo)/(hi-lo)

    def mix(a, b):
        if isinstance(a, list):
            return [mix(x, y) for x, y in zip(a, b)]
        return a+t*(b-a)

    return mix(keys[lo], keys[hi])
