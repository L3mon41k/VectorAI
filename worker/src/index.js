const DEFAULT_MODEL = "gemini-3.5-flash-lite";
const MAX_MESSAGES = 20;
const MAX_MESSAGE_CHARS = 12000;
const MAX_TOTAL_CHARS = 30000;

function json(data, status = 200) {
  return new Response(JSON.stringify(data), {
    status,
    headers: {
      "content-type": "application/json; charset=utf-8",
      "cache-control": "no-store",
      "access-control-allow-origin": "*",
      "access-control-allow-methods": "POST, OPTIONS",
      "access-control-allow-headers": "Content-Type",
    },
  });
}

export default {
  async fetch(request, env) {
    const url = new URL(request.url);

    if (request.method === "OPTIONS") {
      return new Response(null, {
        status: 204,
        headers: {
          "access-control-allow-origin": "*",
          "access-control-allow-methods": "POST, OPTIONS",
          "access-control-allow-headers": "Content-Type",
          "access-control-max-age": "86400",
        },
      });
    }

    if (url.pathname !== "/chat") return json({ error: "Not found." }, 404);
    if (request.method !== "POST") return json({ error: "Method not allowed." }, 405);
    if (!env.GEMINI_API_KEY) return json({ error: "Gemini API key is not configured on the server." }, 503);

    let input;
    try {
      input = await request.json();
    } catch {
      return json({ error: "Request body must be valid JSON." }, 400);
    }

    if (!Array.isArray(input.messages) || input.messages.length === 0 || input.messages.length > MAX_MESSAGES) {
      return json({ error: "Send between 1 and 20 conversation messages." }, 400);
    }

    let totalChars = 0;
    const contents = [];
    for (const item of input.messages) {
      if (!item || !["user", "model"].includes(item.role) || typeof item.content !== "string") {
        return json({ error: "Invalid conversation message." }, 400);
      }
      const content = item.content.trim();
      if (!content || content.length > MAX_MESSAGE_CHARS) {
        return json({ error: "A message is empty or too long." }, 400);
      }
      totalChars += content.length;
      contents.push({ role: item.role, parts: [{ text: content }] });
    }

    if (totalChars > MAX_TOTAL_CHARS) {
      return json({ error: "Conversation is too long. Start a new chat." }, 413);
    }

    const systemInstruction = typeof input.systemInstruction === "string"
      ? input.systemInstruction.slice(0, 18000)
      : "You are VectorAI, a helpful assistant.";

    const generationConfig = {
      temperature: Number.isFinite(input.temperature)
        ? Math.min(1, Math.max(0, input.temperature))
        : 0.7,
      maxOutputTokens: Number.isInteger(input.maxOutputTokens)
        ? Math.min(4096, Math.max(128, input.maxOutputTokens))
        : 2048,
    };

    let upstream;
    try {
      upstream = await fetch(
        `https://generativelanguage.googleapis.com/v1beta/models/${env.GEMINI_MODEL || DEFAULT_MODEL}:generateContent`,
        {
          method: "POST",
          headers: {
            "content-type": "application/json",
            "x-goog-api-key": env.GEMINI_API_KEY,
          },
          body: JSON.stringify({
            systemInstruction: { parts: [{ text: systemInstruction }] },
            contents,
            generationConfig,
          }),
        },
      );
    } catch {
      return json({ error: "Could not connect to Gemini. Please try again." }, 502);
    }

    const responseText = await upstream.text();
    let result;
    try {
      result = JSON.parse(responseText);
    } catch {
      return json({ error: "Gemini returned an unreadable response." }, 502);
    }

    if (!upstream.ok) {
      const message = result?.error?.message || `Gemini request failed (HTTP ${upstream.status}).`;
      return json({ error: message.slice(0, 500) }, upstream.status === 429 ? 429 : 502);
    }

    const text = (result?.candidates?.[0]?.content?.parts || [])
      .map((part) => typeof part.text === "string" ? part.text : "")
      .join("")
      .trim();

    if (!text) {
      const reason = result?.promptFeedback?.blockReason;
      return json({
        error: reason
          ? `Gemini could not process this request (${reason}).`
          : "Gemini returned an empty answer. Please try again.",
      }, 502);
    }

    return json({ text });
  },
};
