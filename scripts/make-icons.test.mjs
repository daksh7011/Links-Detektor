import { test } from "node:test";
import assert from "node:assert/strict";
import { mkdtempSync, readFileSync } from "node:fs";
import { tmpdir } from "node:os";
import { join } from "node:path";
import { inflateSync } from "node:zlib";
import { encodePng, main, packIco, packIcns, render } from "./make-icons.mjs";

const PNG_SIGNATURE = Buffer.from([0x89, 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a]);

function px(rgba, size, x, y) {
  const i = (y * size + x) * 4;
  return Array.from(rgba.subarray(i, i + 4));
}

function sampleIco() {
  const sizes = [16, 24, 32, 48, 64, 256];
  return packIco(new Map(sizes.map((s) => [s, render(s, "desktop")])));
}

function icoEntries(ico) {
  const count = ico.readUInt16LE(4);
  return Array.from({ length: count }, (_, i) => {
    const o = 6 + i * 16;
    return { w: ico[o], h: ico[o + 1], length: ico.readUInt32LE(o + 8), offset: ico.readUInt32LE(o + 12) };
  });
}

test("the full mark is opaque stage at the corners", () => {
  assert.deepEqual(px(render(64, "full"), 64, 0, 0), [13, 12, 10, 255]);
});

test("the desktop mark is transparent at the corners and stage inside", () => {
  const rgba = render(64, "desktop");
  assert.equal(px(rgba, 64, 0, 0)[3], 0);
  assert.deepEqual(px(rgba, 64, 32, 8), [13, 12, 10, 255]);
});

test("the glyph is amber and covers a sensible share", () => {
  const rgba = render(256, "full");
  let amber = 0;
  for (let i = 0; i < rgba.length; i += 4) {
    if (rgba[i] === 255 && rgba[i + 1] === 181 && rgba[i + 2] === 71 && rgba[i + 3] === 255) amber++;
  }
  const share = amber / (256 * 256);
  assert.ok(share > 0.03 && share < 0.2, `share ${share}`);
});

test("the mark is symmetric about its centre", () => {
  const size = 128;
  const rgba = render(size, "full");
  for (let y = 0; y < size; y++) {
    for (let x = 0; x < size; x++) {
      assert.deepEqual(px(rgba, size, x, y), px(rgba, size, size - 1 - x, size - 1 - y), `at ${x},${y}`);
    }
  }
});

test("encodePng writes a readable PNG", () => {
  const size = 16;
  const png = encodePng(render(size, "full"), size);
  assert.ok(png.subarray(0, 8).equals(PNG_SIGNATURE));
  assert.equal(png.readUInt32BE(16), size);
  assert.equal(png.readUInt32BE(20), size);
  const idatLength = png.readUInt32BE(33);
  assert.equal(png.subarray(37, 41).toString("latin1"), "IDAT");
  assert.equal(inflateSync(png.subarray(41, 41 + idatLength)).length, size * (size * 4 + 1));
});

test("packIco lists six images", () => {
  const ico = sampleIco();
  assert.equal(ico.readUInt16LE(0), 0);
  assert.equal(ico.readUInt16LE(2), 1);
  assert.equal(ico.readUInt16LE(4), 6);
  for (const e of icoEntries(ico)) assert.ok(e.offset + e.length <= ico.length);
});

test("small ico entries are bitmaps and the 256 entry is a png", () => {
  const ico = sampleIco();
  const entries = icoEntries(ico);
  [16, 24, 32, 48, 64].forEach((size, i) => {
    const e = entries[i];
    assert.equal(ico.readUInt32LE(e.offset), 40);
    assert.equal(ico.readInt32LE(e.offset + 4), size);
    assert.equal(ico.readInt32LE(e.offset + 8), size * 2);
    assert.equal(e.length, 40 + size * size * 4 + size * Math.ceil(size / 32) * 4);
  });
  const big = entries[5];
  assert.ok(ico.subarray(big.offset, big.offset + 8).equals(PNG_SIGNATURE));
  assert.equal(big.w, 0);
  assert.equal(big.h, 0);
});

test("packIcns is a well-formed container", () => {
  const sizes = [128, 256, 512, 1024];
  const icns = packIcns(new Map(sizes.map((s) => [s, Buffer.from([s & 0xff])])));
  assert.equal(icns.subarray(0, 4).toString("latin1"), "icns");
  assert.equal(icns.readUInt32BE(4), icns.length);
  const text = icns.toString("latin1");
  for (const code of ["ic07", "ic08", "ic09", "ic10"]) assert.ok(text.includes(code), code);
});

test("output is deterministic", () => {
  const a = mkdtempSync(join(tmpdir(), "icons-a-"));
  const b = mkdtempSync(join(tmpdir(), "icons-b-"));
  main(a);
  main(b);
  for (const f of [
    "branding/icon-1024.png",
    "desktopApp/icons/app.png",
    "desktopApp/icons/app.ico",
    "desktopApp/icons/app.icns",
    "desktopApp/src/main/resources/app-icon.png",
  ]) {
    assert.ok(readFileSync(join(a, f)).equals(readFileSync(join(b, f))), f);
  }
});

test("the store icon has no alpha channel", () => {
  const out = mkdtempSync(join(tmpdir(), "icons-c-"));
  main(out);
  const png = readFileSync(join(out, "branding/icon-1024.png"));
  assert.equal(png[25], 2);
  const app = readFileSync(join(out, "desktopApp/icons/app.png"));
  assert.equal(app[25], 6);
});
