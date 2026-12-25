// The 3D view of a page. Draws with WebGL alone; model.js knows how a creature stands.
import { Creature } from './model.js';
import { forge } from './weapon.js';

const calm = matchMedia('(prefers-reduced-motion: reduce)');
const LIGHT = [1, 1, 1], NIGHT = [0.3, 0.33, 0.48];

const CREATURE = [`
  attribute vec3 position; attribute vec3 normal; attribute vec2 uv;
  uniform mat4 view; uniform mat4 model; varying vec2 at; varying vec3 n;
  void main(){ at = uv; n = mat3(model) * normal; gl_Position = view * model * vec4(position, 1.0); }`, `
  precision highp float;
  uniform sampler2D map; uniform sampler2D glow; uniform float glows; uniform vec3 light; varying vec2 at; varying vec3 n;
  void main(){
    vec4 c = texture2D(map, at), g = texture2D(glow, at) * glows;
    if (max(c.a, g.a) < 0.1) discard;
    vec3 m = normalize(n);
    float a = max(0.0, dot(m, normalize(vec3(0.35, 1.0, -0.7)))), b = max(0.0, dot(m, normalize(vec3(-0.35, 1.0, 0.7))));
    gl_FragColor = vec4(mix(c.rgb * min(1.0, 0.45 + 0.6 * (a + b)) * light, g.rgb, step(0.1, g.a)), 1.0); }`];
// One square of the ground is one block.
const GROUND = [`
  attribute vec3 position; uniform mat4 view; uniform float reach; varying vec2 p;
  void main(){ p = position.xz * reach; gl_Position = view * vec4(p.x, -0.03, p.y, 1.0); }`, `
  precision highp float;
  uniform float reach, shade; varying vec2 p;
  void main(){
    float d = length(p), odd = mod(floor(p.x) + floor(p.y), 2.0), dark = 0.55 * (1.0 - smoothstep(0.0, shade, d));
    float a = 1.0 - smoothstep(reach * 0.35, reach, d);
    gl_FragColor = vec4(vec3(0.0), a * (0.2 + 0.1 * odd) + dark * (1.0 - a * 0.3)); }`];
const PERSON = [`
  attribute vec3 position; attribute vec3 normal; uniform mat4 view; uniform vec3 place; varying vec3 n;
  void main(){ n = normal; gl_Position = view * vec4(position + place, 1.0); }`, `
  precision highp float;
  uniform vec3 light; varying vec3 n;
  void main(){ gl_FragColor = vec4(vec3(0.93, 0.89, 0.86) * (0.6 + 0.4 * max(0.0, n.y) + 0.15 * abs(n.z)) * light, 1.0); }`];

function program(gl, [vertex, fragment], attributes) {
  const p = gl.createProgram();
  for (const [kind, source] of [[gl.VERTEX_SHADER, vertex], [gl.FRAGMENT_SHADER, fragment]]) {
    const s = gl.createShader(kind);
    gl.shaderSource(s, source);
    gl.compileShader(s);
    gl.attachShader(p, s);
  }
  attributes.forEach((name, i) => gl.bindAttribLocation(p, i, name));
  gl.linkProgram(p);
  if (!gl.getProgramParameter(p, gl.LINK_STATUS)) throw new Error(gl.getProgramInfoLog(p));
  const at = {};
  for (let i = 0; i < gl.getProgramParameter(p, gl.ACTIVE_UNIFORMS); i++) {
    const { name } = gl.getActiveUniform(p, i);
    at[name] = gl.getUniformLocation(p, name);
  }
  return { p, at };
}
function buffer(gl, data) {
  const b = gl.createBuffer();
  gl.bindBuffer(gl.ARRAY_BUFFER, b);
  gl.bufferData(gl.ARRAY_BUFFER, data, gl.STATIC_DRAW);
  return b;
}

/** Position and normal of the grey figure's boxes, 1.8 blocks tall. */
function figure() {
  const out = [], k = 1.8 / 32;
  const sides = [[0, 1, 2], [1, 2, 0], [2, 0, 1]];
  for (const [w, h, d, x, y] of [[8, 8, 8, 0, 28], [8, 12, 4, 0, 18], [4, 12, 4, 6, 18], [4, 12, 4, -6, 18], [3.9, 12, 4, 2, 6], [3.9, 12, 4, -2, 6]]) {
    const size = [w / 2, h / 2, d / 2], middle = [x, y, 0];
    for (const [a, b, c] of sides) {
      for (const way of [-1, 1]) {
        for (const [i, j] of [[-1, -1], [1, -1], [1, 1], [-1, -1], [1, 1], [-1, 1]]) {
          const p = [0, 0, 0], n = [0, 0, 0];
          n[a] = way;
          p[a] = middle[a] + way * size[a];
          p[b] = middle[b] + i * size[b];
          p[c] = middle[c] + j * size[c];
          out.push(p[0] * k, p[1] * k, p[2] * k, ...n);
        }
      }
    }
  }
  return new Float32Array(out);
}

const files = new Map();
/** The files of one creature, read once. A weapon has only its layers, which are put together here. */
function load({ file, glow, choice }) {
  if (!files.has(file)) {
    const picture = async src => { const i = new Image(); i.src = src; await i.decode(); return i; };
    const all = Promise.all([
      fetch(`${file}.json`).then(r => { if (!r.ok) throw new Error(`${file}.json: ${r.status}`); return r.json(); }),
      choice ? null : picture(`${file}.png`), glow ? picture(`${file}_glow.png`) : null,
    ]);
    all.catch(() => files.delete(file));
    files.set(file, all);
  }
  return files.get(file);
}

const label = name => {
  const change = /^change_(\d)_(\d)$/.exec(name);
  if (change) return `Change to form ${+change[2] + 1}`;
  const text = name.replace(/^pose_/, '').replaceAll('_', ' ');
  return text[0].toUpperCase() + text.slice(1);
};
const option = (value, text) => { const o = document.createElement('option'); o.value = value; o.textContent = text; return o; };

/**
 * Makes a stage of the page work.
 * @returns {{play: function(number, string)}}
 */
export function view(stage) {
  const canvas = stage.querySelector('canvas'), status = stage.querySelector('.status'), controls = stage.nextElementSibling;
  const { models, under } = JSON.parse(stage.querySelector('script').textContent);
  // A weapon has no animations, but parts to choose from.
  const box = name => controls.querySelector(`[data-set="${name}"]`);
  const press = (name, does) => { const b = stage.querySelector(`[data-do="${name}"]`) || controls.querySelector(`[data-do="${name}"]`); if (b) b.onclick = does; };
  const choices = [...controls.querySelectorAll('[data-choice]')];
  const gl = canvas.getContext('webgl', { antialias: true });
  if (!gl) {
    status.textContent = 'This browser can’t show 3D here.';
    controls.hidden = true;
    stage.querySelector('.zoom').hidden = true;
    return { play() {} };
  }
  const programs = {
    creature: program(gl, CREATURE, ['position', 'normal', 'uv']), ground: program(gl, GROUND, ['position']), person: program(gl, PERSON, ['position', 'normal']),
  };
  const square = buffer(gl, new Float32Array([-1, 0, -1, 1, 0, -1, 1, 0, 1, -1, 0, -1, 1, 0, 1, -1, 0, 1]));
  const grey = figure(), person = { shape: buffer(gl, grey), corners: grey.length / 6, place: [0, 0, 0] };
  const model = new Float32Array(16);
  model[15] = 1;

  let current = null, extra = null, index = 0, asked = 0, animation = 'idle', time = 0, playing = !calm.matches;
  let yaw = 0.45, pitch = 0.12, distance = 10, fit = 10, reach = 8, shade = 1, target = [0, 1, 0], dirty = true, lost = false;

  function texture(image) {
    const t = gl.createTexture();
    gl.bindTexture(gl.TEXTURE_2D, t);
    gl.pixelStorei(gl.UNPACK_PREMULTIPLY_ALPHA_WEBGL, false);
    gl.pixelStorei(gl.UNPACK_COLORSPACE_CONVERSION_WEBGL, gl.NONE);
    gl.texImage2D(gl.TEXTURE_2D, 0, gl.RGBA, gl.RGBA, gl.UNSIGNED_BYTE, image);
    for (const [k, v] of [[gl.TEXTURE_MIN_FILTER, gl.NEAREST], [gl.TEXTURE_MAG_FILTER, gl.NEAREST], [gl.TEXTURE_WRAP_S, gl.CLAMP_TO_EDGE], [gl.TEXTURE_WRAP_T, gl.CLAMP_TO_EDGE]]) gl.texParameteri(gl.TEXTURE_2D, k, v);
    return t;
  }
  function make([data, map, glow], look) {
    const c = new Creature(data, look);
    c.buffers = c.shapes.map(s => (s.length ? buffer(gl, s) : null));
    c.map = texture(map);
    c.glow = glow && texture(glow);
    return c;
  }
  function drop(c) {
    if (!c) return;
    c.buffers.forEach(b => b && gl.deleteBuffer(b));
    gl.deleteTexture(c.map);
    if (c.glow) gl.deleteTexture(c.glow);
  }

  function frame(keep) {
    const [lo, hi] = current.box(), size = [0, 1, 2].map(i => hi[i] - lo[i]), side = Math.max(size[0], size[2]);
    // What reaches below the ground is not worth making the rest smaller for.
    const low = Math.max(lo[1], -1), high = Math.max(hi[1], box('person').checked ? 1.8 : 0), half = Math.tan(Math.PI / 12), aspect = stage.clientWidth / stage.clientHeight;
    target = [((lo[0] + hi[0]) / 2) * 0.6, low + (high - low) * 0.52, ((lo[2] + hi[2]) / 2) * 0.6];
    const wide = Math.max(Math.hypot(size[0], size[2]) * 0.92, box('person').checked ? size[0] + 2.9 : 0);
    fit = Math.max(((high - low) * 1.32) / 2 / half, (wide * 1.1) / 2 / half / aspect) + side / 3;
    if (!keep) { distance = fit; yaw = 0.45; pitch = 0.12; }
    reach = Math.max(8, side * 2.5);
    shade = Math.max(0.8, side * 0.42);
    person.place = [hi[0] + 0.9 + size[0] * 0.03, 0, Math.min(0, -size[2] * 0.1)];
    dirty = true;
  }

  /** Fits it into the stage again and stays as near as before. */
  function resize() {
    const share = distance / fit;
    frame(true);
    distance = fit * share;
  }

  /** What is chosen now; a named weapon is a recipe of its own. */
  function chosen({ choice, named = {} }) {
    const now = { ...choice };
    for (const c of choices) if (c.value) now[c.dataset.choice] = c.dataset.choice === 'tier' ? +c.value : c.value;
    const recipe = named[now.named];
    for (const c of choices) if (c.dataset.choice !== 'named') {
      c.disabled = !!recipe;
      if (recipe) c.value = recipe[c.dataset.choice];
    }
    return recipe ? { ...recipe, named: now.named } : now;
  }
  function build(m, files) {
    if (!m.choice) return make(files, m.look);
    const { model, look, picture } = forge(files[0], chosen(m));
    return make([model, new ImageData(picture.colors, picture.size), null], look);
  }

  async function show(next, wanted = 'idle', keep = false) {
    const mine = ++asked, m = models[next];
    index = next;
    if (box('model')) box('model').value = next;
    status.textContent = 'Loading …';
    try {
      const [own, pool] = await Promise.all([load(m), under && next === 0 ? load(under) : null]);
      if (mine !== asked || lost) return;
      drop(current);
      drop(extra);
      current = build(m, own);
      extra = pool && make(pool, under.look);
      if (!m.choice) {
        const names = current.names(), stages = m.forms || [];
        box('animation').replaceChildren(...names.map(n => option(n, label(n))));
        box('stage').replaceChildren(...stages.map((n, i) => option(i, n)));
        box('stage').parentElement.hidden = !stages.length;
        animation = names.includes(wanted) ? wanted : names[0];
        box('animation').value = animation;
      }
      time = 0;
      current.pose('idle', 0);
      if (keep) resize(); else frame(false);
      status.textContent = '';
      stage.classList.add('ready');
    } catch (e) {
      console.error(e);
      if (mine === asked) status.textContent = 'The model could not be loaded. Reload the page to try again.';
    }
  }

  const setPlaying = on => { playing = on; const b = controls.querySelector('[data-do="play"]'); if (b) b.textContent = on ? 'Pause' : 'Play'; };
  const begin = name => { animation = name; time = 0; setPlaying(true); dirty = true; };
  setPlaying(playing);
  press('play', () => {
    const a = current && current.animation(animation);
    if (!playing && a && a.m !== 1 && time >= a.l) time = 0;
    setPlaying(!playing);
  });
  if (box('animation')) box('animation').onchange = e => begin(e.target.value);
  if (box('stage')) box('stage').onchange = e => { if (current) { current.stage = +e.target.value; time = 0; dirty = true; } };
  choices.forEach(c => { c.onchange = () => show(index, undefined, !!current); });
  if (box('model')) box('model').onchange = e => show(+e.target.value);
  box('night').onchange = e => { stage.classList.toggle('night', e.target.checked); dirty = true; };
  box('turn').onchange = () => { dirty = true; };
  box('person').onchange = () => { if (current) resize(); };
  const zoom = f => { distance = Math.max(fit * 0.12, Math.min(fit * 3, distance * f)); dirty = true; };
  press('closer', () => zoom(0.8));
  press('farther', () => zoom(1.25));
  press('reset', () => { if (current) frame(false); });
  const swing = (x, y) => { yaw -= x; pitch = Math.max(-0.35, Math.min(1.45, pitch + y)); dirty = true; };

  const fingers = new Map();
  const spread = () => { const [a, b] = [...fingers.values()]; return Math.hypot(a[0] - b[0], a[1] - b[1]); };
  canvas.onpointerdown = e => { fingers.set(e.pointerId, [e.clientX, e.clientY]); canvas.setPointerCapture(e.pointerId); };
  canvas.onpointermove = e => {
    const was = fingers.get(e.pointerId);
    if (!was) return;
    const before = fingers.size === 2 ? spread() : 0;
    fingers.set(e.pointerId, [e.clientX, e.clientY]);
    if (before) zoom(before / Math.max(1, spread()));
    else swing((e.clientX - was[0]) * 0.008, (e.clientY - was[1]) * 0.006);
  };
  canvas.onpointerup = canvas.onpointercancel = e => fingers.delete(e.pointerId);
  // A plain wheel scrolls the page; over a creature that was clicked it zooms.
  canvas.addEventListener('wheel', e => {
    if (document.activeElement !== canvas && !e.ctrlKey) return;
    e.preventDefault();
    zoom(Math.exp(e.deltaY * 0.0012));
  }, { passive: false });
  canvas.onkeydown = e => {
    const by = { ArrowLeft: [-0.15, 0], ArrowRight: [0.15, 0], ArrowUp: [0, 0.1], ArrowDown: [0, -0.1] }[e.key];
    if (by) swing(...by);
    else if (e.key === '+') zoom(0.85);
    else if (e.key === '-') zoom(1.18);
    else return;
    e.preventDefault();
  };
  canvas.addEventListener('webglcontextlost', () => {
    lost = true;
    stage.classList.remove('ready');
    status.textContent = 'The 3D view stopped. Reload the page to see it again.';
  });

  let visible = true, last = performance.now();
  new IntersectionObserver(e => { visible = e[0].isIntersecting; dirty = true; }).observe(stage);
  new ResizeObserver(() => {
    const fine = Math.min(devicePixelRatio, 2);
    canvas.width = Math.round(stage.clientWidth * fine);
    canvas.height = Math.round(stage.clientHeight * fine);
    // A new size empties the canvas, and this comes too late for the next frame to fill it in time.
    if (current && !lost) { resize(); render(performance.now()); }
  }).observe(stage);

  /** Where the camera stands and what it sees, as columns. */
  function camera() {
    const flat = Math.cos(pitch) * distance, near = distance / 100, far = distance * 10 + 100;
    const eye = [target[0] + Math.sin(yaw) * flat, target[1] + Math.sin(pitch) * distance, target[2] - Math.cos(yaw) * flat];
    const back = eye.map((v, i) => (v - target[i]) / distance);
    const r = Math.hypot(back[0], back[2]), right = [back[2] / r, 0, -back[0] / r];
    const up = [back[1] * right[2], back[2] * right[0] - back[0] * right[2], -back[1] * right[0]];
    const f = 1 / Math.tan(Math.PI / 12), g = f / (canvas.width / canvas.height), a = (far + near) / (near - far), b = (2 * far * near) / (near - far);
    const move = v => -(v[0] * eye[0] + v[1] * eye[1] + v[2] * eye[2]), z = move(back);
    return new Float32Array([
      right[0] * g, up[0] * f, back[0] * a, -back[0], right[1] * g, up[1] * f, back[1] * a, -back[1],
      right[2] * g, up[2] * f, back[2] * a, -back[2], move(right) * g, move(up) * f, z * a + b, -z,
    ]);
  }
  /** Tells the shader where the numbers of a corner are. */
  function corners(shape, sizes) {
    gl.bindBuffer(gl.ARRAY_BUFFER, shape);
    let at = 0;
    const step = sizes.reduce((a, b) => a + b) * 4;
    sizes.forEach((n, i) => { gl.enableVertexAttribArray(i); gl.vertexAttribPointer(i, n, gl.FLOAT, false, step, at); at += n * 4; });
    for (let i = sizes.length; i < 3; i++) gl.disableVertexAttribArray(i);
  }
  function creature(c, sees, light) {
    const { p, at } = programs.creature;
    gl.useProgram(p);
    gl.uniformMatrix4fv(at.view, false, sees);
    gl.uniform3fv(at.light, light);
    gl.uniform1i(at.map, 0);
    gl.uniform1i(at.glow, 1);
    gl.uniform1f(at.glows, c.glow ? 1 : 0);
    gl.activeTexture(gl.TEXTURE1);
    gl.bindTexture(gl.TEXTURE_2D, c.glow || c.map);
    gl.activeTexture(gl.TEXTURE0);
    gl.bindTexture(gl.TEXTURE_2D, c.map);
    c.buffers.forEach((b, i) => {
      if (!b || !c.visible[i]) return;
      const m = c.matrices[i];
      for (let r = 0; r < 3; r++) for (let k = 0; k < 4; k++) model[k * 4 + r] = m[r * 4 + k];
      gl.uniformMatrix4fv(at.model, false, model);
      corners(b, [3, 3, 2]);
      gl.drawArrays(gl.TRIANGLES, 0, c.shapes[i].length / 8);
    });
  }

  function draw(now) {
    if (lost) return;
    requestAnimationFrame(draw);
    const passed = Math.min(0.1, (now - last) / 1000);
    last = now;
    if (!visible || !current) return;
    const a = current.animation(animation);
    if (playing && a) {
      time += passed * +box('speed').value;
      if (a.m === 1) time %= a.l || 1;
      // A single one starts again after a moment, so that it can be watched.
      else if (time > a.l + 1) time = 0;
      dirty = true;
    }
    if (box('turn').checked) { yaw += passed * 0.35; dirty = true; }
    if (dirty) render(now);
  }

  function render(now) {
    dirty = false;
    current.pose(animation, time);
    if (extra) extra.pose('idle', playing ? now / 1000 : 0);
    const sees = camera(), light = box('night').checked ? NIGHT : LIGHT;
    gl.viewport(0, 0, canvas.width, canvas.height);
    gl.clearColor(0, 0, 0, 0);
    gl.clear(gl.COLOR_BUFFER_BIT | gl.DEPTH_BUFFER_BIT);
    gl.enable(gl.DEPTH_TEST);
    gl.disable(gl.BLEND);
    creature(current, sees, light);
    if (extra) creature(extra, sees, light);
    if (box('person').checked) {
      const { p, at } = programs.person;
      gl.useProgram(p);
      gl.uniformMatrix4fv(at.view, false, sees);
      gl.uniform3fv(at.light, light);
      gl.uniform3fv(at.place, person.place);
      corners(person.shape, [3, 3]);
      gl.drawArrays(gl.TRIANGLES, 0, person.corners);
    }
    const { p, at } = programs.ground;
    gl.useProgram(p);
    gl.enable(gl.BLEND);
    gl.blendFunc(gl.ONE, gl.ONE_MINUS_SRC_ALPHA);
    gl.depthMask(false);
    gl.uniformMatrix4fv(at.view, false, sees);
    gl.uniform1f(at.reach, reach);
    gl.uniform1f(at.shade, shade);
    corners(square, [3]);
    gl.drawArrays(gl.TRIANGLES, 0, 6);
    gl.depthMask(true);
  }
  show(0);
  requestAnimationFrame(draw);

  return {
    /** Shows one part of a weapon, or a named one, and leaves the other choices. */
    choose(name, value) {
      for (const c of choices) {
        if (c.dataset.choice === name) c.value = value;
        else if (c.dataset.choice === 'named') c.value = '';
      }
      show(index, undefined, !!current);
    },
    async play(which, name) {
      if (which !== index || !current) await show(which, name);
      if (!current) return;
      // One that belongs to a surprise isn't in the list before.
      if (![...box('animation').options].some(o => o.value === name)) box('animation').append(option(name, label(name)));
      box('animation').value = name;
      begin(name);
    },
  };
}
