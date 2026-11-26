#!/usr/bin/env bash
set -euo pipefail

die() { printf 'Error: %s\n' "$*" >&2; exit 1; }
validate_tag() {
    [[ "${GITHUB_REF_NAME:-}" =~ ^v(0|[1-9][0-9]*)\.(0|[1-9][0-9]*)\.(0|[1-9][0-9]*)(-[0-9A-Za-z]+([.-][0-9A-Za-z]+)*)?$ ]] \
        || die 'Use a version tag such as v0.1.0 or v0.1.0-beta.1'
}

case "${1:-}" in
    prepare)
        [[ "${GITHUB_RUN_NUMBER:-}" =~ ^[1-9][0-9]{0,8}$ ]] || die 'Invalid workflow run number'
        version=''
        if [[ "${GITHUB_EVENT_NAME:-}" == push && "${GITHUB_REF_TYPE:-}" == tag ]]; then
            validate_tag
            # fetch-depth: 0 ensures this ref exists. Only sign commits already in main.
            git merge-base --is-ancestor "$GITHUB_SHA" origin/main \
                || die 'Release tag must point to a commit in main'
            version=${GITHUB_REF_NAME#v}
        elif [[ "${GITHUB_EVENT_NAME:-}" != workflow_dispatch || "${GITHUB_REF_NAME:-}" != main ]]; then
            die 'Only version tags and manual main builds are supported'
        fi
        # Existing development APK has code 2. Workflow run numbers increase across tags;
        # rerunning the same run preserves its version code.
        {
            printf 'RELEASE_VERSION_NAME=%s\n' "$version"
            printf 'RELEASE_VERSION_CODE=%s\n' "$((GITHUB_RUN_NUMBER + 2))"
        } >> "${GITHUB_ENV:?GITHUB_ENV is required}"
        ;;
    build)
        [[ "${RELEASE_VERSION_CODE:-}" =~ ^[1-9][0-9]*$ ]] || die 'Run prepare first'
        args=(--no-daemon testDebugUnitTest lintRelease assembleRelease
              "-PreleaseVersionCode=$RELEASE_VERSION_CODE")
        if [[ -n "${RELEASE_VERSION_NAME:-}" ]]; then
            args+=("-PreleaseVersionName=$RELEASE_VERSION_NAME")
        fi
        ./gradlew "${args[@]}"
        ;;
    publish)
        [[ "${GITHUB_EVENT_NAME:-}" == push && "${GITHUB_REF_TYPE:-}" == tag ]] \
            || die 'Publishing requires a pushed version tag'
        validate_tag
        repository=${GITHUB_REPOSITORY:?GITHUB_REPOSITORY is required}
        if gh release view "$GITHUB_REF_NAME" --repo "$repository" >/dev/null 2>&1; then
            die 'Release already exists; refusing to replace published assets'
        fi
        artifacts=$(mktemp -d "${RUNNER_TEMP:-${TMPDIR:-/tmp}}/quickunlock-publish.XXXXXX")
        trap 'rm -rf -- "$artifacts"' EXIT
        gh run download "${GITHUB_RUN_ID:?}" --repo "$repository" \
            --name "QuickUnlock-release-${GITHUB_SHA:?}" --dir "$artifacts"
        (cd -- "$artifacts" && sha256sum -c SHA256SUMS)
        flags=(--verify-tag --generate-notes --title "$GITHUB_REF_NAME")
        if [[ "$GITHUB_REF_NAME" == *-* ]]; then
            flags+=(--prerelease --latest=false)
        fi
        gh release create "$GITHUB_REF_NAME" --repo "$repository" "${flags[@]}" \
            "$artifacts/QuickUnlock-release.apk" "$artifacts/SHA256SUMS" "$artifacts/signature.txt"
        ;;
    *)
        printf 'Usage: %s {prepare|build|publish}\n' "$0" >&2
        exit 2
        ;;
esac
