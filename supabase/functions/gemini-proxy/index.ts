const ALLOWED_MODELS = new Set([
  "gemini-3.5-flash-lite",
  "gemini-2.5-flash-lite",
  "gemini-2.5-flash",
  "gemini-2.0-flash",
]);

const DEFAULT_MODEL = "gemini-3.5-flash-lite";

const CORS_HEADERS: Record<string, string> = {
  "Access-Control-Allow-Origin": "*",
  "Access-Control-Allow-Methods": "POST, OPTIONS",
  "Access-Control-Allow-Headers": "authorization, x-client-info, apikey, content-type",
};

Deno.serve(async (req: Request): Promise<Response> => {
  if (req.method === "OPTIONS") {
    return new Response(null, { status: 204, headers: CORS_HEADERS });
  }

  if (req.method !== "POST") {
    return new Response(
      JSON.stringify({ error: { message: "Method not allowed. Use POST." } }),
      {
        status: 405,
        headers: { ...CORS_HEADERS, "Content-Type": "application/json; charset=utf-8" },
      },
    );
  }

  const geminiApiKey = Deno.env.get("GEMINI_API_KEY")?.trim();
  if (!geminiApiKey) {
    return new Response(
      JSON.stringify({ error: { message: "GEMINI_API_KEY is not configured on the server." } }),
      {
        status: 500,
        headers: { ...CORS_HEADERS, "Content-Type": "application/json; charset=utf-8" },
      },
    );
  }

  let body: { model?: unknown; stream?: unknown; payload?: unknown };
  try {
    body = await req.json();
  } catch {
    return new Response(
      JSON.stringify({ error: { message: "Invalid JSON request body." } }),
      {
        status: 400,
        headers: { ...CORS_HEADERS, "Content-Type": "application/json; charset=utf-8" },
      },
    );
  }

  const requestedModel = typeof body.model === "string" && body.model.trim()
    ? body.model.trim()
    : DEFAULT_MODEL;
  if (!ALLOWED_MODELS.has(requestedModel)) {
    return new Response(
      JSON.stringify({ error: { message: `Model '${requestedModel}' is not allowed.` } }),
      {
        status: 400,
        headers: { ...CORS_HEADERS, "Content-Type": "application/json; charset=utf-8" },
      },
    );
  }

  if (!body.payload || typeof body.payload !== "object" || Array.isArray(body.payload)) {
    return new Response(
      JSON.stringify({ error: { message: "Missing or invalid 'payload' object." } }),
      {
        status: 400,
        headers: { ...CORS_HEADERS, "Content-Type": "application/json; charset=utf-8" },
      },
    );
  }

  const isStream = body.stream === true;
  const action = isStream ? "streamGenerateContent?alt=sse" : "generateContent";
  const upstreamUrl = `https://generativelanguage.googleapis.com/v1beta/models/${requestedModel}:${action}`;

  try {
    const upstream = await fetch(upstreamUrl, {
      method: "POST",
      headers: {
        "Content-Type": "application/json; charset=UTF-8",
        "x-goog-api-key": geminiApiKey,
        ...(isStream ? { Accept: "text/event-stream" } : {}),
      },
      body: JSON.stringify(body.payload),
    });

    if (isStream) {
      if (!upstream.ok) {
        const errText = await upstream.text();
        return new Response(errText, {
          status: upstream.status,
          headers: { ...CORS_HEADERS, "Content-Type": "application/json; charset=utf-8" },
        });
      }
      return new Response(upstream.body, {
        status: upstream.status,
        headers: {
          ...CORS_HEADERS,
          "Content-Type": "text/event-stream; charset=utf-8",
          "Cache-Control": "no-cache",
        },
      });
    }

    const responseText = await upstream.text();
    return new Response(responseText, {
      status: upstream.status,
      headers: {
        ...CORS_HEADERS,
        "Content-Type": upstream.headers.get("Content-Type") ?? "application/json; charset=utf-8",
      },
    });
  } catch (err) {
    const msg = err instanceof Error ? err.message : "Upstream Gemini request failed.";
    return new Response(
      JSON.stringify({ error: { message: msg } }),
      {
        status: 502,
        headers: { ...CORS_HEADERS, "Content-Type": "application/json; charset=utf-8" },
      },
    );
  }
});
