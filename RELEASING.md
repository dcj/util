<!--
SPDX-FileCopyrightText: 2026 Clark Communications Corporation
SPDX-License-Identifier: EPL-1.0
-->

# Releasing

Each library releases on its own. Work from its directory.

Land every change, update its `CHANGELOG.md` and the install coordinate in its `README.md`, set `:version` in its `build.clj` to the release version (no `-SNAPSHOT`), commit, then:

```bash
cd time
clojure -T:build tag
CLOJARS_PASSWORD="$CLOJARS_TOKEN_COM_DCJ" clojure -T:build release
```

`tag` tags HEAD. `release` runs `ci` (tests, jar, artifact checks) and then `deploy`. `CLOJARS_TOKEN_COM_DCJ` is the Clojars deploy token scoped to `com.dcj/*`; `deps-deploy` reads only `CLOJARS_PASSWORD`, so the token is passed inline.

Afterwards, push the branch and the tag, and publish the GitHub release from that version's CHANGELOG section:

```bash
git push github main && git push github util-time/v2.4.0
awk '/^## \[2.4.0\]/{f=1; next} /^## \[/{f=0} f' CHANGELOG.md > /tmp/notes.md
gh release create util-time/v2.4.0 --title "util-time 2.4.0" --notes-file /tmp/notes.md
```

## Tags are qualified by artifact

`util-time/v2.4.0`, not `v2.4.0`. Twenty libraries versioned independently will reuse the same number, and an unqualified tag can only belong to one of them. The unqualified `v2.0.0` through `v2.3.0` tags predate this convention and are `time`'s.

## Release order

A library that depends on a sibling needs that sibling on Clojars first, or installed locally with `clojure -T:build install`:

```
edn  ->  config
time ->  json
hier-set  ->  inet.data  ->  json
```

`hier-set` and `inet.data` are separate repositories in this family.

## What `ci` refuses

`ci` fails unless the jar carries `META-INF/LICENSE`, the CHANGELOG among its docs, a pom naming the description and url, and build provenance naming HEAD.

## What `deploy` refuses

`deploy` publishes whatever is in `target/` and does not build it. The jar's `build-provenance.edn` records the commit it was built from, and every check compares the artifact against HEAD.

| Refusal | Fix |
|---|---|
| version is a `-SNAPSHOT` | set a release version in `build.clj` |
| this library's directory has uncommitted tracked changes | commit or stash |
| `src/` or `resources/` holds an untracked or ignored file | remove it, or commit it; `ci` copies those directories whole |
| no tag `<artifact>/v<version>` | `clojure -T:build tag` |
| tag does not point at HEAD | tag the commit you are shipping |
| no build provenance in the jar | `clojure -T:build ci` |
| jar was built at another version or commit | `target/` is stale; run `ci` |
| jar was built from a dirty tree | commit, then run `ci` |
| `CLOJARS_PASSWORD` unset | pass the token as above |

`:force true` skips these checks.

The dirty-tree check is scoped to the library's own directory. A repository-wide check here would refuse every release, because work in any one sibling makes the tree dirty for all of them.

## Quality gates

`release` runs the tests. Run the rest from the repository root before tagging:

```bash
clj-kondo --lint $(ls -d */src */test 2>/dev/null)
markdownlint-cli2 --config ~/.markdownlint-cli2.jsonc 'README.md' 'RELEASING.md' '*/README.md' '*/CHANGELOG.md'
reuse lint
```

## What lands in the jar

Beyond the sources: the EPL 1.0 notice at `META-INF/LICENSE`; Markdown API docs and `CHANGELOG.md` under `docs/com.dcj/<artifact>/`; and build provenance at `META-INF/com.dcj/<artifact>/build-provenance.{edn,json}`.
