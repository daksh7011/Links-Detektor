// The release gate: decides which release assets are still to ship. No dependencies; nothing newer than Node 18.
// Rule: ship when this run made the release; or when the release exists, the marker asset is absent and the tag still
// points at this commit. Otherwise do not ship, and warn. An output listed in `notConfigured` can never ship in this
// repository (its signing secrets are absent): it is always false, its marker is never looked for, and its reason is
// reported once as a notice instead of a warning.
import { appendFileSync, readFileSync, realpathSync } from "node:fs";
import { fileURLToPath } from "node:url";

/**
 * @param {{ state: "new"|"found"|"missing", assets: string[], tagSha: string, headSha: string,
 *   markers: Record<string, string>, notConfigured?: Record<string, string>, version?: string }} input
 */
export function decide({ state, assets, tagSha, headSha, markers, notConfigured = {}, version = "" }) {
  const outputs = {};
  const warnings = [];
  const notices = [];
  const names = new Set(assets);
  const onThisCommit = Boolean(tagSha) && tagSha === headSha;
  const label = version ? ` ${version}` : "";
  for (const [name, marker] of Object.entries(markers)) {
    if (Object.hasOwn(notConfigured, name)) {
      outputs[name] = false;
      notices.push(notConfigured[name]);
    } else if (state === "new") {
      outputs[name] = true;
    } else if (state === "missing") {
      outputs[name] = false;
    } else if (names.has(marker)) {
      outputs[name] = false;
    } else if (onThisCommit) {
      outputs[name] = true;
    } else {
      outputs[name] = false;
      warnings.push(
        `${name} not shipped: the tag${label} does not point at ${headSha} (or the lookup failed). Use manual recovery in deploy/${name.replace(/_needed$/, "")}/README.md.`,
      );
    }
  }
  if (state === "missing") {
    warnings.push(`Nothing shipped: the GitHub release${label} is missing or the lookup failed.`);
  }
  return { outputs, warnings, notices };
}

function usage(message) {
  console.error(`${message}\nusage: ship-needed.mjs --state new|found|missing --assets FILE --tag-sha SHA --head-sha SHA --version V --output FILE [--not-configured name=reason]... name=asset...`);
  process.exit(2);
}

export function main(argv) {
  const opts = {};
  const markers = {};
  const notConfigured = {};
  const flags = new Set(["--state", "--assets", "--tag-sha", "--head-sha", "--version", "--output", "--not-configured"]);
  for (let i = 0; i < argv.length; i++) {
    const arg = argv[i];
    if (flags.has(arg)) {
      const value = argv[++i];
      if (value === undefined) usage(`${arg} needs a value`);
      if (arg === "--not-configured") {
        const eq = value.indexOf("=");
        if (eq < 1) usage("--not-configured needs name=reason");
        notConfigured[value.slice(0, eq)] = value.slice(eq + 1);
      } else {
        opts[arg.slice(2)] = value;
      }
    } else if (arg.includes("=") && !arg.startsWith("--")) {
      const eq = arg.indexOf("=");
      const name = arg.slice(0, eq);
      if (!/^[a-z][a-z0-9_]*$/.test(name)) usage(`bad output name ${name}`);
      markers[name] = arg.slice(eq + 1);
    } else {
      usage(`unknown argument ${arg}`);
    }
  }
  for (const required of ["state", "assets", "tag-sha", "head-sha", "version", "output"]) {
    if (opts[required] === undefined) usage(`missing --${required}`);
  }
  if (!["new", "found", "missing"].includes(opts.state)) usage(`bad --state ${opts.state}`);
  if (Object.keys(markers).length === 0) usage("no name=asset arguments");
  const assets = readFileSync(opts.assets, "utf8").split("\n").filter((line) => line.length > 0);
  const { outputs, warnings, notices } = decide({
    state: opts.state,
    assets,
    tagSha: opts["tag-sha"],
    headSha: opts["head-sha"],
    markers,
    notConfigured,
    version: opts.version,
  });
  appendFileSync(opts.output, Object.entries(outputs).map(([k, v]) => `${k}=${v}\n`).join(""));
  for (const w of warnings) console.log(`::warning::${w}`);
  for (const n of notices) console.log(`::notice::${n}`);
}

if (process.argv[1] && realpathSync(process.argv[1]) === fileURLToPath(import.meta.url)) {
  main(process.argv.slice(2));
}
