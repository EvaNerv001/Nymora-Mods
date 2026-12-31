// Gera as texturas brancas (cor vem do código) dos efeitos da Sobrecarga do Celestial: node tools/gen_vfx_textures.js
const fs = require('fs'), zlib = require('zlib');
const OUT = 'src/main/resources/assets/etherealms_races/textures/vfx/';
const N = 64;
function crc32(b) { let c, t = []; for (let n = 0; n < 256; n++) { c = n; for (let k = 0; k < 8; k++) c = c & 1 ? 0xEDB88320 ^ (c >>> 1) : c >>> 1; t[n] = c >>> 0; }
  let crc = 0xFFFFFFFF; for (const x of b) crc = t[(crc ^ x) & 255] ^ (crc >>> 8); return (crc ^ 0xFFFFFFFF) >>> 0; }
function chunk(type, data) { const l = Buffer.alloc(4); l.writeUInt32BE(data.length); const td = Buffer.concat([Buffer.from(type), data]); const c = Buffer.alloc(4); c.writeUInt32BE(crc32(td)); return Buffer.concat([l, td, c]); }
function png(name, alphaAt, premul = true) {   // premul: cor já multiplicada pela opacidade (o aditivo ignora o alpha: sem isso aparece o QUADRADO)
  const raw = Buffer.alloc((N * 4 + 1) * N);
  for (let y = 0; y < N; y++) { raw[y * (N * 4 + 1)] = 0; for (let x = 0; x < N; x++) {
    const u = (x + .5) / N * 2 - 1, v = (y + .5) / N * 2 - 1; const a = Math.max(0, Math.min(1, alphaAt(u, v)));
    const o = y * (N * 4 + 1) + 1 + x * 4; raw[o] = raw[o + 1] = raw[o + 2] = premul ? Math.round(a * 255) : 255; raw[o + 3] = Math.round(a * 255); } }
  const ih = Buffer.alloc(13); ih.writeUInt32BE(N, 0); ih.writeUInt32BE(N, 4); ih[8] = 8; ih[9] = 6; ih[10] = ih[11] = ih[12] = 0;
  fs.writeFileSync(OUT + name + '.png', Buffer.concat([Buffer.from([137, 80, 78, 71, 13, 10, 26, 10]), chunk('IHDR', ih), chunk('IDAT', zlib.deflateSync(raw)), chunk('IEND', Buffer.alloc(0))]));
}
const r = (u, v) => Math.sqrt(u * u + v * v);
let seed = 7; const rnd = () => (seed = (seed * 16807) % 2147483647) / 2147483647;
const blobs = Array.from({ length: 9 }, () => [ (rnd() - .5) * .9, (rnd() - .5) * .9, .25 + rnd() * .3 ]);
png('glow', (u, v) => Math.pow(Math.max(0, 1 - r(u, v)), 2.2));                                   // brilho macio
png('core', (u, v) => Math.pow(Math.max(0, 1 - r(u, v)), 5) * 1.0 + Math.pow(Math.max(0, 1 - r(u, v)), 1.5) * .35);   // ponto quente
png('ring', (u, v) => { const R0 = r(u, v), d = R0 - .86; const edge = Math.exp(-(d * d) / .0025); const trail = R0 < .86 ? Math.max(0, (R0 - .35) / .51) ** 2 * .45 : 0; return R0 < 1 ? Math.min(1, edge + trail) : 0; });   // onda de choque: borda forte na frente + rastro suave por dentro
png('smoke', (u, v) => { let a = 0; for (const [bx, by, br] of blobs) { const d = Math.hypot(u - bx, v - by) / br; a += Math.max(0, 1 - d * d); }
  return Math.min(1, a * .75) * Math.max(0, 1 - Math.pow(r(u, v), 3)); }, false);                                                       // nuvem fofa
png('orb', (u, v) => { const R0 = r(u, v); const edge = Math.max(0, Math.min(1, (1 - R0) / .12)); return edge * (.82 + .18 * (1 - R0 * R0)); });   // bola sólida de borda nítida (miolo da Sobrecarga)
png('spark', (u, v) => Math.exp(-(u * u) / .02) * Math.max(0, 1 - Math.abs(v)));                // traço vertical (esticado na direção da velocidade)
console.log('ok', fs.readdirSync(OUT));

// ---- fumaça em ATLAS 2x2 (4 nuvens diferentes, 16 px cada = 32x32), ESTILO MINECRAFT: pixels grandes, sem borda suave,
// 3 tons só (como as partículas do jogo). Silhueta de nuvem e luz de cima/esquerda, quantizadas.
// (Antes: nuvem fofa ilustrada em 128 px.)
// silhueta de "couve-flor" (vários calombos redondos), sombreada como volume (luz de cima/esquerda),
// lado iluminado branco e sombra azul-acinzentada. A cor final vem do código (vapor branco, fumaça preta...).
(function smokeAtlas() {
  const C = 16, S = C * 2, raw = Buffer.alloc((S * 4 + 1) * S);
  const L = (() => { const v = [-0.45, -0.6, 0.66]; const l = Math.hypot(...v); return v.map(x => x / l); })();
  for (let cell = 0; cell < 4; cell++) {
    let sd = 4242 + cell * 1777; const rr = () => (sd = (sd * 16807) % 2147483647) / 2147483647;
    const bl = [[0, .05, .42]];                                                     // calombo central grande
    const n = 7 + cell;
    for (let i = 0; i < n; i++) {                                                   // calombos em volta (maiores em cima, base mais achatada)
      const ang = i / n * Math.PI * 2 + rr() * .5, d = .3 + rr() * .2;
      const y = Math.sin(ang) * d, top = y < 0 ? 1 : .75;
      bl.push([Math.cos(ang) * d, y * .9, (.18 + rr() * .17) * top]);
    }
    for (let i = 0; i < 4; i++) bl.push([(rr() - .5) * .5, -.25 - rr() * .2, .14 + rr() * .1]);   // bolinhas no topo
    const H = (u, v) => { let h = 0; for (const [bx, by, br] of bl) { const d2 = (u - bx) ** 2 + (v - by) ** 2; if (d2 < br * br) h = Math.max(h, Math.sqrt(br * br - d2) + br * .35); } return h; };
    const ox = (cell & 1) * C, oy = (cell >> 1) * C, e = 1.5 / 64;
    for (let y = 0; y < C; y++) for (let x = 0; x < C; x++) {
      const u = (x + .5) / C * 2 - 1, v = (y + .5) / C * 2 - 1;
      const h = H(u, v);
      const o = (oy + y) * (S * 4 + 1) + 1 + (ox + x) * 4;
      if (h <= 0) { raw[o] = raw[o + 1] = raw[o + 2] = 255; raw[o + 3] = 0; continue; }
      const nx = -(H(u + e, v) - H(u - e, v)) / (2 * e), ny = -(H(u, v + e) - H(u, v - e)) / (2 * e);
      const nl = Math.hypot(nx, ny, 1), dot = Math.max(0, (nx * L[0] + ny * L[1] + L[2]) / nl);
      const lit0 = Math.min(1, .25 + .9 * dot ** .9), lit = lit0 > .78 ? 1 : lit0 > .5 ? .55 : .1;   // 3 tons
      const sh = [.70, .76, .88];                                                   // sombra azul-acinzentada
      const r = sh[0] + (1 - sh[0]) * lit, g = sh[1] + (1 - sh[1]) * lit, b = sh[2] + (1 - sh[2]) * lit;
      const al = h > .06 && Math.hypot(u, v) < .97 ? 1 : 0;                            // pixel cheio ou vazio
      raw[o] = Math.round(r * 255); raw[o + 1] = Math.round(g * 255); raw[o + 2] = Math.round(b * 255); raw[o + 3] = Math.round(al * 255);
    }
  }
  for (let y = 0; y < S; y++) raw[y * (S * 4 + 1)] = 0;
  const ih = Buffer.alloc(13); ih.writeUInt32BE(S, 0); ih.writeUInt32BE(S, 4); ih[8] = 8; ih[9] = 6;
  fs.writeFileSync(OUT + 'smoke.png', Buffer.concat([Buffer.from([137, 80, 78, 71, 13, 10, 26, 10]), chunk('IHDR', ih), chunk('IDAT', zlib.deflateSync(raw)), chunk('IEND', Buffer.alloc(0))]));
  console.log('smoke atlas ok');
})();
