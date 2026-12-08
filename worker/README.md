# VectorAI Gemini proxy

This Cloudflare Worker keeps the Gemini API key on the server. Never put the key in the Android project, APK, GitHub source, or chat messages.

## Deploy

1. Create/sign in to a Cloudflare account.
2. Install Node.js on a computer, then install Wrangler:
   `npm install -g wrangler`
3. From this `worker` directory, sign in:
   `wrangler login`
4. Add the Gemini key as an encrypted Worker secret:
   `wrangler secret put GEMINI_API_KEY`
   Paste the key into the terminal prompt. Do not put it in a command, file, or GitHub commit.
5. Deploy:
   `wrangler deploy`

Wrangler prints a URL similar to:
`https://vectorai-gemini-proxy.<your-subdomain>.workers.dev`

The chat endpoint is that URL plus `/chat`.

## Connect the Android app

In `app/src/main/java/com/leemon41k/vectorai/ChatViewModel.kt`, replace the placeholder `API_URL` with the full endpoint, for example:

`https://vectorai-gemini-proxy.<your-subdomain>.workers.dev/chat`

Then commit and build the Android app.

## Notes

- The Worker defaults to `gemini-3.5-flash-lite` (configured in `worker/src/index.js`). This is a lightweight model intended for lower-latency, cost-conscious requests. Check current model availability and pricing in Google AI Studio before enabling paid usage.
- The Worker validates request size and message count.
- The Worker does not log prompts or API keys.
- The endpoint is publicly reachable. The API key remains private, but a public endpoint can still be abused to consume your Gemini quota. Before distributing VectorAI widely, add server-side per-user authentication and rate limiting, and set a spending/quota alert in Google AI Studio/Google Cloud.
- Gemini requests require internet access. The compact local knowledge base remains bundled in VectorAI and is added to relevant prompts.
