NEBULA AI 4.1.0 — Supabase Storage migration patch

This patch replaces the Cloudflare R2 file-object calls in the Worker with Supabase Storage REST calls.

Files to replace in your GitHub repository:
- worker/src/index.js
- worker/wrangler.toml

Supabase requirements:
- Create a PRIVATE Storage bucket named: nebula-files
- Keep SUPABASE_URL and SUPABASE_SERVICE_ROLE_KEY as Cloudflare Worker secrets.
- Do not put the service-role key in Android, GitHub source files, or frontend config.

The Worker uses SUPABASE_STORAGE_BUCKET = "nebula-files" from wrangler.toml.

Important size note:
- This patch deliberately keeps the existing 5 MB application limit (MAX_FILE_BYTES).
- Your Supabase bucket's 50 MB maximum is only the storage-side ceiling; it does not raise the Android/Worker 5 MB limit.
- Do not raise the application limit to 50 MB until the Android upload request/body handling has also been upgraded and tested.

After committing both files, redeploy the Worker (GitHub Actions workflow or `npx wrangler deploy` from the worker directory).
