# Art and footage

Only 05 writes manifest.json during parallel work. Queue additions by record key,
attack and phase, role and layer order. Rebase before ingest and review the
sorted diff again before merge. Keep originals, approval notes and credentials
outside the repository. Local objects, recipe cache and review sheets live
under ignored build/. Only explicitly referenced derivatives are staged.

## Import

Use Node 24 or later from the repository root with site dependencies installed.
Prepare the latest catalog first. Keep the metadata JSON outside git.

```sh
node site/scripts/prepare.mjs --data-only
node site/tools/media/add.ts --subject aveline --role splash --input "$MASTER" --metadata "$META" --dry-run
node site/tools/media/add.ts --subject aveline --role splash --input "$MASTER" --metadata "$META" --destination local
node site/tools/media/verify.ts
npm --prefix site run verify
```

A dry run builds the ignored cache and build/review/media-sheet.png, prints
crops, transfer ceilings and removed/added records, and leaves the manifest
and remote store alone. Review the phone framing with the owner before
publication. The local Aveline review uses this metadata.

```json
{
  "description": "Aveline before the burning throne",
  "source": "Owner-supplied Aveline illustration for the Bestiary",
  "visibility": "blind",
  "alt": "Aveline holds a scythe and reaches forward with a burning claw.",
  "focalPoint": [0.54, 0.23],
  "focus": {"mobile": [0.45, 0.24], "portrait": [0.48, 0.24]},
  "mobile": "4:5"
}
```

Use a full record key for other kinds. A bare ID means boss. Supply a
normalized focal point measured from top left. Choose 4:5 or 9:16 on mobile.
Optional focus overrides use desktop, wide, mobile, portrait and thumb keys.
Use compositions with the same keys and private input filenames to supply
owner-framed replacements. Export upright masters. Import each transparent
layer with --role layer and positive layerOrder, the same canvas, crop settings
and compositions as the base. Higher numbers paint last. Never synthesize
missing layers. A new recipeVersion in derive.ts invalidates conversion cache.
Description and alt edits leave recipe keys alone.

For new footage use --role footage, a movie input, optional attackId and
phaseId from the current catalog and clipId for an existing clip. Set FFMPEG
to the executable if it is outside PATH. Ingest decodes the outputs and
creates a first-frame WebP and muted VP9 WebM and H.264 MP4. Inspect the
poster against playback and check the actual target attack before merging.

## Manifest and page contract

Each array entry has version 1, subjectId, optional attackId, phaseId and
clipId, role, description, source (including permission), visibility (blind,
guided or complete), alt, focalPoint and variants. Omit absent fields.
A variant has role, url, sha256, bytes, mime, width, height, sourceHash and
recipeVersion. Art crop is [left, top, width, height] in source pixels.
Videos carry durationMs and posterId equal to the matching poster digest.
The hero limit sums the largest possible choice of each registered layer
and the base, separately for mobile, desktop and wide. Equality fails at
500000 and 1000000 bytes. A poster can use at most 60000 bytes.

Select the media slot with the projected record as in site/contracts.md.
Pass projection.media[record.key] and role hero, mobile, desktop, wide,
portrait, thumb, model, footage or poster. The slot supplies the view client.
For a veil use the hidden state with an empty variant array. Hero loads
eagerly and other pictures lazily. Pass sizes directly to Picture for
narrower cards. The caller supplies the heading, mechanics and themed
--media-rim and --media-glow. Stage owns the switch and model anchor.
For an attack use attackMedia(media, attack.id) from resolve.ts. A video
takes precedence over a demonstration. Pass the permitted model and
animation IDs in demonstrations to 09 on intent. Footage accepts clipId,
attackId or phaseId to disambiguate multiple recordings. Wrap direct uses
in the same view island. Do not serialize the media map.

Until 00 supports level-specific maps, media is resolved at the lowest
allowed level of each entry. More restrictive additions stay withheld.
The shared catalog keeps all original clip provenance and dates. Use the
media slot for presentation so oversized or missing originals fall back safely.

## Release migration

Keep filming and stamping as described in wiki/README.md. Add the descriptor
and still to the same change, keep its original tier path, upload the
versioned movie to wiki-clips and retain every old release object. The
catalog adapter inherits these records by slash-separated ID. The optional
clip role at subjectId clip:<id> overrides storage for all its consumers.
No second copy of source lists, dates or stale flags needs maintenance.

```sh
node wiki/clips.mjs fetch
node site/scripts/prepare.mjs --data-only
node site/tools/media/migrate.ts --oversized --destination local
node site/tools/media/migrate.ts --id sword/combo --dry-run
node site/tools/media/migrate.ts --id sword/combo --destination local
node site/tools/media/verify.ts
```

Fetch only in an authorized release workspace. For offline work use already
verified files under build/wiki-clips. Omit --id for the full transfer.
--oversized prepares only the legacy poster corrections. Missing releases
abort the batch with IDs. Fetch again and retry. Old addresses stay usable
until every copy passes. On a clean checkout missing local art falls back
to the projected model or ornament. Missing movies retain their still.

## Publication and rollback

The owner selects storage and CDN. R2 is one candidate. Use separate private
master storage and a write-restricted derivative bucket. On an authorized
publishing machine mount the derivative prefix with the provider's tool,
set the public HTTPS prefix, and replace --destination local on either
import command with the following options.

```sh
--destination "$MOUNT" --cdn "$PUBLIC_PREFIX"
```

Set Content-Type by extension (image/avif, image/webp, video/webm, video/mp4),
Cache-Control public, max-age=31536000, immutable and Accept-Ranges bytes.
Allow GET and HEAD from the deployed site and approved preview origins,
allow Range, expose Content-Length, Content-Range and Accept-Ranges, and
test for 206 responses. Keep write credentials off build hosts and browsers.
Upload reads back the mounted bytes and the public URL before atomically
renaming the manifest. Verify all public bytes with verify.ts at release.
Routine builds validate declarations offline and never encode or fetch CDN
objects. Confirm no local: references remain for production. After an
interrupted writer inspect any manifest.json.pending, confirm no active
writer, remove only that pending file and retry. To roll back, restore the
previous manifest revision, run verify.ts and rebuild. Retain all objects
needed by deployed revisions and the live wiki.
