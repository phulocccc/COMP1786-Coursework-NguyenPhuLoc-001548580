# Event Manager Cloud

Private cloud API and device pairing page for the Java Admin and Flutter User apps.
Owner: Nguyễn Phú Lộc — 001548580. Hosting uses Sites and Cloudflare D1.

Routes:
- GET /api/events: read the uploaded catalogue using paired service access.
- PUT /api/sync: replace one Admin installation snapshot; requires a separate X-Admin-Token.
- GET /api/pairing: requires a signed-in browser identity; service access alone is rejected.

D1 migrations are schema-only and located in drizzle/. One atomic snapshot contains each installation’s
events and linked sessions. Higher revisions replace older snapshots, including edits and deletions.
Native devices store their credentials in private application preferences. Credentials are runtime
secrets and are absent from this source package.

Runtime secret names: PAIRING_SERVICE_TOKEN and UPLOAD_TOKEN. Values are configured in hosting.
Do not regenerate or expose access tokens merely to inspect the project.

The tracked .openai/hosting.json retains the existing project identity; reuse it when updating this
service. Do not create a second Site for the same source. Development requires Node 22 or later.
Use the Sites project build and publication helpers for deployment; see the included package.json.

The cloud page remains private. Sign in with the owning ChatGPT account to copy setup values for
new phones. Do not include those values in coursework screenshots or submitted source.
