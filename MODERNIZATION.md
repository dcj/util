# Bringing this repository up to standard

State as of 2026-12-07, written for whoever picks the work up, by the session that migrated `time`.

## Two published artifacts depend on an unmerged branch

`com.dcj.util/time` 2.1.0 and 2.2.0 are published on `acn-releases`, and the tags `v2.1.0` and `v2.2.0` point at commits that exist only on `feature/update-deps`. `org.aircraft-noise/definitions` pins 2.1.0, and `swim-data` is pinning 2.2.0.

`acn-releases` accepts a re-deploy of an existing release and replaces it silently, unlike Clojars, so a version there is not immutable and the git tag is the only thing tying a published artifact to the source it was built from. Rewriting or discarding that branch therefore orphans both artifacts rather than merely losing history.

So the branch is preserved or fast-forwarded, not rebuilt. Both tags are pushed, which they were not until today: 2.1.0 had been published from a commit that existed on one laptop.

## Branch state

`feature/update-deps` is seven commits over `develop`, spanning 2026-11-29 to 2026-12-07, and is a clean fast-forward: `develop` holds nothing it lacks. It touches `time`, `json` and `http`.

Local branches are `master`, `develop` and `feature/update-deps`. The remote carries `develop`, which is its default, plus `feature/update-deps` and `feature/convert-fixes`. There is no `main`.

## `time` is the template

It is the one library converted: `deps.edn`, `build.clj`, `tests.edn`, and the Leiningen `project.clj` moved aside into `OLD/`. Its `build.clj` carries `test`, `ci`, `install`, `tag` and `deploy`.

Two things in that `build.clj` were learned the hard way and are worth carrying to every sibling.

The dirty-tree check is scoped to the library's own directory. A repository-wide check in a repository of this many siblings would refuse every release, because work in any one library makes the tree dirty for all of them.

`deploy` refuses a release whose tag does not point at HEAD, and `tag` refuses to move a tag that already points elsewhere. Those two guards are what make a published artifact traceable given that the repository it goes to is mutable.

## Inventory

Counted 2026-12-07, and the point of the count is that it should shrink.

| | |
|---|---|
| directories | 21, of which `resources` and `target` are not libraries |
| converted to `deps.edn` | `time` |
| still on Leiningen | 19 |
| modified on the branch without being converted | `json`, `http` |

## One loose end

The commit that added `zdt/same-time?` also added a `stringify` function to `http/src/util/http.clj` behind a `#_`, so it is reader-discarded and inert. Its commit message does not mention it.
