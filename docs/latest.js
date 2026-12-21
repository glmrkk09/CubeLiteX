/*
 * Newest GitHub release + APK variant picking.
 * APK file names should contain the ABI: arm64-v8a, armeabi-v7a, x86_64, x86 (or "universal" / no ABI = universal).
 */
(function (root) {
  "use strict";
  var REPO = "glmrkk09/CubeLiteX";
  var ORDER = ["arm64-v8a", "armeabi-v7a", "x86_64", "x86", "universal"];
  var INFO = {
    "arm64-v8a":   { title: "arm64-v8a",   desc: "64-bit ARM · most phones made since 2017" },
    "armeabi-v7a": { title: "armeabi-v7a", desc: "32-bit ARM · older and budget phones" },
    "x86_64":      { title: "x86_64",      desc: "64-bit Intel / AMD · emulators, some tablets" },
    "x86":         { title: "x86",         desc: "32-bit Intel / AMD · old emulators" },
    "universal":   { title: "Universal",   desc: "Works on every phone, a little bigger" }
  };
  // what can run on what: first entry = best match, the rest are acceptable fallbacks
  var FALLBACK = {
    "arm64-v8a": ["arm64-v8a", "universal", "armeabi-v7a"], "armeabi-v7a": ["armeabi-v7a", "universal"],
    "x86_64": ["x86_64", "universal", "x86"], "x86": ["x86", "universal"]
  };

  function abiOf(name) {
    var n = String(name).toLowerCase();
    if (/universal/.test(n)) return "universal";
    if (/arm64|aarch64/.test(n)) return "arm64-v8a";
    if (/armeabi|armv7|arm32|v7a/.test(n)) return "armeabi-v7a";
    if (/x86[_-]?64|x64/.test(n)) return "x86_64";
    if (/x86|i686/.test(n)) return "x86";
    return "universal";
  }

  function variants(assets) {
    var out = (assets || []).filter(function (a) { return /\.apk$/i.test(a.name); }).map(function (a) {
      return { abi: abiOf(a.name), name: a.name, url: a.browser_download_url, size: a.size, downloads: a.download_count || 0, digest: a.digest || null };
    });
    out.sort(function (a, b) { return ORDER.indexOf(a.abi) - ORDER.indexOf(b.abi); });
    return out;
  }

  /** -> {v, exact} ; abi may be null (unknown device => universal if present). */
  function pick(vs, abi) {
    if (!vs.length) return null;
    var chain = abi && FALLBACK[abi] ? FALLBACK[abi] : ["universal"];
    for (var i = 0; i < chain.length; i++) {
      for (var j = 0; j < vs.length; j++) if (vs[j].abi === chain[i]) return { v: vs[j], exact: i === 0 && !!abi };
    }
    return { v: vs[0], exact: false };
  }

  function fromStrings(s) {
    s = String(s || "").toLowerCase();
    if (/aarch64|arm64|armv8/.test(s)) return "arm64-v8a";      // "armv8l" = 64-bit capable ARM
    if (/armv7|armeabi|\barm\b/.test(s)) return "armeabi-v7a";
    if (/x86[_-]?64|x64/.test(s)) return "x86_64";
    if (/i[3-6]86|x86/.test(s)) return "x86";
    return null;
  }

  function testAbi() {
    try {
      var m = /[?&]abi=([\w-]+)/.exec((root.location || {}).search || "");
      return m && INFO[m[1]] ? m[1] : null;
    } catch (e) { return null; }
  }

  /** Resolves {android, abi|null}. */
  function detect() {
    var nav = root.navigator || {}, ua = nav.userAgent || "";
    // testing: add ?abi=armeabi-v7a (or arm64-v8a, x86_64, x86, universal) to the page address to fake the phone type
    var forced = testAbi();
    if (forced) return Promise.resolve({ android: true, abi: forced === "universal" ? null : forced });
    if (!/Android/i.test(ua)) return Promise.resolve({ android: false, abi: null });
    var fallback = { android: true, abi: fromStrings(ua + " " + (nav.platform || "")) };
    var uad = nav.userAgentData;
    if (uad && uad.getHighEntropyValues) {
      return uad.getHighEntropyValues(["architecture", "bitness"]).then(function (v) {
        var arch = String(v.architecture || "").toLowerCase(), bits = String(v.bitness || "");
        var abi = null;
        if (arch === "arm") abi = bits === "32" ? "armeabi-v7a" : "arm64-v8a";
        else if (arch === "x86") abi = bits === "32" ? "x86" : "x86_64";
        return { android: true, abi: abi || fallback.abi };
      }, function () { return fallback; });
    }
    return Promise.resolve(fallback);
  }

  function getLatest() {
    return fetch("https://api.github.com/repos/" + REPO + "/releases/latest", { headers: { Accept: "application/vnd.github+json" } })
      .then(function (r) { if (!r.ok) throw new Error(String(r.status)); return r.json(); })
      .then(function (rel) {
        return { tag: rel.tag_name || rel.name || "", date: rel.published_at, body: rel.body || "", assets: rel.assets || [], variants: variants(rel.assets) };
      })
      .catch(function () { return null; });
  }

  root.Latest = { REPO: REPO, INFO: INFO, get: getLatest, detect: detect, pick: pick, variants: variants, abiOf: abiOf,
    releases: "https://github.com/" + REPO + "/releases/latest",
    isAndroid: !!testAbi() || /Android/i.test((root.navigator || {}).userAgent || "") };
  if (typeof module !== "undefined" && module.exports) module.exports = root.Latest;
})(typeof window !== "undefined" ? window : globalThis);
