# patcher/ — gated experiment, not the product

the product is the standalone companion app in `../ui/` (see
`../docs/decisions/d1-architecture.md`). this folder is reserved for the one
throwaway probe described in d1's test plan: a merged, code-unmodified,
re-signed build of the user's own 7.0.3 apk set, used once on a test device
to find out whether apple enforces play-integrity verdicts server-side.

rules for anything that ever lands here:

- it only ever runs on files the user supplies locally (`../input/`, gitignored)
- it never modifies drm, auth, entitlement or native code — packaging only
- its output goes to `../dist/` (gitignored) and is never published
- expected input sha-256 (7.0.3, versionCode 1626):
  - base.apk `d56b8cfbda542474e77bdc3d7f7a037714e143a27107123fda824ab352541518`
  - split_config.arm64_v8a.apk `ca704a7049fbb0410f392500608350cd2e7fac1417b409974b6cbc3d0e5d01dd`
  - split_config.xxhdpi.apk `4f81c5d81131e99caadf92da1ff647fb78432c44fd2eabf31eb05a462ad9897e`

no probe script ships in v1 — the companion made it unnecessary. if the
probe is ever run, the script and its results get documented here.
