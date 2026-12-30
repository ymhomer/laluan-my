# Signed cumulative patches

Build 37 introduces data updates for the GitHub distribution. The APK contains safe defaults and the verification key. Only the maintainer signs publications. Keep the private key offline and outside this repository. The public key in public.pub must match the pinned key in PatchPolicy.kt.

## Release checklist

1. Keep a reviewed English change record and update the device tests. For a combined release use the exact Android tag. For a patch-only release use a new tag such as `patch-b37-p002`. Do not change the Android build for a data-only release.
2. Prepare a complete UTF-8 JSON file named `LaluanMY-P002.lmpatch`. Start with the previous approved dataset. Increment its number for every change. The complete file is limited to 256 KiB. Check each supported build and release track. Test a direct jump from its defaults and a rollback.
3. Run the offline packaging helper. Replace the example paths with the local paths. Never put secret key data in arguments or Git.

```sh
python3 patches/package.py patches/LaluanMY-P002.lmpatch patch-b37-p002 37 37 \
  --key "$LOCAL_SIGNING_FILE" --output build/pack
python3 tests/audit_patch.py build/pack patch-b37-p002
```

4. Attach the patch, update.json and the binary update.sig to the same draft. An APK release also includes the signed APK. Optional delta metadata is signed inside update.json and binds the exact base and target digests. Use the name `build36-to-37.delta` for that pair. The delta contains a compact JSON span table, a newline and changed bytes. It can recreate the official APK locally. Build 36 itself downloads the complete APK.
5. Verify all uploaded sizes and digests before publication. Preserve existing tags and assets. Check the publication with both the previous and current update clients. The release audit workflow supports both kinds of release. When publishing via GITHUB_TOKEN, run the audit inside that workflow or dispatch it manually.
6. Include compatible data in the next APK defaults or issue a compatible signed pack. The client looks at up to eight recent signed entries from the first 100 releases. Keep one compatible cumulative patch in that window for each supported build.

## Data boundaries

The app verifies an ECDSA P-256 signature over the exact bytes of update.json, the repository release tag, app ID, schema, channel, build interval, sequence number, byte length and SHA-256. It restores the last verified backup if stored data cannot be read. A manual restore retains the high-water mark so that the same patch stays skipped. Settings store the two signed records and up to 12 local notes for each build.

- Toll lead distance is 300–1,500 m. Camera lead distance is 250–1,000 m. Matching tolerance is 5–15 m. Briefing duration is 3–6 s.
- The optional hidden list accepts up to 500 objects with an id such as n123 or r456 for a reviewed OSM node or enforcement relation. Verify map identifiers before publishing.
- Periods and accent select built-in layouts and colours. An optional labels object can replace only the forecast labels listed in PatchPolicy. Each entry contains five strings separated by pipes, in English, Malay, Simplified Chinese, Traditional Chinese and Tamil order.
- Optional fees must use the supported Class 1 MYR table schema and validity dates. Check the operator, official reference and class first.
- No executable files, scripts, service URLs, permissions or installation instructions are accepted as patch operations. A network error keeps the installed data. Map identifiers in a user-approved report can reveal the position of a road feature.

The signed fixture uses a test catalogue entry. Never publish the fixture manifest as a combined release. Sign the actual tag and assets.
