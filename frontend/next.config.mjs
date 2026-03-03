import path from "node:path";
import { fileURLToPath } from "node:url";
const __filename = fileURLToPath(import.meta.url);
const __dirname = path.dirname(__filename);

/** @type {import("next").NextConfig} */
const nextConfig = {
  reactStrictMode: true,
  eslint: {
    ignoreDuringBuilds: true,
  },
  images: { domains: ["i.ytimg.com", "static-akam.akamaized.net"] },
  webpack: (config) => {
    config.resolve.alias["@"] = path.resolve(__dirname);
    return config;
  },
  async headers() {
    return [{ source: "/(.*)", headers: [{ key: "X-DNS-Prefetch-Control", value: "on" }] }];
  }
};
export default nextConfig;