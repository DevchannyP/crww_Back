import type { DriverSchema } from "@/models/dto";
export const DRIVER_CATALOG: DriverSchema[] = [
  {
    $id: "driver.reddit",
    name: "Reddit",
    auth: {
      type: "oauth2",
      flows: ["web", "installed_app_pkce"],
      scopesPreset: ["identity"],
      authorizeUrl: "https://www.reddit.com/api/v1/authorize",
      tokenUrl: "https://www.reddit.com/api/v1/access_token",
      apiBase: "https://oauth.reddit.com"
    },
    fields: [
      { key: "clientId", label: "Client ID", type: "text", required: true },
      { key: "clientSecret", label: "Client Secret", type: "password", required: true },
      { key: "redirectUri", label: "Redirect URI", type: "text", required: true }
    ],
    healthcheck: { recipe: [{ name: "WhoAmI", request: { method: "GET", url: "/api/v1/me" }, expect: { status: 200 } }] },
    test: { recipe: [{ name: "Scopes", request: { method: "GET", url: "https://www.reddit.com/api/v1/scopes" }, expect: { status: 200 } }] }
  },
  {
    $id: "driver.tiktok",
    name: "TikTok",
    auth: {
      type: "oauth2",
      flows: ["web"],
      scopesPreset: ["user.info.basic"],
      authorizeUrl: "https://www.tiktok.com/v2/auth/authorize/",
      tokenUrl: "https://open.tiktokapis.com/v2/oauth/token/",
      apiBase: "https://open.tiktokapis.com/v2"
    },
    fields: [
      { key: "clientKey", label: "Client Key", type: "text", required: true },
      { key: "clientSecret", label: "Client Secret", type: "password", required: true }
    ],
    healthcheck: { recipe: [{ name: "User Info", request: { method: "GET", url: "/user/info/?fields=open_id,display_name" }, expect: { status: 200 } }] },
    test: { recipe: [{ name: "Video List", request: { method: "GET", url: "/video/list/" }, expect: { status: 200 } }] }
  },
  {
    $id: "driver.youtube",
    name: "YouTube",
    auth: {
      type: "oauth2",
      flows: ["web", "installed_app_pkce"],
      scopesPreset: ["https://www.googleapis.com/auth/youtube.upload"],
      authorizeUrl: "https://accounts.google.com/o/oauth2/v2/auth",
      tokenUrl: "https://oauth2.googleapis.com/token",
      apiBase: "https://www.googleapis.com/youtube/v3"
    },
    fields: [
      { key: "clientId", label: "Client ID", type: "text", required: true },
      { key: "clientSecret", label: "Client Secret", type: "password", required: true },
      { key: "redirectUri", label: "Redirect URI", type: "text", required: true }
    ],
    healthcheck: { recipe: [{ name: "Channel Mine", request: { method: "GET", url: "/channels?part=id&mine=true" }, expect: { status: 200 } }] },
    test: {
      recipe: [{
        name: "Resumable Upload (Dry-run)",
        request: {
          method: "POST",
          url: "/videos?uploadType=resumable&part=snippet,status",
          headers: { "X-Upload-Content-Length": "0", "X-Upload-Content-Type": "video/*" },
          body: { snippet: { title: "[DRY-RUN] Connectivity Test" }, status: { privacyStatus: "private" } }
        },
        expect: { status: 200, headers: ["Location"] }
      }]
    }
  }
];