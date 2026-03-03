const API_BASE_ENV = process.env.NEXT_PUBLIC_API_BASE_URL ?? process.env.API_BASE_URL;
const API_BASE = API_BASE_ENV ?? "http://127.0.0.1:8080";

export type ApiError = { status: number; message: string; code?: string; details?: any };

export function buildUrl(path: string): string {
  const isBrowser = typeof window !== "undefined";

  if (path.startsWith("http")) return path;

  // Prefer same-origin for /api routes to avoid CORS issues
  if (path.startsWith("/api")) {
    if (isBrowser) return path;
    return `${API_BASE.replace(/\/$/, "")}${path}`;
  }

  // Proxy /automation through Next to avoid clashing with app routes
  if (path.startsWith("/automation")) {
    if (isBrowser) return `/api${path}`;
    return `${API_BASE.replace(/\/$/, "")}${path}`;
  }

  const base = API_BASE;
  const normalizedBase = base.replace(/\/$/, "");
  const normalizedPath = path.startsWith("/") ? path : `/${path}`;
  return `${normalizedBase}${normalizedPath}`;
}

export async function api<T>(
  path: string,
  init?: RequestInit & { parseAs?: "json" | "text" | "blob" }
): Promise<T> {
  const url = buildUrl(path);
  const isBrowser = typeof window !== "undefined";

  if (process.env.NODE_ENV !== "production") {
    console.info("[fetch-debug]", {
      url,
      method: init?.method ?? "GET",
      headers: init?.headers ? Object.keys(init.headers as Record<string, unknown>) : [],
      credentials: init?.credentials,
      cache: init?.cache,
      origin: isBrowser ? window.location.origin : "server",
    });
  }

  let res: Response;
  try {
    res = await fetch(url, {
      cache: "no-store",
      ...init,
      headers: {
        ...(init?.body ? { "Content-Type": "application/json" } : {}),
        ...(init?.headers || {}),
      },
    });
  } catch (err: any) {
    const message = err?.message ?? String(err);
    throw new Error(`fetch failed for ${url}: ${message}`);
  }

  if (!res.ok) {
    let body: any;
    let rawText: string | undefined;
    try {
      body = await res.json();
    } catch (_parseErr) {
      try {
        rawText = await res.text();
      } catch (_textErr) {
        // ignore parse error
      }
    }
    const err: ApiError = {
      status: res.status,
      message: body?.message ?? rawText ?? res.statusText,
      code: body?.code,
      details: body?.details ?? rawText,
    };
    const error = new Error(err.message);
    Object.assign(error, err);
    throw error;
  }

  if (init?.parseAs === "text") {
    return (await res.text()) as unknown as T;
  }

  if (init?.parseAs === "blob") {
    return (await res.blob()) as unknown as T;
  }

  const json = await res.json();
  const result = json && typeof json === "object" && "data" in json ? (json.data as T) : (json as T);

  return result;
}
