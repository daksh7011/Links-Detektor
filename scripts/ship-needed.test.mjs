import { test } from "node:test";
import assert from "node:assert/strict";
import { mkdtempSync, readFileSync, writeFileSync } from "node:fs";
import { tmpdir } from "node:os";
import { join } from "node:path";
import { decide, main } from "./ship-needed.mjs";

const V = "3.0.0";
const markers = {
  web_needed: `links-detektor-web-${V}.zip`,
  desktop_needed: `links-detektor-desktop-${V}.sha256`,
  android_needed: `links-detektor-android-${V}.apk`,
};
const base = { assets: [], tagSha: "abc", headSha: "abc", markers, version: V };
const ANDROID = "Android APK not shipped: signing secrets not configured";

test("a new release ships everything", () => {
  const r = decide({ ...base, state: "new" });
  assert.deepEqual(r.outputs, { web_needed: true, desktop_needed: true, android_needed: true });
  assert.deepEqual(r.warnings, []);
  assert.deepEqual(r.notices, []);
});

test("a shipped asset is not shipped again", () => {
  const r = decide({ ...base, state: "found", assets: [markers.web_needed] });
  assert.equal(r.outputs.web_needed, false);
  assert.equal(r.outputs.desktop_needed, true);
  assert.ok(!r.warnings.some((w) => w.includes("web_needed")));
});

test("a re-run on the tagged commit ships what is missing", () => {
  const r = decide({ ...base, state: "found", assets: [markers.web_needed] });
  assert.equal(r.outputs.desktop_needed, true);
  assert.deepEqual(r.warnings, []);
});

test("a later commit never ships under the old version", () => {
  for (const tagSha of ["old", ""]) {
    const r = decide({ ...base, state: "found", tagSha, assets: [markers.web_needed, markers.android_needed] });
    assert.equal(r.outputs.desktop_needed, false);
    assert.equal(r.warnings.length, 1);
    assert.ok(r.warnings[0].includes("desktop_needed") && r.warnings[0].includes(V));
    assert.ok(r.warnings[0].includes("deploy/desktop/README.md"));
  }
});

test("empty tag and head shas never ship a found release", () => {
  const r = decide({ ...base, state: "found", tagSha: "", headSha: "" });
  assert.deepEqual(r.outputs, { web_needed: false, desktop_needed: false, android_needed: false });
});

test("a missing release ships nothing", () => {
  const r = decide({ ...base, state: "missing" });
  assert.deepEqual(r.outputs, { web_needed: false, desktop_needed: false, android_needed: false });
  assert.equal(r.warnings.length, 1);
});

test("an output that is not configured is never expected", () => {
  const notConfigured = { android_needed: ANDROID };
  const cases = [
    { state: "new" },
    { state: "found" },
    { state: "found", tagSha: "old" },
    { state: "missing" },
  ];
  for (const c of cases) {
    const input = { ...base, ...c };
    const r = decide({ ...input, notConfigured });
    const without = decide({ ...input, markers: { web_needed: markers.web_needed, desktop_needed: markers.desktop_needed } });
    assert.equal(r.outputs.android_needed, false);
    assert.deepEqual(r.notices, [ANDROID]);
    assert.ok(!r.warnings.some((w) => w.includes("android_needed")));
    assert.equal(r.outputs.web_needed, without.outputs.web_needed);
    assert.equal(r.outputs.desktop_needed, without.outputs.desktop_needed);
  }
});

test("the cli appends to the output file", () => {
  const dir = mkdtempSync(join(tmpdir(), "ship-"));
  const assets = join(dir, "assets.txt");
  const out = join(dir, "out.txt");
  writeFileSync(assets, `${markers.web_needed}\n`);
  writeFileSync(out, "version=3.0.0\n");
  main([
    "--state", "found", "--assets", assets, "--tag-sha", "abc", "--head-sha", "abc", "--version", V, "--output", out,
    `web_needed=${markers.web_needed}`, `desktop_needed=${markers.desktop_needed}`,
  ]);
  assert.equal(readFileSync(out, "utf8"), "version=3.0.0\nweb_needed=false\ndesktop_needed=true\n");
});
