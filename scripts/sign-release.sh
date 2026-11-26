#!/usr/bin/env bash
set +x
set +v
set -euo pipefail
umask 077
die() { printf 'Error: %s\n' "$*" >&2; exit 1; }
if [[ $# != 2 ]]; then
    printf 'Usage: %s UNSIGNED_APK OUTPUT_DIRECTORY\n' "$0" >&2
    exit 2
fi
input_apk=$1
output_dir=$2
[[ -f "$input_apk" ]] || die 'Unsigned APK not found'
sdk="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-}}"
[[ -n "$sdk" ]] || die 'Set ANDROID_HOME or ANDROID_SDK_ROOT'
tools="$sdk/build-tools/37.0.0"
[[ -x "$tools/apksigner" ]] || die 'Android Build Tools 37.0.0 not found'
for tool in keytool python3 base64 sha256sum; do
    command -v "$tool" >/dev/null || die "Missing command: $tool"
done
for name in ANDROID_KEYSTORE_BASE64 ANDROID_KEYSTORE_PASSWORD ANDROID_KEY_ALIAS ANDROID_KEY_PASSWORD; do
    [[ -n "${!name:-}" ]] || die "Missing signing secret: $name"
    export "$name"
done

mkdir -p -- "$output_dir"
for name in QuickUnlock-release.apk signature.txt SHA256SUMS; do
    [[ ! -e "$output_dir/$name" && ! -L "$output_dir/$name" ]] || die "Output already exists: $name"
done
private_dir=$(mktemp -d "${RUNNER_TEMP:-${TMPDIR:-/tmp}}/quickunlock-signing.XXXXXX")
completed=0
cleanup() {
    local status=$?
    rm -rf -- "$private_dir"
    if (( !completed )); then
        rm -f -- "$output_dir/QuickUnlock-release.apk" "$output_dir/QuickUnlock-release.apk.idsig" \
            "$output_dir/signature.txt" "$output_dir/SHA256SUMS"
    fi
    return "$status"
}
trap cleanup EXIT
trap 'exit 130' INT
trap 'exit 143' TERM

printf '%s' "$ANDROID_KEYSTORE_BASE64" | base64 --decode > "$private_dir/release.p12"
unset ANDROID_KEYSTORE_BASE64
keytool -exportcert -keystore "$private_dir/release.p12" -storetype PKCS12 \
    -alias "$ANDROID_KEY_ALIAS" -storepass:env ANDROID_KEYSTORE_PASSWORD \
    -file "$private_dir/certificate.der" >/dev/null
"$tools/apksigner" sign --ks "$private_dir/release.p12" --ks-type PKCS12 \
    --ks-key-alias "$ANDROID_KEY_ALIAS" \
    --ks-pass env:ANDROID_KEYSTORE_PASSWORD --key-pass env:ANDROID_KEY_PASSWORD \
    --v4-signing-enabled false --out "$output_dir/QuickUnlock-release.apk" "$input_apk"
unset ANDROID_KEYSTORE_PASSWORD ANDROID_KEY_PASSWORD ANDROID_KEY_ALIAS
"$tools/apksigner" verify --verbose --print-certs "$output_dir/QuickUnlock-release.apk" \
    > "$output_dir/signature.txt"

# Match the actual signer against the supplied keystore and check R8-adapted Xposed metadata.
python3 "$(dirname -- "${BASH_SOURCE[0]}")/verify-release.py" \
    "$output_dir/QuickUnlock-release.apk" "$output_dir/signature.txt" "$private_dir/certificate.der"

(
    cd -- "$output_dir"
    sha256sum QuickUnlock-release.apk > SHA256SUMS
)
completed=1
printf 'Verified APK and checksums: %s\n' "$output_dir"
