/*
 * CubeLiteX share-link verifier (port of the app's Signer.kt).
 * Link format:  share.html#v1=<payload>&k=<base64url compressed P-256 key>&s=<base64url r||s>
 * Signed bytes: "CLX1|" + payload   (ECDSA P-256 / SHA-256, raw 64-byte r||s)
 * Payload:      event ~ timeMs ~ penalty(0|2|D) ~ unixSeconds(base36) ~ scramble(moves joined by ".", ' written as -) ~ src(t|x)
 * Solver ID:    first 6 bytes of SHA-256(compressed key), hex, as XXXX-XXXX-XXXX
 */
(function (root) {
  "use strict";
  var subtle = (root.crypto && root.crypto.subtle) || null;
  var P = BigInt("0xffffffff00000001000000000000000000000000ffffffffffffffffffffffff");
  var B = BigInt("0x5ac635d8aa3a93e7b3ebbd55769886bc651d06b0cc53b0f63bce3c3e27d2604b");

  var EVENTS = {
    "3x3": "3x3 Cube", "2x2": "2x2 Cube", "4x4": "4x4 Cube",
    "sq1": "Square-1", "fto": "Face-Turning Octahedron", "cross": "Cross Trainer"
  };

  function b64uToBytes(s) {
    s = String(s).replace(/-/g, "+").replace(/_/g, "/");
    while (s.length % 4) s += "=";
    var bin = atob(s), out = new Uint8Array(bin.length);
    for (var i = 0; i < bin.length; i++) out[i] = bin.charCodeAt(i);
    return out;
  }
  function bytesToBig(b) { var h = "0x"; for (var i = 0; i < b.length; i++) h += ("0" + b[i].toString(16)).slice(-2); return BigInt(h); }
  function bigToBytes(n, len) {
    var h = n.toString(16); while (h.length < len * 2) h = "0" + h;
    var out = new Uint8Array(len);
    for (var i = 0; i < len; i++) out[i] = parseInt(h.substr(i * 2, 2), 16);
    return out;
  }
  function modPow(b, e, m) {
    var r = 1n; b %= m;
    while (e > 0n) { if (e & 1n) r = (r * b) % m; b = (b * b) % m; e >>= 1n; }
    return r;
  }
  /** 33-byte compressed point -> 65-byte uncompressed point. */
  function decompress(c) {
    if (c.length !== 33 || (c[0] !== 2 && c[0] !== 3)) throw new Error("bad key");
    var x = bytesToBig(c.slice(1));
    if (x >= P) throw new Error("bad key");
    var rhs = (modPow(x, 3n, P) - 3n * x + B) % P; if (rhs < 0n) rhs += P;
    var y = modPow(rhs, (P + 1n) / 4n, P);
    if ((y * y) % P !== rhs) throw new Error("key is not on the curve");
    if ((y & 1n) !== BigInt(c[0] & 1)) y = P - y;
    var out = new Uint8Array(65); out[0] = 4;
    out.set(bigToBytes(x, 32), 1); out.set(bigToBytes(y, 32), 33);
    return out;
  }

  /** Accepts a full link, "#v1=..." or "v1=...". Returns {payload,k,s} or null. */
  function parseLink(input) {
    var t = String(input || "").trim();
    var i = t.indexOf("#"); if (i >= 0) t = t.slice(i + 1);
    var o = {};
    t.split("&").forEach(function (kv) { var j = kv.indexOf("="); if (j > 0) o[kv.slice(0, j)] = kv.slice(j + 1); });
    if (!o.v1 || !o.k || !o.s) return null;
    var cube = "", sp = [];
    try { cube = o.c ? decodeURIComponent(o.c).slice(0, 60) : ""; } catch (e) { cube = ""; }
    if (o.sp) sp = o.sp.split(",").map(Number).filter(function (n) { return isFinite(n) && n > 0; }).slice(0, 4);
    return { payload: o.v1, k: o.k, s: o.s, cube: cube, splits: sp };
  }

  function parsePayload(payload) {
    var f = payload.split("~");
    if (f.length !== 6) throw new Error("unexpected payload");
    var timeMs = Number(f[1]), sec = parseInt(f[3], 36);
    if (!isFinite(timeMs) || timeMs < 0 || !isFinite(sec)) throw new Error("unexpected payload");
    var pen = f[2] === "D" ? -1 : f[2] === "2" ? 2 : 0;
    return {
      event: f[0], eventName: EVENTS[f[0]] || f[0], timeMs: timeMs, penalty: pen,
      effMs: pen === -1 ? null : timeMs + (pen === 2 ? 2000 : 0),
      date: new Date(sec * 1000),
      scramble: f[4].split(".").filter(Boolean).map(function (m) { return m.replace(/-/g, "'"); }).join(" "),
      timerRecorded: f[5] === "t"
    };
  }

  function fmt(ms, dec) {
    if (ms == null) return "DNF";
    dec = dec == null ? 3 : dec;
    var m = Math.floor(ms / 60000), s = ((ms % 60000) / 1000).toFixed(dec);
    if (m > 0) return m + ":" + (s.length < dec + 3 ? "0" + s : s);
    return s;
  }

  async function solverId(compressed) {
    var h = new Uint8Array(await subtle.digest("SHA-256", compressed));
    var hex = ""; for (var i = 0; i < 6; i++) hex += ("0" + h[i].toString(16)).slice(-2);
    return hex.toUpperCase().match(/.{4}/g).join("-");
  }

  /** Resolves {ok, reason?, solve?, solverId?}. Never throws. */
  async function verify(input) {
    if (!subtle) return { ok: false, reason: "This browser cannot verify signatures here. Open the page over https." };
    var link = parseLink(input);
    if (!link) return { ok: false, reason: "That does not look like a CubeLiteX share link." };
    var solve, key, sig;
    try { solve = parsePayload(link.payload); key = b64uToBytes(link.k); sig = b64uToBytes(link.s); }
    catch (e) { return { ok: false, reason: "The link is damaged or incomplete." }; }
    if (sig.length !== 64) return { ok: false, reason: "The link is damaged or incomplete." };
    var good = false;
    try {
      var pub = await subtle.importKey("raw", decompress(key), { name: "ECDSA", namedCurve: "P-256" }, false, ["verify"]);
      good = await subtle.verify({ name: "ECDSA", hash: "SHA-256" }, pub, sig, new TextEncoder().encode("CLX1|" + link.payload));
    } catch (e) { return { ok: false, reason: "The link is damaged or incomplete." }; }
    var id = await solverId(key);
    if (!good) return { ok: false, reason: "The signature does not match. This link was changed after it was created.", solve: solve, solverId: id, cube: link.cube, splits: link.splits };
    return { ok: true, solve: solve, solverId: id, cube: link.cube, splits: link.splits };
  }

  var api = { verify: verify, parseLink: parseLink, parsePayload: parsePayload, fmt: fmt, EVENTS: EVENTS };
  if (typeof module !== "undefined" && module.exports) module.exports = api; else root.CLX = api;
})(typeof globalThis !== "undefined" ? globalThis : this);
