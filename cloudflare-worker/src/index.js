/**
 * Cgrkn's Cosmetics — Ultra-lightweight Cloudflare Worker + R2 Cosmetic Sync Backend.
 *
 * Storage layout inside a single R2 bucket (COSMETICS_BUCKET):
 *   - profiles/<uuid>.json        (~250 B per player; edge-cached for 20s, purged on PUT)
 *   - assets/skins/<sha256>.png   (content-addressed HD skin PNG up to 2048x2048; immutable 1-year edge cache)
 *   - assets/capes/<sha256>.png   (content-addressed custom HD cape PNG up to 2048x1024; immutable 1-year edge cache)
 */

const MAX_ASSET_BYTES = 16 * 1024 * 1024; // 16 MB hard ceiling
const UUID_REGEX = /^[0-9a-f]{8}-?[0-9a-f]{4}-?[0-9a-f]{4}-?[0-9a-f]{4}-?[0-9a-f]{12}$/i;
const SHA256_REGEX = /^[0-9a-f]{64}$/i;
const PNG_MAGIC = [0x89, 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a];

function normalizeUuid(raw) {
  const hex = String(raw || "").replace(/-/g, "").toLowerCase();
  if (hex.length !== 32 || !/^[0-9a-f]{32}$/.test(hex)) return null;
  return `${hex.slice(0, 8)}-${hex.slice(8, 12)}-${hex.slice(12, 16)}-${hex.slice(16, 20)}-${hex.slice(20)}`;
}

function jsonResponse(data, status = 200, extraHeaders = {}) {
  return new Response(JSON.stringify(data), {
    status,
    headers: {
      "Content-Type": "application/json; charset=utf-8",
      "Access-Control-Allow-Origin": "*",
      ...extraHeaders,
    },
  });
}

async function sha256Hex(buffer) {
  const digest = await crypto.subtle.digest("SHA-256", buffer);
  return [...new Uint8Array(digest)].map((b) => b.toString(16).padStart(2, "0")).join("");
}

function isPowerOfTwo(n) {
  return n > 0 && (n & (n - 1)) === 0;
}

function validatePngHeader(bytes, kind) {
  if (bytes.byteLength < 24) return "File too small for PNG header.";
  if (bytes.byteLength > MAX_ASSET_BYTES) return "PNG exceeds 16 MB limit.";
  for (let i = 0; i < PNG_MAGIC.length; i++) {
    if (bytes[i] !== PNG_MAGIC[i]) return "Invalid PNG signature.";
  }
  if (bytes[12] !== 0x49 || bytes[13] !== 0x48 || bytes[14] !== 0x44 || bytes[15] !== 0x52) {
    return "Missing PNG IHDR chunk.";
  }
  const view = new DataView(bytes.buffer, bytes.byteOffset, bytes.byteLength);
  const width = view.getInt32(16, false);
  const height = view.getInt32(20, false);

  if (kind === "skins" || kind === "companions") {
    if (width !== height || width < 64 || width > 2048 || !isPowerOfTwo(width)) {
      return `Invalid HD skin/companion dimensions ${width}x${height} (expected square power-of-two 64..2048).`;
    }
  } else if (kind === "capes" || kind === "wings") {
    if (width < 22 || height < 17 || width > 2048 || height > 2048) {
      return `Invalid ${kind} dimensions ${width}x${height} (expected 22x17..2048x2048).`;
    }
  } else {
    return "Unknown asset kind.";
  }
  return null;
}

export default {
  async fetch(request, env, ctx) {
    const url = new URL(request.url);
    const path = url.pathname;
    const method = request.method.toUpperCase();

    if (method === "OPTIONS") {
      return new Response(null, {
        status: 204,
        headers: {
          "Access-Control-Allow-Origin": "*",
          "Access-Control-Allow-Methods": "GET, HEAD, POST, PUT, OPTIONS",
          "Access-Control-Allow-Headers": "Content-Type, X-Client-Token",
        },
      });
    }

    if (path === "/" || path === "/v1/health") {
      return jsonResponse({ ok: true, service: "cgrkns-cosmetics-r2-sync", version: 1 });
    }

    // 1) Batch Profile Lookup: POST /v1/profiles/batch
    if (path === "/v1/profiles/batch" && method === "POST") {
      let body;
      try {
        body = await request.json();
      } catch {
        return jsonResponse({ error: "Invalid JSON body" }, 400);
      }
      const rawUuids = Array.isArray(body?.uuids) ? body.uuids.slice(0, 64) : [];
      const profiles = {};

      await Promise.all(
        rawUuids.map(async (raw) => {
          if (!UUID_REGEX.test(String(raw))) return;
          const uuid = normalizeUuid(raw);
          if (!uuid) return;
          const obj = await env.COSMETICS_BUCKET.get(`profiles/${uuid}.json`);
          if (obj) {
            try {
              profiles[uuid] = await obj.json();
            } catch {
              // ignore malformed record
            }
          }
        })
      );

      return jsonResponse({ profiles });
    }

    // 2) Single Profile GET / PUT: /v1/profiles/:uuid
    const profileMatch = path.match(/^\/v1\/profiles\/([^/]+)$/);
    if (profileMatch) {
      const uuid = normalizeUuid(profileMatch[1]);
      if (!uuid) return jsonResponse({ error: "Invalid player UUID" }, 400);
      const r2Key = `profiles/${uuid}.json`;
      const cacheKey = new Request(`${url.origin}/v1/profiles/${uuid}`, { method: "GET" });

      if (method === "GET") {
        const cached = await caches.default.match(cacheKey);
        if (cached) return cached;

        const obj = await env.COSMETICS_BUCKET.get(r2Key);
        if (!obj) return jsonResponse({ error: "Not found" }, 404);

        const resp = new Response(obj.body, {
          status: 200,
          headers: {
            "Content-Type": "application/json; charset=utf-8",
            "Cache-Control": "public, max-age=20",
            "Access-Control-Allow-Origin": "*",
          },
        });
        ctx.waitUntil(caches.default.put(cacheKey, resp.clone()));
        return resp;
      }

      if (method === "PUT") {
        const clientToken = (request.headers.get("X-Client-Token") || "").trim();
        if (clientToken.length < 32) {
          return jsonResponse({ error: "Missing or invalid X-Client-Token" }, 401);
        }
        const tokenHash = await sha256Hex(new TextEncoder().encode(clientToken));

        const existingHead = await env.COSMETICS_BUCKET.head(r2Key);
        const existingOwnerHash = existingHead?.customMetadata?.ownerTokenHash;
        if (existingOwnerHash && existingOwnerHash !== tokenHash) {
          return jsonResponse({ error: "Token mismatch for this UUID" }, 403);
        }

        let payload;
        try {
          payload = await request.json();
        } catch {
          return jsonResponse({ error: "Invalid JSON payload" }, 400);
        }

        const sanitized = {
          uuid,
          username: String(payload?.username || "").slice(0, 32),
          modUser: true,
          slimModel: Boolean(payload?.slimModel),
          skinHash: SHA256_REGEX.test(String(payload?.skinHash || "")) ? String(payload.skinHash).toLowerCase() : "",
          capeType: ["none", "official", "custom"].includes(payload?.capeType) ? payload.capeType : "none",
          officialCapeId: String(payload?.officialCapeId || "").slice(0, 64),
          capeHash: SHA256_REGEX.test(String(payload?.capeHash || "")) ? String(payload.capeHash).toLowerCase() : "",
          wingId: String(payload?.wingId || "").slice(0, 128),
          wingColorRgb: Number.isFinite(Number(payload?.wingColorRgb)) ? (Number(payload.wingColorRgb) & 0xffffff) : 0x38b8ff,
          wingChroma: Boolean(payload?.wingChroma),
          wingScale: Number.isFinite(Number(payload?.wingScale)) ? Math.min(1.55, Math.max(0.6, Number(payload.wingScale))) : 1.0,
          wingTilt: Number.isFinite(Number(payload?.wingTilt)) ? Math.min(2.0, Math.max(0.0, Number(payload.wingTilt))) : 1.0,
          companionId: String(payload?.companionId || "").slice(0, 128),
          companionColorRgb: Number.isFinite(Number(payload?.companionColorRgb)) ? (Number(payload.companionColorRgb) & 0xffffff) : 0x38b8ff,
          companionChroma: Boolean(payload?.companionChroma),
          companionScale: Number.isFinite(Number(payload?.companionScale)) ? Math.min(1.55, Math.max(0.6, Number(payload.companionScale))) : 1.0,
          companionAnchor: ["right", "left", "orbit"].includes(payload?.companionAnchor) ? payload.companionAnchor : "right",
          updatedAt: Date.now(),
        };

        await env.COSMETICS_BUCKET.put(r2Key, JSON.stringify(sanitized), {
          httpMetadata: { contentType: "application/json; charset=utf-8" },
          customMetadata: { ownerTokenHash: tokenHash },
        });
        ctx.waitUntil(caches.default.delete(cacheKey));
        return jsonResponse({ ok: true, profile: sanitized });
      }
    }

    // 3) Content-Addressed PNG Assets (HEAD / GET / PUT): /v1/assets/:kind/:hash
    const assetMatch = path.match(/^\/v1\/assets\/(skins|capes|wings|companions)\/([0-9a-fA-F]{64})(?:\.png)?$/);
    if (assetMatch) {
      const kind = assetMatch[1];
      const hash = assetMatch[2].toLowerCase();
      const r2Key = `assets/${kind}/${hash}.png`;
      const cacheKey = new Request(`${url.origin}/v1/assets/${kind}/${hash}.png`, { method: "GET" });

      if (method === "HEAD") {
        const head = await env.COSMETICS_BUCKET.head(r2Key);
        return new Response(null, {
          status: head ? 200 : 404,
          headers: { "Access-Control-Allow-Origin": "*" },
        });
      }

      if (method === "GET") {
        const cached = await caches.default.match(cacheKey);
        if (cached) return cached;

        const obj = await env.COSMETICS_BUCKET.get(r2Key);
        if (!obj) return jsonResponse({ error: "Asset not found" }, 404);

        const resp = new Response(obj.body, {
          status: 200,
          headers: {
            "Content-Type": "image/png",
            "Cache-Control": "public, max-age=31536000, immutable",
            "Access-Control-Allow-Origin": "*",
          },
        });
        ctx.waitUntil(caches.default.put(cacheKey, resp.clone()));
        return resp;
      }

      if (method === "PUT") {
        const clientToken = (request.headers.get("X-Client-Token") || "").trim();
        if (clientToken.length < 32) {
          return jsonResponse({ error: "Missing X-Client-Token" }, 401);
        }

        const alreadyExists = await env.COSMETICS_BUCKET.head(r2Key);
        if (alreadyExists) {
          return jsonResponse({ ok: true, deduplicated: true, hash });
        }

        const arrayBuf = await request.arrayBuffer();
        const bytes = new Uint8Array(arrayBuf);
        const validationError = validatePngHeader(bytes, kind);
        if (validationError) {
          return jsonResponse({ error: validationError }, 400);
        }

        const actualHash = await sha256Hex(arrayBuf);
        if (actualHash !== hash) {
          return jsonResponse({ error: `SHA-256 mismatch (expected ${hash}, got ${actualHash})` }, 400);
        }

        await env.COSMETICS_BUCKET.put(r2Key, arrayBuf, {
          httpMetadata: {
            contentType: "image/png",
            cacheControl: "public, max-age=31536000, immutable",
          },
        });
        return jsonResponse({ ok: true, deduplicated: false, hash });
      }
    }

    return jsonResponse({ error: "Not found" }, 404);
  },
};
