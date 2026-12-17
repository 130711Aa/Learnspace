const UNSPLASH_API_BASE = "https://api.unsplash.com";

const CORS_HEADERS: Record<string, string> = {
  "Access-Control-Allow-Origin": "*",
  "Access-Control-Allow-Methods": "POST, OPTIONS",
  "Access-Control-Allow-Headers": "authorization, x-client-info, apikey, content-type",
};

function jsonResponse(body: unknown, status = 200): Response {
  return new Response(JSON.stringify(body), {
    status,
    headers: { ...CORS_HEADERS, "Content-Type": "application/json; charset=utf-8" },
  });
}

interface UnsplashPhotoRaw {
  id: string;
  color?: string | null;
  alt_description?: string | null;
  description?: string | null;
  urls?: {
    small?: string;
    regular?: string;
  };
  links?: {
    download_location?: string;
    html?: string;
  };
  user?: {
    name?: string;
    links?: {
      html?: string;
    };
  };
}

function mapPhoto(p: UnsplashPhotoRaw) {
  return {
    id: p.id,
    color: p.color ?? null,
    description: p.alt_description ?? p.description ?? "",
    thumbUrl: p.urls?.small ?? "",
    regularUrl: p.urls?.regular ?? "",
    downloadLocation: p.links?.download_location ?? "",
    photoUrl: p.links?.html ?? "",
    photographerName: p.user?.name ?? "Unsplash",
    photographerUrl: p.user?.links?.html ?? "https://unsplash.com",
  };
}

Deno.serve(async (req: Request): Promise<Response> => {
  if (req.method === "OPTIONS") {
    return new Response(null, { status: 204, headers: CORS_HEADERS });
  }

  if (req.method !== "POST") {
    return jsonResponse({ error: { message: "Method not allowed. Use POST." } }, 405);
  }

  const accessKey = Deno.env.get("UNSPLASH_ACCESS_KEY")?.trim();
  if (!accessKey) {
    return jsonResponse(
      { error: { message: "UNSPLASH_ACCESS_KEY is not configured on the server." } },
      500,
    );
  }

  let body: {
    action?: unknown;
    query?: unknown;
    page?: unknown;
    perPage?: unknown;
    orientation?: unknown;
    downloadLocation?: unknown;
  };

  try {
    body = await req.json();
  } catch {
    return jsonResponse({ error: { message: "Invalid JSON request body." } }, 400);
  }

  const action = typeof body.action === "string" ? body.action.trim() : "search";
  const page = typeof body.page === "number" && body.page >= 1 ? Math.floor(body.page) : 1;
  const perPage = typeof body.perPage === "number"
    ? Math.min(30, Math.max(1, Math.floor(body.perPage)))
    : 18;
  const orientation = body.orientation === "landscape" || body.orientation === "squarish"
    ? body.orientation
    : "portrait";

  const authHeaders = {
    "Authorization": `Client-ID ${accessKey}`,
    "Accept-Version": "v1",
  };

  try {
    if (action === "track_download") {
      const dl = typeof body.downloadLocation === "string" ? body.downloadLocation.trim() : "";
      if (!dl.startsWith(`${UNSPLASH_API_BASE}/photos/`)) {
        return jsonResponse({ error: { message: "Invalid downloadLocation URL." } }, 400);
      }
      const res = await fetch(dl, { headers: authHeaders });
      return jsonResponse({ ok: res.ok }, res.ok ? 200 : res.status);
    }

    if (action === "featured") {
      const url = new URL(`${UNSPLASH_API_BASE}/search/photos`);
      url.searchParams.set("query", "minimalist aesthetic texture architecture");
      url.searchParams.set("orientation", orientation);
      url.searchParams.set("page", String(page));
      url.searchParams.set("per_page", String(perPage));
      url.searchParams.set("content_filter", "high");

      const res = await fetch(url.toString(), { headers: authHeaders });
      const data = await res.json();
      if (!res.ok) {
        return jsonResponse({ error: data }, res.status);
      }
      const photos = Array.isArray(data.results) ? data.results.map(mapPhoto) : [];
      return jsonResponse({
        total: data.total ?? photos.length,
        totalPages: data.total_pages ?? 1,
        photos,
      });
    }

    // Default: search
    const query = typeof body.query === "string" ? body.query.trim() : "";
    if (!query) {
      return jsonResponse({ error: { message: "Missing 'query' parameter." } }, 400);
    }

    const url = new URL(`${UNSPLASH_API_BASE}/search/photos`);
    url.searchParams.set("query", query);
    url.searchParams.set("orientation", orientation);
    url.searchParams.set("page", String(page));
    url.searchParams.set("per_page", String(perPage));
    url.searchParams.set("content_filter", "high");

    const res = await fetch(url.toString(), { headers: authHeaders });
    const data = await res.json();
    if (!res.ok) {
      return jsonResponse({ error: data }, res.status);
    }
    const photos = Array.isArray(data.results) ? data.results.map(mapPhoto) : [];
    return jsonResponse({
      total: data.total ?? photos.length,
      totalPages: data.total_pages ?? 1,
      photos,
    });
  } catch (err) {
    return jsonResponse(
      { error: { message: err instanceof Error ? err.message : "Upstream Unsplash error." } },
      502,
    );
  }
});
