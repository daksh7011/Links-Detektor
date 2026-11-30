// Draws the placeholder mark (decision D8) and packs the desktop icon set. No dependencies.
// Run `node scripts/make-icons.mjs` from the repo root; the outputs are committed.
import { mkdirSync, writeFileSync } from "node:fs";
import { dirname, join } from "node:path";
import { fileURLToPath } from "node:url";
import { deflateSync } from "node:zlib";

const STAGE = [13, 12, 10];
const AMBER = [255, 181, 71];
const GRID = 4;
const PILL_HALF = [160, 92];
const PILL_RADIUS = 92;
const PILL_CENTRES = [392, 632];
const STROKE_HALF = 32;
const TURN = Math.PI / 4;

function sdRoundRect(px, py, cx, cy, hx, hy, r) {
  const qx = Math.abs(px - cx) - (hx - r);
  const qy = Math.abs(py - cy) - (hy - r);
  return Math.hypot(Math.max(qx, 0), Math.max(qy, 0)) + Math.min(Math.max(qx, qy), 0) - r;
}

// Is the point (in the 1024 unit square) on the amber glyph? The glyph is turned 45 degrees anticlockwise.
function onGlyph(x, y, scale) {
  const dx = (x - 512) / scale;
  const dy = (y - 512) / scale;
  const c = Math.cos(TURN);
  const s = Math.sin(TURN);
  const ux = 512 + dx * c - dy * s;
  const uy = 512 + dx * s + dy * c;
  return PILL_CENTRES.some(
    (cx) => Math.abs(sdRoundRect(ux, uy, cx, 512, PILL_HALF[0], PILL_HALF[1], PILL_RADIUS)) <= STROKE_HALF,
  );
}

function sample(x, y, variant) {
  if (variant === "full") return onGlyph(x, y, 1) ? AMBER : STAGE;
  if (sdRoundRect(x, y, 512, 512, 412, 412, 184) > 0) return null;
  return onGlyph(x, y, 0.8) ? AMBER : STAGE;
}

/** RGBA pixels, `size` by `size`. `variant` is "full" (opaque) or "desktop" (rounded square on transparent). */
export function render(size, variant) {
  const out = Buffer.alloc(size * size * 4);
  const unit = 1024 / size;
  const total = GRID * GRID;
  for (let y = 0; y < size; y++) {
    for (let x = 0; x < size; x++) {
      let covered = 0;
      const sum = [0, 0, 0];
      for (let j = 0; j < GRID; j++) {
        for (let i = 0; i < GRID; i++) {
          const colour = sample((x + (i + 0.5) / GRID) * unit, (y + (j + 0.5) / GRID) * unit, variant);
          if (colour) {
            covered++;
            sum[0] += colour[0];
            sum[1] += colour[1];
            sum[2] += colour[2];
          }
        }
      }
      const o = (y * size + x) * 4;
      if (covered > 0) {
        out[o] = Math.round(sum[0] / covered);
        out[o + 1] = Math.round(sum[1] / covered);
        out[o + 2] = Math.round(sum[2] / covered);
        out[o + 3] = Math.round((covered * 255) / total);
      }
    }
  }
  return out;
}

const CRC_TABLE = Array.from({ length: 256 }, (_, n) => {
  let c = n;
  for (let k = 0; k < 8; k++) c = c & 1 ? 0xedb88320 ^ (c >>> 1) : c >>> 1;
  return c >>> 0;
});

function crc32(buf) {
  let c = 0xffffffff;
  for (const b of buf) c = CRC_TABLE[(c ^ b) & 0xff] ^ (c >>> 8);
  return (c ^ 0xffffffff) >>> 0;
}

function chunk(type, data) {
  const head = Buffer.alloc(8);
  head.writeUInt32BE(data.length, 0);
  head.write(type, 4, "latin1");
  const tail = Buffer.alloc(4);
  tail.writeUInt32BE(crc32(Buffer.concat([head.subarray(4), data])), 0);
  return Buffer.concat([head, data, tail]);
}

/** `rgba` is RGBA pixels. `opaque` writes colour type 2 (RGB, no alpha), which the iOS App Store requires of the 1024 icon. */
export function encodePng(rgba, size, opaque = false) {
  const channels = opaque ? 3 : 4;
  const ihdr = Buffer.alloc(13);
  ihdr.writeUInt32BE(size, 0);
  ihdr.writeUInt32BE(size, 4);
  ihdr[8] = 8; // bit depth
  ihdr[9] = opaque ? 2 : 6; // RGB or RGBA
  const stride = size * channels;
  const raw = Buffer.alloc(size * (stride + 1));
  for (let y = 0; y < size; y++) {
    if (opaque) {
      for (let x = 0; x < size; x++) rgba.copy(raw, y * (stride + 1) + 1 + x * 3, (y * size + x) * 4, (y * size + x) * 4 + 3);
    } else {
      rgba.copy(raw, y * (stride + 1) + 1, y * stride, (y + 1) * stride);
    }
  }
  return Buffer.concat([
    Buffer.from([0x89, 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a]),
    chunk("IHDR", ihdr),
    chunk("IDAT", deflateSync(raw, { level: 9 })),
    chunk("IEND", Buffer.alloc(0)),
  ]);
}

function bmpEntry(rgba, size) {
  const maskStride = Math.ceil(size / 32) * 4;
  const header = Buffer.alloc(40);
  header.writeUInt32LE(40, 0);
  header.writeInt32LE(size, 4);
  header.writeInt32LE(size * 2, 8);
  header.writeUInt16LE(1, 12);
  header.writeUInt16LE(32, 14);
  const pixels = Buffer.alloc(size * size * 4);
  for (let y = 0; y < size; y++) {
    for (let x = 0; x < size; x++) {
      const from = ((size - 1 - y) * size + x) * 4;
      const to = (y * size + x) * 4;
      pixels[to] = rgba[from + 2];
      pixels[to + 1] = rgba[from + 1];
      pixels[to + 2] = rgba[from];
      pixels[to + 3] = rgba[from + 3];
    }
  }
  return Buffer.concat([header, pixels, Buffer.alloc(size * maskStride)]);
}

/** `rgbaBySize`: Map of size to RGBA. Sizes under 256 become BMP entries, 256 a PNG entry. */
export function packIco(rgbaBySize) {
  const sizes = [...rgbaBySize.keys()].sort((a, b) => a - b);
  const images = sizes.map((s) => (s >= 256 ? encodePng(rgbaBySize.get(s), s) : bmpEntry(rgbaBySize.get(s), s)));
  const head = Buffer.alloc(6 + sizes.length * 16);
  head.writeUInt16LE(1, 2);
  head.writeUInt16LE(sizes.length, 4);
  let offset = head.length;
  sizes.forEach((s, i) => {
    const o = 6 + i * 16;
    head[o] = s >= 256 ? 0 : s;
    head[o + 1] = s >= 256 ? 0 : s;
    head.writeUInt16LE(1, o + 4);
    head.writeUInt16LE(32, o + 6);
    head.writeUInt32LE(images[i].length, o + 8);
    head.writeUInt32LE(offset, o + 12);
    offset += images[i].length;
  });
  return Buffer.concat([head, ...images]);
}

const ICNS_TYPES = new Map([[128, "ic07"], [256, "ic08"], [512, "ic09"], [1024, "ic10"]]);

/** `pngsBySize`: Map of size (128, 256, 512, 1024) to PNG bytes. */
export function packIcns(pngsBySize) {
  const parts = [...pngsBySize.keys()]
    .sort((a, b) => a - b)
    .map((s) => {
      const type = ICNS_TYPES.get(s);
      if (!type) throw new Error(`no icns type for size ${s}`);
      const png = pngsBySize.get(s);
      const head = Buffer.alloc(8);
      head.write(type, 0, "latin1");
      head.writeUInt32BE(8 + png.length, 4);
      return Buffer.concat([head, png]);
    });
  const body = Buffer.concat(parts);
  const head = Buffer.alloc(8);
  head.write("icns", 0, "latin1");
  head.writeUInt32BE(8 + body.length, 4);
  return Buffer.concat([head, body]);
}

export function main(outRoot) {
  const cache = new Map();
  const pixels = (size, variant) => {
    const key = `${variant}${size}`;
    if (!cache.has(key)) cache.set(key, render(size, variant));
    return cache.get(key);
  };
  const png = (size, variant) => encodePng(pixels(size, variant), size);
  const write = (rel, data) => {
    const path = join(outRoot, rel);
    mkdirSync(dirname(path), { recursive: true });
    writeFileSync(path, data);
  };

  write("branding/icon-1024.png", encodePng(pixels(1024, "full"), 1024, true));
  write("desktopApp/icons/app.png", png(512, "desktop"));
  write("desktopApp/src/main/resources/app-icon.png", png(256, "desktop"));
  write("desktopApp/icons/app.ico", packIco(new Map([16, 24, 32, 48, 64, 256].map((s) => [s, pixels(s, "desktop")]))));
  write("desktopApp/icons/app.icns", packIcns(new Map([128, 256, 512, 1024].map((s) => [s, png(s, "desktop")]))));
}

if (process.argv[1] === fileURLToPath(import.meta.url)) {
  main(join(dirname(fileURLToPath(import.meta.url)), ".."));
}
