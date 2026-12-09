#!/usr/bin/env bash
set -euo pipefail

if [[ $# != 2 || ( "$1" != test && "$1" != release ) || ! -f "$2" ]]; then
    echo "Usage: $0 test|release <apk>" >&2
    exit 2
fi

mode="$1"
apk="$2"
: "${ANDROID_BUILD_TOOLS:?Set ANDROID_BUILD_TOOLS to the Android build-tools directory}"
package_line="$("$ANDROID_BUILD_TOOLS/aapt" dump badging "$apk" | awk '/^package: / { print }')"
if [[ ! "$package_line" =~ ^package:\ name=\'org\.tubeflow\.tv\'\ versionCode=\'([1-9][0-9]*)\'\ versionName=\'([0-9]+\.[0-9]+\.[0-9]+)\' ]]; then
    echo "Unexpected TubeFlow package or version" >&2
    exit 1
fi
version_code="${BASH_REMATCH[1]}"
version_name="${BASH_REMATCH[2]}"
signature_report="$("$ANDROID_BUILD_TOOLS/apksigner" verify --print-certs "$apk")"
signer="$(awk '/^(Signer #[0-9]+|V[0-9]+([.][0-9]+)? Signer( #[0-9]+)?:) certificate SHA-256 digest: / { print $NF }' <<<"$signature_report" | LC_ALL=C sort -u)"

if [[ ! "$signer" =~ ^[0-9a-f]{64}$ ]]; then
    echo "Expected a valid APK with one signer" >&2
    exit 1
fi
expected_signer=139f3a039cb91f32129da4e56478d767e83e65540cd6de79f098a7f2b89c9b1a
if [[ "$mode" == release && "$signer" != "$expected_signer" ]]; then
    echo "Release APK has the wrong signing certificate" >&2
    exit 1
fi

if command -v sha256sum >/dev/null 2>&1; then
    digest="$(sha256sum < "$apk" | awk '{print $1}')"
else
    digest="$(shasum -a 256 < "$apk" | awk '{print $1}')"
fi

source_commit="${TUBEFLOW_SOURCE_COMMIT:-}"
core_commit="${TUBEFLOW_CORE_COMMIT:-}"
for commit in "$source_commit" "$core_commit"; do
    if [[ -n "$commit" && ! "$commit" =~ ^[0-9a-f]{40}$ ]]; then
        echo "Invalid source commit" >&2
        exit 1
    fi
done

jq -n --arg filename "${apk##*/}" --arg versionName "$version_name" \
    --argjson versionCode "$version_code" --arg sha256 "$digest" \
    --arg signingCertificateSha256 "$signer" --arg mode "$mode" \
    --arg source "$source_commit" --arg core "$core_commit" \
    '{schema: 1, packageName: "org.tubeflow.tv", filename: $filename,
      versionName: $versionName, versionCode: $versionCode, sha256: $sha256,
      signingCertificateSha256: $signingCertificateSha256, purpose: $mode,
      sourceCommit: (if $source == "" then null else $source end),
      smartTubeCommit: (if $core == "" then null else $core end)}'
