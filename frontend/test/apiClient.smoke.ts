// eslint-disable-next-line @typescript-eslint/no-var-requires
const { api, buildUrl } = require("../lib/api/client");

function assertEqual(actual: any, expected: any, label: string) {
  if (actual !== expected) {
    throw new Error(`${label} expected ${expected} but got ${actual}`);
  }
}

async function run() {
  // Build URL tests
  (global as any).window = { location: { origin: "https://example.com" } };
  assertEqual(buildUrl("/api/test"), "/api/test", "api route same-origin");
  assertEqual(buildUrl("/v1/foo"), "https://example.com/v1/foo", "relative path browser");
  delete (global as any).window;

  assertEqual(buildUrl("http://remote/api"), "http://remote/api", "absolute passthrough");

  // fetch smoke with debug log
  global.fetch = async (input: any, _init?: any) =>
    new Response(JSON.stringify({ data: { ok: true, url: input } }), { status: 200 });

  const res = await api("/api/debug", { method: "GET" });
  assertEqual(res.ok, true, "api ok flag");
  console.info("[smoke-result]", res.url);
}

run().catch((err) => {
  console.error(err);
  process.exit(1);
});
