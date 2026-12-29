# 05 · Publish art and footage once

## Why

A new clip should reach its attack through one import. A text correction should never re-encode a painting. See [the design, §§11–14](../website-design.md).

## Where it lives

Own `site/media/manifest.json`, `site/media/README.md`, `site/tools/media/{add,derive,migrate,verify}.ts`, `site/src/features/media/` with `entry.ts`, `schema.ts`, `resolve.ts`, `Picture.astro`, `Footage.astro`, `media.css`, `fallback.ts` and `site/checks/media.mjs`. Inspect `wiki/clips/`, `wiki/clips.mjs`, `wiki/lib/{clips,site}.mjs`, `wiki/biome-pictures.mjs` and `testbed/film/wiki.py`. Reuse 00’s clip records, checksums, stale detection and problem reporting. Leave today's publishing inputs intact.

## Build

1. Freeze the manifest schema and resolver with 00. A versioned record binds a stable subject ID and optional attack or phase ID to a role and description of what it shows, rights/source note, spoiler classification, alternative text, normalized focal point and variants. Each variant has role, address, SHA-256, byte count, MIME type, pixel dimensions and applicable duration, crop, layer order, poster ID and source hash. Record the recipe version. Validate uniqueness, references, type, dimensions, focal bounds and hashes. Only the resolver behind getSite() supplies permitted variant URLs, sizes, fallback and availability to components.
2. Plan an owner-selected object store behind a CDN (R2 is a candidate). Keep masters private, deliver derivatives by immutable content-addressed URLs, set correct MIME, cache headers, byte ranges and suitable CORS for inspection. Keep write credentials out of builds and browsers. Until provisioned use ignored local files and the existing wiki-clips release through the same manifest. Never publish local paths or commit heavy files. Document commands for local import, dry run, verification, upload and rollback.
3. At **ingest** use Sharp for focal crops in AVIF and WebP at multiple widths, 16:9 desktop, 21:9 wide, approved 4:5 or 9:16 mobile, 2:3 portraits and 1:1 WebP thumbs. Preserve supplied transparent layers and their registration. Accept owner compositions over automatic crops. Use FFmpeg for WebM/MP4 and WebP posters. Do not upscale, paint missing layers or burn in titles. Only Aveline has supplied splash art. Generate a review sheet outside git. Reuse identical source and recipe results.
4. Verify uploads against bytes and digest **before** committing sorted manifest changes. Fail ingest and build for hero selections totaling 500,000 bytes or more on mobile or 1,000,000 or more on desktop, including initially visible layers. Keep existing clip stills at most 60 KB. Check declared budgets offline on every build and actual bytes at import and release verification. No bulk CDN downloads or conversion in routine builds.
5. Migrate by clip ID, preserving tier paths, still-only entries, source fingerprints, dates and stale warnings. Compare each released asset to its recorded sha256, copy to storage, verify playback and poster, then replace its address. Keep release assets and old stills available for the live wiki and rollback. Re-run safely, report missing assets and preserve working addresses after interrupted transfers. Document adding subsequent filmed clips in the same change as their descriptors.
6. Resolve visibility **first**. Return a neutral silhouette for unannounced encounters without exposing metadata or fetching assets. Otherwise offer the full art-to-model switch for both, a themed poster opening into 3D for model alone, illustration for art alone, a playable animation when gameplay is absent, and ornament with readable mechanics for writing alone. Treat the animation choice independently of the opening. Avoid empty controls and broken image boxes. Reserve dimensions and load only the chosen responsive source. Keep a still or text after a network error.

## Import contract

Document one record per role and owner key in the git manifest. Use `version`, `subjectId`, optional `attackId` and `phaseId`, `role`, `description`, `source`, `visibility`, `alt`, `focalPoint` as [x, y] from top left and `variants`. Use `url`, `sha256`, `bytes`, `mime`, `width`, `height`, `sourceHash`, `recipeVersion` and applicable `durationMs`, `crop`, `layerOrder` and `posterId` per variant. Keep absent fields distinct from empty strings. Point an asset to its existing clip ID for provenance. Resolve local or release addresses through an adapter before generating public markup.

Support a dry run such as `node site/tools/media/add.ts --subject aveline --role splash --input <local-file> --metadata <reviewed-json> --dry-run`. Show the chosen crops, byte totals and manifest diff. Require an explicit destination for writes. Keep 05 the only manifest writer while agents build pages. Queue additions by stable ID and check again against the latest manifest before merging.

## Islands

Picture, Footage markup, native playback controls and fallback compositions are static, 0 KB each. Error handling hydrates on view up to 2 KB gzip. Video uses a poster and preload none until requested. 09 supplies the deferred viewer.

## Done when

- [ ] `npm --prefix site run verify` exercises all six states, a denied request, stale and missing clips, a wrong hash, an oversized layer set and idempotent import. A text-only rebuild runs without Sharp or FFmpeg processing. Verify identical IDs before and after a storage migration and a manifest revert.
- [ ] Inspect and attach Aveline’s desktop, ultrawide, phone, portrait and thumbnail crops beside each fallback on desktop and phone. Check scythe, room for type, poster match and that a veiled subject produces no identifying requests.
