"""Compare one shot with a recorded take. See compare.md for units and limits."""
import argparse
from collections import Counter
import json
from math import dist, isfinite, sqrt
import os
from pathlib import Path
from statistics import mean, median
import subprocess

ROOT = Path(__file__).resolve().parents[3]


def ffmpeg(*args, cwd=None):
    return subprocess.check_output([os.getenv("FFMPEG", "ffmpeg"), "-v", "error", "-y",
                                    "-filter_complex_threads", "2", *args], cwd=cwd)


def source(path, start):
    return ["-threads", "2", "-ss", f"{start:.9f}", "-i", path.resolve()]


def clock(fps, speed, crop):
    box = f"crop={crop}:exact=1," if crop else ""
    return f"{box}fps={fps/speed:.9f}:round=up,settb=1/{fps},setpts=N"


def samples(path, start, fps, count, crop, speed=1):
    filters = clock(fps, speed, crop)+",scale=80:80:force_original_aspect_ratio=decrease"
    data = ffmpeg(*source(path, start), "-vf", filters, "-frames:v", str(count),
                  "-c:v", "ppm", "-f", "image2pipe", "-")
    if not data:
        raise ValueError("no pictures at the requested start")
    size = data.split(b"\n", 2)[1]
    w, h = map(int, size.split())
    header = b"P6\n"+size+b"\n255\n"
    step = len(header)+w*h*3
    frames = []
    for i in range(0, len(data), step):
        if not data.startswith(header, i) or i+step > len(data):
            raise ValueError("incomplete frame or changing picture size")
        frames.append(data[i+len(header):i+step])
    return w, h, frames


def energy(frames):
    return [sum(abs(x-y) for x, y in zip(a, b))/len(a)
            for a, b in zip(frames, frames[1:])]


def align(ref, take, offsets, speeds, preferred):
    """Correlate changes, integrating take energy across each retimed interval."""
    total = [0.]
    for value in take:
        total.append(total[-1]+value)

    def integral(t):
        i = int(t)
        return total[i]+(t-i)*take[i] if i < len(take) else total[-1]

    base = mean(ref)
    centered = [v-base for v in ref]
    norm = sum(v*v for v in centered)
    best = None
    for speed in speeds:
        for start in offsets:
            if start < 0 or start+len(ref)*speed > len(take)+1e-8:
                continue
            shifted = [integral(start+i*speed) for i in range(len(ref)+1)]
            values = [b-a for a, b in zip(shifted, shifted[1:])]
            avg = sum(values)/len(values)
            denom = sqrt(norm*sum((v-avg)**2 for v in values))
            corr = sum(x*(y-avg) for x, y in zip(centered, values))/denom if denom > 1e-10 else None
            key = (round(corr, 8) if corr is not None else -2, -abs(speed-1), -abs(start-preferred))
            if best is None or key > best[0]:
                best = key, start, speed, corr
    if best is None:
        raise ValueError("no complete take window fits the search range")
    return best[1:]


def events(changes, fps):
    cuts, peaks = [], []
    threshold = max(1., median(changes)*1.4)
    for i, value in enumerate(changes):
        if value >= 38:
            cuts.append(i+1)
        elif value >= threshold and value == max(changes[max(0, i-2):i+3]):
            peaks.append(i+1)
    return {name: [round(i*20/fps, 3) for i in rows]
            for name, rows in (("cuts", cuts), ("peaks", peaks))}


def timing(left, right):
    error = count = 0
    for kind, times in left.items():
        # Minimum cost in order, allowing missed events on either clock.
        other = right[kind]
        costs = [4*i for i in range(len(other)+1)]
        for tick in times:
            row = [costs[0]+4]
            for i, target in enumerate(other):
                row.append(min(costs[i]+min(4, abs(tick-target)), costs[i+1]+4, row[-1]+4))
            costs = row
        error += costs[-1]
        count += max(len(times), len(other))
    return 100-25*error/count if count else None


def foreground(frame, background, w, h):
    mask = set()
    light = [0, 0, 0]
    for i in range(w*h):
        j = i*3
        delta = [frame[j+k]-background[j+k] for k in range(3)]
        if max(delta) > 40:
            for k in range(3):
                light[k] += max(0, delta[k])
        if sum(map(abs, delta)) > 90:
            mask.add((i % w, i//w))
    # Prefer large connected regions near the fighter. Ignore broad scene changes.
    shape = set()
    weight = 0
    while mask:
        region = [mask.pop()]
        for x, y in region:
            for p in ((x+1, y), (x-1, y), (x, y+1), (x, y-1)):
                if p in mask:
                    mask.remove(p)
                    region.append(p)
        if not 10 <= len(region) <= w*h*.45:
            continue
        x0 = min(x for x, y in region)
        y0 = min(y for x, y in region)
        dx = max(x for x, y in region)+1-x0
        dy = max(y for x, y in region)+1-y0
        rank = len(region)/(1+dist((x0+dx/2, y0+dy/2), (w/2, h/2))**2/100)
        if rank > weight:
            weight = rank
            pixels = set(region)
            scale = 40/max(dx, dy)
            shape = {(u, v) for u in range(round(dx*scale)) for v in range(round(dy*scale))
                     if (x0+int((u+.5)/scale), y0+int((v+.5)/scale)) in pixels}
    return shape, light


def ground(a, b, w, h):
    # Vote with textured patches near both lower corners. Reject ambiguous matches.
    if w < 28 or h < 20:
        return None
    votes = Counter()
    for x in (6, w//4, 3*w//4, w-7):
        for y in range(max(6, h*2//3), h-6, 6):
            patch = [(y+j)*w+x+i for j in range(-2, 3) for i in range(-2, 3)]
            values = [a[i] for i in patch]
            if max(values)-min(values) < 20:
                continue
            matches = sorted((sum(abs(a[i]-b[i+dy*w+dx]) for i in patch), dx, dy)
                             for dx in range(-4, 5) for dy in range(-4, 5))
            error, dx, dy = matches[0]
            if error < 25*15 and error < .85*matches[1][0]:
                votes[dx, dy] += 1
    if votes:
        (dx, dy), count = votes.most_common(1)[0]
        if count >= max(3, sum(votes.values())*.5):
            return dx/w, dy/h
    return None


def measure(w, h, frames):
    background = bytes(int(median(channel)) for channel in zip(*frames))
    masks, lights = zip(*(foreground(f, background, w, h) for f in frames))
    green = [f[1::3] for f in frames]
    steps = [ground(a, b, w, h) for a, b in zip(green, green[1:])]
    return masks, [[round(v/(w*h), 4) for v in row] for row in lights], steps


def score(ref, take, fps):
    events_a, events_b = [events(energy(side[2]), fps) for side in (ref, take)]
    (a, lights, path), (b, other, route) = map(lambda side: measure(*side), (ref, take))
    overlap = [100*len(x & y)/len(x | y) for x, y in zip(a, b) if x or y]
    errors = []
    dx = dy = 0
    for x, y in zip(path, route):
        if x is None or y is None:
            dx = dy = 0
            continue
        dx += x[0]-y[0]
        dy += x[1]-y[1]
        errors.append(dist((dx, dy), (0, 0)))
    colors = [(x, y) for row, pair in zip(lights, other) for x, y in zip(row, pair)]
    union = sum(max(x, y) for x, y in colors)
    enough_ground = len(errors) >= max(3, len(path)/4)
    parts = dict(timing=timing(events_a, events_b),
                 silhouette=mean(overlap) if overlap else None,
                 camera=100*max(0, 1-mean(errors)/.1) if enough_ground else None,
                 effects=100*sum(min(x, y) for x, y in colors)/union if union else None)
    valid = [v for v in parts.values() if v is not None]
    return dict(percent=round(mean(valid), 2) if valid else None, parts=parts,
                explanation={
                    "percent": "Equal mean of available parts only. Null means no evidence. "
                               "Screen proxies cannot certify poses, contacts, effects or 95% fidelity.",
                    "timing": "Ordered matching of like events in shot ticks. Mean error of 4 ticks "
                              "or missing event scores zero. Flashes can look like cuts.",
                    "silhouette": "Mean intersection over union of largest centre-weighted "
                                  "moving regions fitted to a common long side. Includes props "
                                  "and scenery. Still limbs may disappear.",
                    "camera": "Mean cumulative ground drift on jointly tracked runs. "
                              "Need 3 steps and 25% coverage. 10% drift scores zero. "
                              "Parallax and actors can fool it.",
                    "effects": "Sum of shared over union positive RGB changes from median "
                               "background across frames. Lighting and movement count too."},
                frames=len(a), silhouette_frames=len(overlap), tracked_steps=len(errors),
                mean_ground_drift=mean(errors) if errors else None,
                reference=dict(ticks=events_a, rgb=lights, ground=path),
                take=dict(ticks=events_b, rgb=other, ground=route))


def stamp(frame):
    minutes, ms = divmod(frame*40, 60000)
    return f"{minutes//60:02}:{minutes%60:02}:{ms//1000:02},{ms%1000:03}"


def render(args, out, start, speed, count):
    fps = args.fps
    inputs, filters = [], []
    for i, (path, time, rate, crop) in enumerate((
            (args.reference, args.start, 1, args.ref_crop),
            (args.take, start, speed, args.take_crop))):
        inputs.extend(source(path, time))
        filters.append(f"[{i}:v]{clock(fps, rate, crop)},"
                       "scale=640:656:force_original_aspect_ratio=decrease,"
                       f"setsar=1,pad=640:720:(ow-iw)/2:(656-ih)/2:0x101723[v{i}]")
    # Give subtitles a centisecond-exact clock, then restore the actual sample rate.
    labels = out/"clock.srt"
    labels.write_text("".join(
        f"{i+1}\n{stamp(i)} --> {stamp(i+1)}\n"
        f"REFERENCE   {args.start+i/fps:07.3f} s              "
        f"+{20*i/fps:06.2f} ticks              TAKE   {start+i*speed/fps:07.3f} s\n\n"
        for i in range(count)))
    filters.append("[v0][v1]hstack=shortest=1,settb=1/25,setpts=N,"
                   "subtitles=clock.srt:force_style='FontName=DejaVu Sans Mono,Fontsize=10,"
                   f"Bold=1,Alignment=2,MarginV=6',settb=1/{fps},setpts=N")
    movie = out/"comparison.mp4"
    # Bound the bitrate over the whole shot, including one second of buffer.
    bitrate = min(8000, int(204000/(1+count/fps)))
    if bitrate < 1:
        raise ValueError("split the shot into shorter spans")
    ffmpeg(*inputs, "-filter_complex", ";".join(filters), "-frames:v", str(count),
           "-r", str(fps), "-threads", "3", "-preset", "veryfast", "-crf", "16", "-pix_fmt", "yuv420p",
           "-maxrate", f"{bitrate}k", "-bufsize", f"{bitrate}k", movie, cwd=out)
    labels.unlink()
    quarter = out/"quarter.mp4"
    ffmpeg("-i", movie, "-c", "copy", "-bsf:v",
           "setts=pts=4*PTS:dts=4*DTS:duration=4*DURATION", quarter)
    if max(movie.stat().st_size, quarter.stat().st_size) >= 28_000_000:
        raise ValueError("split the shot into shorter spans to stay under 28 MB")
    ffmpeg("-i", movie, "-vf", "select=not(mod(n\\,2)),scale=640:360,tile=2x4",
           "-fps_mode", "passthrough", "-q:v", "2", out/"sheet-%03d.jpg")


def crop_box(value):
    try:
        w, h, x, y = map(int, value.split(":"))
    except ValueError:
        raise argparse.ArgumentTypeError("use width:height:x:y") from None
    if min(w, h) < 1 or min(x, y) < 0:
        raise argparse.ArgumentTypeError("invalid crop size or origin")
    return f"{w}:{h}:{x}:{y}"


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("reference", type=Path)
    parser.add_argument("start", type=float)
    parser.add_argument("end", type=float)
    parser.add_argument("take", type=Path)
    parser.add_argument("shot", help="new directory name under build/review")
    parser.add_argument("--ref-crop", type=crop_box)
    parser.add_argument("--take-crop", type=crop_box)
    parser.add_argument("--fps", type=int, default=30)
    parser.add_argument("--at", type=float, default=0, help="expected take start in seconds")
    parser.add_argument("--search", type=float, default=2, help="seconds either side of --at")
    parser.add_argument("--speed", type=float, help="fixed take seconds per reference second")
    args = parser.parse_args()
    if Path(args.shot).name != args.shot or args.shot in ("", ".", ".."):
        parser.error("choose a single directory name")
    speeds = [args.speed] if args.speed is not None else [i/100 for i in range(80, 121)]
    if (not all(map(isfinite, [args.start, args.end, args.at, args.search, *speeds]))
            or min(args.at, args.search, args.start) < 0 or min(speeds) <= 0 or args.fps < 1):
        parser.error("need nonnegative times, positive speeds and frame rate")
    fps = args.fps
    count = round((args.end-args.start)*fps)
    if count < 3:
        parser.error("need at least three samples")
    out = ROOT/"build/review"/args.shot
    if out.exists():
        parser.error("choose a fresh shot name")
    first = max(0, args.at-args.search)
    preferred = round((args.at-first)*fps)
    last = round((args.at+args.search-first)*fps)
    ref = samples(args.reference, args.start, fps, count, args.ref_crop)
    if len(ref[2]) != count:
        parser.error("reference ends before requested range")
    window = samples(args.take, first, fps, last+round(count*max(speeds))+2, args.take_crop)
    offset, speed, corr = align(energy(ref[2]), energy(window[2]), range(last+1), speeds, preferred)
    start = first+offset/fps
    take = samples(args.take, start, fps, count, args.take_crop, speed)
    if len(take[2]) != count:
        parser.error("take ends before aligned shot")
    report = score(ref, take, fps)
    report.update(reference_start=args.start, take_start=start, take_speed=speed,
                  energy_correlation=corr, fps=fps, reference_crop=args.ref_crop,
                  take_crop=args.take_crop)
    out.mkdir(parents=True)
    render(args, out, start, speed, count)
    (out/"score.json").write_text(json.dumps(report, indent=2)+"\n")
    print(out, f"take {start:.3f}s at {speed:g}x", report["percent"], report["parts"])


if __name__ == "__main__":
    main()
