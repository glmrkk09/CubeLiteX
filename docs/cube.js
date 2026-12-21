/*
 * Tiny NxN cube simulator + net drawing for the share page (2x2, 3x3, 4x4).
 * Stickers are points on the cube surface; a move rotates every sticker inside the turned layers.
 * Faces: 0 U, 1 R, 2 F, 3 D, 4 L, 5 B.  Net layout:   U / L F R B / D
 */
(function (root) {
  "use strict";
  var FACES = "URFDLB";
  var AX = [1, 0, 2, 1, 0, 2];            // axis index per face (x=0,y=1,z=2)
  var SG = [1, 1, 1, -1, -1, -1];         // outward sign per face
  var COL = ["#f4f6fa", "#e03a3a", "#22b866", "#ffd500", "#ff8a1f", "#3b74ff"]; // U R F D L B

  function normal(f) { var n = [0, 0, 0]; n[AX[f]] = SG[f]; return n; }

  function solved(N) {
    var out = [], m = N - 1, c, a, b;
    for (var f = 0; f < 6; f++) {
      for (a = -m; a <= m; a += 2) for (b = -m; b <= m; b += 2) {
        var p = [0, 0, 0], ax = AX[f], o = [0, 1, 2].filter(function (i) { return i !== ax; });
        p[ax] = SG[f] * m; p[o[0]] = a; p[o[1]] = b;
        out.push({ p: p, n: normal(f), c: f });
      }
    }
    return out;
  }

  function rot(v, axis, phi) {            // rotate vector v about +axis by phi (multiples of 90deg)
    var c = Math.round(Math.cos(phi)), s = Math.round(Math.sin(phi)), x = v[0], y = v[1], z = v[2];
    if (axis === 0) return [x, y * c - z * s, y * s + z * c];
    if (axis === 1) return [x * c + z * s, y, -x * s + z * c];
    return [x * c - y * s, x * s + y * c, z];
  }

  /** "R", "U'", "Rw2", "3Rw", "r" ... -> {face, lo, hi, k} or null */
  function parseMove(t) {
    var m = /^(\d?)([URFDLBurfdlb])(w?)(2'?|')?$/.exec(t);
    if (!m) return null;
    var wide = m[3] === "w" || m[2] === m[2].toLowerCase();
    var face = FACES.indexOf(m[2].toUpperCase()), d = m[1] ? parseInt(m[1], 10) : 0, lo = 1, hi = 1;
    if (wide) hi = d || 2; else if (d) { lo = d; hi = d; }
    var k = !m[4] ? 1 : m[4][0] === "2" ? 2 : 3;
    return { face: face, lo: lo, hi: hi, k: k };
  }

  function apply(state, N, scramble) {
    var toks = String(scramble || "").trim().split(/\s+/).filter(Boolean), m = N - 1;
    for (var i = 0; i < toks.length; i++) {
      var mv = parseMove(toks[i]); if (!mv) continue;
      var ax = AX[mv.face], s = SG[mv.face], phi = -s * mv.k * Math.PI / 2;
      for (var j = 0; j < state.length; j++) {
        var st = state[j], layer = (m - s * st.p[ax]) / 2 + 1;
        if (layer >= mv.lo && layer <= mv.hi) { st.p = rot(st.p, ax, phi); st.n = rot(st.n, ax, phi); }
      }
    }
    return state;
  }

  function faceOf(n) { for (var f = 0; f < 6; f++) { var v = normal(f); if (v[0] === n[0] && v[1] === n[1] && v[2] === n[2]) return f; } return -1; }

  /** state -> faces[6][N*N] of colour indices, each face read as seen from outside. */
  function toFaces(state, N) {
    var m = N - 1, faces = [], f;
    for (f = 0; f < 6; f++) faces.push(new Array(N * N));
    state.forEach(function (st) {
      var f = faceOf(st.n), p = st.p, r, c;
      if (f === 0) { c = p[0]; r = p[2]; }
      else if (f === 2) { c = p[0]; r = -p[1]; }
      else if (f === 1) { c = -p[2]; r = -p[1]; }
      else if (f === 5) { c = -p[0]; r = -p[1]; }
      else if (f === 4) { c = p[2]; r = -p[1]; }
      else { c = p[0]; r = -p[2]; }
      faces[f][((r + m) / 2) * N + (c + m) / 2] = st.c;
    });
    return faces;
  }

  function sizeFor(event) { return event === "2x2" ? 2 : event === "4x4" ? 4 : (event === "3x3" || event === "cross") ? 3 : 0; }

  function scrambled(event, scramble) {
    var N = sizeFor(event); if (!N) return null;
    return { N: N, faces: toFaces(apply(solved(N), N, scramble), N) };
  }

  /** Draw the net as SVG into `el`. */
  function render(el, cube) {
    var N = cube.N, cell = 20, gap = 6, ns = "http://www.w3.org/2000/svg", fw = N * cell;
    var W = 4 * fw + 3 * gap, H = 3 * fw + 2 * gap;
    var svg = document.createElementNS(ns, "svg");
    svg.setAttribute("viewBox", "0 0 " + W + " " + H); svg.setAttribute("role", "img"); svg.setAttribute("aria-label", "Scrambled cube");
    var pos = { 0: [1, 0], 4: [0, 1], 2: [1, 1], 1: [2, 1], 5: [3, 1], 3: [1, 2] };
    for (var f = 0; f < 6; f++) {
      var ox = pos[f][0] * (fw + gap), oy = pos[f][1] * (fw + gap);
      for (var i = 0; i < N * N; i++) {
        var r = document.createElementNS(ns, "rect");
        r.setAttribute("x", ox + (i % N) * cell + 0.8); r.setAttribute("y", oy + Math.floor(i / N) * cell + 0.8);
        r.setAttribute("width", cell - 1.6); r.setAttribute("height", cell - 1.6); r.setAttribute("rx", 3);
        r.setAttribute("fill", COL[cube.faces[f][i]]);
        svg.appendChild(r);
      }
    }
    el.textContent = ""; el.appendChild(svg);
  }

  var api = { scrambled: scrambled, render: render, sizeFor: sizeFor, solved: solved, apply: apply, toFaces: toFaces };
  if (typeof module !== "undefined" && module.exports) module.exports = api; else root.CubeNet = api;
})(typeof globalThis !== "undefined" ? globalThis : this);
