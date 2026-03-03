import { NextRequest } from "next/server";

export const runtime = "nodejs";

const API_BASE = process.env.NEXT_PUBLIC_API_BASE_URL ?? process.env.API_BASE_URL ?? "http://127.0.0.1:8080";

function buildTargetUrl(pathSegments: string[], search: string): string {
  const base = API_BASE.replace(/\/$/, "");
  const isAutomation = pathSegments[0] === "automation";
  const tail = pathSegments.slice(isAutomation ? 1 : 0).join("/");
  const targetPath = isAutomation ? `/automation/${tail}` : `/api/${tail}`;
  const normalizedPath = targetPath.replace(/\/+$/, "").replace(/\/{2,}/g, "/");
  return `${base}${normalizedPath}${search}`;
}

async function proxyRequest(req: NextRequest, pathSegments: string[]) {
  const url = buildTargetUrl(pathSegments, req.nextUrl.search);
  const headers = new Headers(req.headers);
  headers.delete("host");
  headers.delete("connection");
  headers.delete("content-length");

  const method = req.method.toUpperCase();
  const body = method === "GET" || method === "HEAD" ? undefined : await req.arrayBuffer();

  const res = await fetch(url, {
    method,
    headers,
    body,
    cache: "no-store",
    redirect: "manual",
  });

  const resHeaders = new Headers(res.headers);
  resHeaders.delete("transfer-encoding");

  return new Response(res.body, { status: res.status, headers: resHeaders });
}

export async function GET(req: NextRequest, ctx: { params: Promise<{ path: string[] }> }) {
  const params = await ctx.params;
  return proxyRequest(req, params?.path ?? []);
}

export async function POST(req: NextRequest, ctx: { params: Promise<{ path: string[] }> }) {
  const params = await ctx.params;
  return proxyRequest(req, params?.path ?? []);
}

export async function PUT(req: NextRequest, ctx: { params: Promise<{ path: string[] }> }) {
  const params = await ctx.params;
  return proxyRequest(req, params?.path ?? []);
}

export async function PATCH(req: NextRequest, ctx: { params: Promise<{ path: string[] }> }) {
  const params = await ctx.params;
  return proxyRequest(req, params?.path ?? []);
}

export async function DELETE(req: NextRequest, ctx: { params: Promise<{ path: string[] }> }) {
  const params = await ctx.params;
  return proxyRequest(req, params?.path ?? []);
}
